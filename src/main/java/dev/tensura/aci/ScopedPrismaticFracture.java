package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.projectile.magic.ObsidianShotProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** TR Addon mode 1 only. Existing real native wound pool, native paid six-shot press. */
public enum ScopedPrismaticFracture implements AciApi.Adapter {
    INPUT;
    public static final String IMPL="com.github.dominickwd04.traddon.ability.skill.unique.TotalReflectionSkill";
    public interface Woven {}
    private static final ResourceLocation ID=ResourceLocation.parse("traddon:total_reflection");
    private static final ResourceLocation REFLECTION=ResourceLocation.parse("traddon:reflection");
    private static final String BANK="storedDamage", MARK="tensura_aci_prismatic_fracture_v1";
    private static final int MODE=1, COUNT=6, COOLDOWN=30, LIMIT=12, MAX_VOLLEYS=6;
    private static final float MAX_NATIVE_BANK=2000F, MAX_WITNESSED_BANK=24F;
    private static final double COST=100D, RANGE=8D;
    private static final ThreadLocal<Cast> FRAME=new ThreadLocal<>();
    private static final ThreadLocal<Body> CONTACT=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Wound> WOUNDS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Post> POSTS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final HashMap<Mob,Cast> ACTIVE=new HashMap<>();
    private static final WeakHashMap<ObsidianShotProjectile,Body> BODIES=new WeakHashMap<>();
    private static final class Declined extends RuntimeException {
        static final Declined ONLY=new Declined();
        private Declined(){super(null,null,false,false);}
    }
    private static final class Pin {
        static final boolean EXACT=pinned();
        private static boolean pinned(){
            try{return OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
                &&NightmareDiscovery.hasDigest("traddon","38def0f47748e11a5d153a9dde57892c53f396a78dff97c9aaebf3ba631ece83");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError x){return false;}
        }
    }
    private record Wound(WeakReference<Mob> foe,WeakReference<ManasSkillInstance> skill,
                         WeakReference<DamageSource> source,CompoundTag carrier,float points,long tick,boolean confirmed){}
    private record Post(WeakReference<DamageSource> source,long tick){}
    private static final class Cast {
        final Mob a,t; final ServerLevel w; final ManasSkillInstance i; final Wound wound; final int key;
        final long born; final Vec3 eye,view; final ArrayList<ObsidianShotProjectile> bodies=new ArrayList<>(COUNT);
        final io.github.manasmods.tensura.storage.ability.AbilitySlot carrier;
        final int preset;
        boolean store,entered,attempted,paid,spent,cooldown,armed,revoked,ending;
        Cast(Mob a,Mob t,ManasSkillInstance i,int key,Wound wound){
            this.a=a;this.t=t;this.i=i;this.key=key;this.wound=wound;
            w=(ServerLevel)a.level();born=w.getGameTime();eye=a.getEyePosition();view=a.getLookAngle();
            var slots=TensuraStorages.getAbilityFrom(a);preset=slots.getActivePreset();
            carrier=slots.getAbilitySlots(preset).get(key);
        }
    }
    private static final class Body {
        final Cast f; final ObsidianShotProjectile p; final CompoundTag seal;
        boolean contacted,attempted,hurt;
        ItemStack[] armor;
        Body(Cast f,ObsidianShotProjectile p,CompoundTag seal){this.f=f;this.p=p;this.seal=seal;}
    }

    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedPrismaticFracture&&Pin.EXACT;
    }
    static ScopedPrismaticFracture adapter(ManasSkillInstance i){
        return enabled()&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==2
            &&i.getSkill() instanceof Woven&&i.getSkill() instanceof TensuraSkill k
            &&IMPL.equals(k.getClass().getName())&&"total_reflection.prismatic_fracture".equals(k.getModeId(i,MODE))?INPUT:null;
    }
    private static boolean tune(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill k)||k.getMagiculeCost(a,i,MODE)!=COST||k.getAuraCost(a,i,MODE)!=0D)return false;
        try{
            var config=k.getClass().getField("CONFIG").get(null);
            return config!=null&&config.getClass().getField("maxStoredDamage").getFloat(config)==MAX_NATIVE_BANK
                &&config.getClass().getField("prismaticFractureCooldown").getInt(config)==COOLDOWN;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError x){return false;}
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return Double.isFinite(b.minX)&&Double.isFinite(b.minY)&&Double.isFinite(b.minZ)
            &&Double.isFinite(b.maxX)&&Double.isFinite(b.maxY)&&Double.isFinite(b.maxZ)
            &&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean sight(ServerLevel w,Entity e,Vec3 from,Vec3 to){
        return loaded(w,new AABB(from,to).inflate(.75D))
            &&w.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,e)).getType()==HitResult.Type.MISS;
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(a==null||t==null||adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isVehicle()||a.isPassenger()||t.isVehicle()||t.isPassenger()
            ||a.isUsingItem()||a.isShiftKeyDown()||a.isSleeping()||!a.getActiveEffects().isEmpty()||!t.getActiveEffects().isEmpty()
            ||a.isInLiquid()||t.isInLiquid()||t.isInvulnerable()||!t.isPickable()
            ||a.getTarget()!=t||t.getTarget()!=a||!a.canAttack(t)||!t.canAttack(a)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!ProjectileSpells.supportsBasicTrajectory(a)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!i.canInteractSkill(a)
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||a.distanceToSqr(t)>RANGE*RANGE)return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&i.getOwningStorage()==book&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean cleanPress(Mob a){
        // A foreign shared modifier is never removed; positive Warp Shot would add six native debits
        // and rebase the projectiles away from this provider's original hostile lane.
        var attr=a.getAttribute(TensuraAttributes.WARP_SHOT);
        var movement=a.getAttribute(Attributes.MOVEMENT_SPEED);
        return (attr==null||Double.isFinite(attr.getValue())&&attr.getValue()<=0D)
            &&movement!=null&&movement.getModifier(REFLECTION)==null;
    }
    private static boolean reserve(Mob a){
        var w=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return w!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(w.getMagicule())&&Double.isFinite(w.getAura())
            &&w.getMagicule()>=COST+Math.max(1D,max*.1D)&&!a.hasInfiniteMaterials();
    }
    private static float bank(CompoundTag tag){return tag==null?0F:tag.contains(BANK)&&!tag.contains(BANK,5)?Float.NaN:tag.getFloat(BANK);}
    private static boolean source(Mob a,Mob t,DamageSource d){
        return t!=null&&t!=a&&d!=null&&d.is(DamageTypes.MOB_ATTACK)&&d.getEntity()==t&&d.getDirectEntity()==t;
    }
    private static Mob foe(Mob m){return m.getTarget() instanceof Mob t?t:null;}
    private static boolean usable(Wound w,Mob a,Mob t,ManasSkillInstance i){
        return w!=null&&w.confirmed&&w.foe.get()==t&&w.skill.get()==i&&w.carrier==i.getTag()&&w.points==bank(w.carrier)
            &&w.points>=1F&&w.points<=MAX_WITNESSED_BANK&&a.level().getGameTime()-w.tick<=100&&pair(a,t,i);
    }
    public static boolean incoming(LivingEntity actor,ManasSkillInstance i,DamageSource d,Float nativeRise,BooleanSupplier stock){
        if(!(actor instanceof GoblinEntity a)||adapter(i)==null||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())
            return stock.getAsBoolean();
        var active=frame(a);
        if(active!=null)active.revoked=true;
        var old=WOUNDS.get(a);var post=POSTS.remove(a);var t=foe(a);var carrier=i.getTag();float before=bank(carrier);
        boolean ok=stock.getAsBoolean();
        var nextCarrier=i.getTag();float after=bank(nextCarrier);long now=w.getGameTime();
        if(!ok||!pair(a,t,i)||!tune(a,i)||!source(a,t,d)||nativeRise==null||!Float.isFinite(nativeRise)||nativeRise<=0F
            ||!Float.isFinite(before)||before<0F||before!=0F&&(!usableBefore(old,t,i,carrier,before,now))
            ||WOUNDS.get(a)!=old||carrier!=null&&carrier!=nextCarrier||after!=Math.min(MAX_NATIVE_BANK,before+nativeRise)
            ||after<=before||after>MAX_WITNESSED_BANK){WOUNDS.remove(a);return ok;}
        WOUNDS.put(a,new Wound(new WeakReference<>(t),new WeakReference<>(i),new WeakReference<>(d),nextCarrier,after,now,
            post!=null&&post.tick==now&&post.source.get()==d));
        return ok;
    }
    private static boolean usableBefore(Wound w,Mob t,ManasSkillInstance i,CompoundTag carrier,float points,long now){
        return w!=null&&w.confirmed&&w.foe.get()==t&&w.skill.get()==i&&w.carrier==carrier&&w.points==points&&now-w.tick<=100;
    }
    static void damagePost(LivingDamageEvent.Post e){
        if(!(e.getEntity() instanceof GoblinEntity a)||!enabled()||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0F)return;
        var d=e.getSource();var t=foe(a);long now=w.getGameTime();var old=WOUNDS.get(a);
        if(old!=null&&!old.confirmed&&old.tick==now&&old.source.get()==d){
            var i=old.skill.get();
            if(i!=null&&old.foe.get()==t&&pair(a,t,i)&&source(a,t,d)&&old.carrier==i.getTag()&&bank(old.carrier)==old.points)
                WOUNDS.put(a,new Wound(old.foe,old.skill,old.source,old.carrier,old.points,old.tick,true));
            else WOUNDS.remove(a);
        }else if(source(a,t,d))POSTS.put(a,new Post(new WeakReference<>(d),now));
    }
    private static boolean noExistingMode(Mob a,ManasSkillInstance i){
        var s=TensuraStorages.getAbilityFrom(a);
        return s!=null&&ScopedManasHeldInput.idle(a)&&s.getAbilitySlots(s.getActivePreset()).stream()
            .noneMatch(p->p!=null&&!p.isEmpty()&&p.getSkill()==i.getSkill());
    }
    private static boolean candidate(Mob a,Mob t,ManasSkillInstance i){
        return pair(a,t,i)&&a.distanceToSqr(t)>=4D&&cleanPress(a)&&tune(a,i)&&reserve(a)&&i.canActivateSkill(a,MODE)
            &&!i.onCoolDown(MODE)&&!ACTIVE.containsKey(a)&&ACTIVE.size()<MAX_VOLLEYS&&usable(WOUNDS.get(a),a,t,i)
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&a.hasLineOfSight(t);
    }
    private static boolean looked(Mob a,Mob t){
        var w=(ServerLevel)a.level();var eye=a.getEyePosition();
        return sight(w,a,eye,t.getEyePosition())&&ObjectSelectionHelper.getTargetingEntity(a,RANGE,false,true)==t;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return candidate(a,foe(a),i);}
    static boolean aim(Mob a,LivingEntity target,ManasSkillInstance i){
        var f=frame(a);
        // Combat validates aim again inside Manas's real input call, with the exact borrowed slot.
        if(f!=null)return f.t==target&&f.i==i&&commit(f)&&proof(f);
        if(!(target instanceof Mob t)||!candidate(a,t,i)||!noExistingMode(a,i))return false;
        a.lookAt(Anchor.EYES,t.getEyePosition());a.setYHeadRot(a.getYRot());
        return looked(a,t);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return MODE;}
    public double priority(){return 63D;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean pressed(){return true;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t instanceof Mob m&&candidate(a,m,i)&&noExistingMode(a,i);}
    private static Cast frame(LivingEntity a){var f=FRAME.get();return f!=null&&f.a==a?f:null;}
    public static boolean scoped(LivingEntity a){return frame(a)!=null;}
    private static boolean commit(Cast f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        if(s==null||!ScopedManasHeldInput.idle(f.a)||s.getActivePreset()!=f.preset)return false;
        var slots=s.getAbilitySlots(f.preset);
        return !f.revoked&&f.w.getGameTime()==f.born&&f.key>=0&&f.key<slots.size()&&slots.get(f.key)==f.carrier
            &&s.isAbilityInActivePreset(f.key,f.i.getSkill(),MODE)&&pair(f.a,f.t,f.i)&&cleanPress(f.a)&&tune(f.a,f.i)
            &&f.eye.equals(f.a.getEyePosition())&&f.view.equals(f.a.getLookAngle())&&looked(f.a,f.t)
            &&Combat.authorizesDirectPress(f.a,f.t,f.i,MODE);
    }
    private static boolean proof(Cast f){return WOUNDS.get(f.a)==f.wound&&usable(f.wound,f.a,f.t,f.i);}
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier nativeStore){
        if(FRAME.get()!=null||!(target instanceof Mob t)||!candidate(a,t,i)||!looked(a,t))return false;
        var s=TensuraStorages.getAbilityFrom(a);
        if(s==null||!ScopedManasHeldInput.idle(a)||key<0||key>=s.getAbilitySlots(s.getActivePreset()).size())return false;
        var f=new Cast(a,t,i,key,WOUNDS.get(a));
        if(!commit(f)||!proof(f))return false;
        FRAME.set(f);
        try{
            if(!nativeStore.getAsBoolean()||!f.paid||!f.spent||!f.cooldown||f.bodies.size()!=COUNT||!commit(f)
                ||i.getCoolDown(MODE)!=COOLDOWN||i.getTag()!=f.wound.carrier||bank(i.getTag())!=0F
                ||ACTIVE.size()>=MAX_VOLLEYS||ACTIVE.putIfAbsent(a,f)!=null)return false;
            return f.armed=true;
        }catch(Declined x){return false;}
        finally{
            FRAME.remove();
            if(f.paid){WOUNDS.remove(a,f.wound);NEXT.put(a,f.born+40L);}
            if(!f.armed)retire(f);
        }
    }
    public static boolean storage(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=frame(a);
        if(f==null)return stock.getAsBoolean();
        if(f.store||f.i!=i||f.key!=key||mode!=MODE||!commit(f)||!proof(f))return false;
        f.store=true;return stock.getAsBoolean();
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=frame(a);
        if(f==null){stock.run();return;}
        if(!f.store||f.entered||f.i!=i||f.key!=key||mode!=MODE||!commit(f)||!proof(f))throw Declined.ONLY;
        f.entered=true;stock.run();
    }
    public static boolean skipHeld(LivingEntity a,ManasSkill skill,int mode){
        var f=frame(a);
        return f!=null&&f.entered&&f.i.getSkill()==skill&&mode==MODE;
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativePayment){
        var f=frame(a);if(f==null)return nativePayment.getAsBoolean();
        if(!f.entered||f.attempted||f.i!=i||mode!=MODE||!commit(f)||!proof(f)||!reserve(f.a)||i.onCoolDown(MODE))throw Declined.ONLY;
        f.attempted=true;var ex=TensuraStorages.getExistenceFrom(a);
        double mp=ex.getMagicule(),ap=ex.getAura();
        if(nativePayment.getAsBoolean())return true;
        f.paid=true;
        if(TensuraStorages.getExistenceFrom(a)!=ex||!Double.isFinite(ex.getMagicule())||Math.abs(mp-ex.getMagicule()-COST)>1e-6
            ||ex.getAura()!=ap||!commit(f)||!proof(f))throw Declined.ONLY;
        return false;
    }
    private static boolean shape(Cast f,ObsidianShotProjectile b){
        return b.getClass()==ObsidianShotProjectile.class&&b.level()==f.w&&b.getOwner()==f.a&&b.getMode()==MODE
            &&b.getDamage()==f.wound.points*.75F&&b.getApCost()==0D&&b.getMpCost()==COST&&b.getSpeed()==2.5F
            &&b.getLife()==100&&b.getSize()==.5F&&b.getArmorHurt()==10&&b.getSecondaryDamage()==0F
            &&b.getElement()==Element.EARTH&&b.isElementalAttack()&&b.getDelayTick()==0&&b.getHomingTarget()==null
            &&!b.isPiercingBlock()&&!b.isPiercingEntity()&&!b.isIgnoreInvulnerabilityOnHit()&&!b.isPassenger()&&!b.isVehicle()
            &&b.getKnockForce()==0F&&b.getMobEffect()==null&&b.getEffectRange()==0F&&b.getBurnTicks()==0
            &&b.getExplosionRadius()==0F&&b.getHitRadius()==0F;
    }
    public static boolean insert(Level w,Entity entity,LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier original){
        var f=frame(a);if(f==null)return original.getAsBoolean();
        if(!f.paid||f.i!=i||f.key!=key||mode!=MODE||w!=f.w||f.bodies.size()>=COUNT||!commit(f)||!proof(f)
            ||!(entity instanceof ObsidianShotProjectile b)||!shape(f,b)||marked(b)||b.getAge()!=0
            ||b.position().distanceToSqr(f.eye)>1e-10||!loaded(f.w,b.getBoundingBox().inflate(1D)))throw Declined.ONLY;
        var v=b.getDeltaMovement();var spread=v.subtract(f.view.scale(2D));
        var seal=ProjectedNativeSkill.seal(b,i);
        if(seal==null||!Double.isFinite(spread.lengthSqr())||Math.abs(spread.x)>.250001D
            ||Math.abs(spread.y)>.250001D||Math.abs(spread.z)>.250001D||v.dot(f.view)<=0D)throw Declined.ONLY;
        b.getPersistentData().putBoolean(MARK,true);
        f.bodies.add(b);BODIES.put(b,new Body(f,b,seal));
        if(!original.getAsBoolean()||b.isRemoved()||f.w.getEntity(b.getUUID())!=b||!commit(f)||!proof(f))throw Declined.ONLY;
        return true;
    }
    public static void spend(CompoundTag tag,String field,float value,LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var f=frame(a);
        if(f==null){stock.run();return;}
        if(!f.paid||f.spent||f.i!=i||f.key!=key||mode!=MODE||!BANK.equals(field)||value!=0F||f.wound.carrier!=tag
            ||f.bodies.size()!=COUNT||!commit(f)||!proof(f))throw Declined.ONLY;
        for(var b:f.bodies){var body=BODIES.get(b);if(body==null||b.isRemoved()||f.w.getEntity(b.getUUID())!=b||!shape(f,b)
            ||!ProjectedNativeSkill.matches(b,i,body.seal))throw Declined.ONLY;}
        stock.run();f.spent=tag==i.getTag()&&bank(tag)==0F;
        if(!f.spent)throw Declined.ONLY;
    }
    public static void cooldown(ManasSkillInstance i,int value,int mode,LivingEntity a,Runnable stock){
        var f=frame(a);
        if(f==null){stock.run();return;}
        if(!f.spent||f.cooldown||f.i!=i||value!=COOLDOWN||mode!=MODE||!commit(f)||i.onCoolDown(MODE)
            ||i.getTag()!=f.wound.carrier||bank(i.getTag())!=0F)throw Declined.ONLY;
        stock.run();f.cooldown=i.getCoolDown(MODE)==COOLDOWN;
    }

    public static boolean marked(Entity e){
        return e instanceof ObsidianShotProjectile b&&e.level() instanceof ServerLevel
            &&(BODIES.containsKey(b)||e.getPersistentData().getBoolean(MARK));
    }
    private static boolean live(Body b,Entity contact){
        if(b==null)return false;
        var f=b.f;var p=b.p;var v=p.getDeltaMovement();var pos=p.position();
        return f.armed&&!f.revoked&&ACTIVE.get(f.a)==f&&!p.isRemoved()&&f.w.getEntity(p.getUUID())==p
            &&(contact==null||contact==f.t)&&f.w.getGameTime()-f.born<=LIMIT&&p.getAge()<=LIMIT
            &&pair(f.a,f.t,f.i)&&shape(f,p)&&ProjectedNativeSkill.matches(p,f.i,b.seal)&&!p.isInLiquid()
            &&Double.isFinite(v.lengthSqr())&&v.lengthSqr()>0D&&v.lengthSqr()<6.1D&&pos.distanceToSqr(f.eye)<=196D
            &&sight(f.w,p,pos,pos.add(v).add(v.normalize()))&&(contact==null||sight(f.w,p,pos,f.t.getEyePosition()));
    }
    public static boolean allow(Entity p,Entity t){
        if(!marked(p))return true;
        var b=BODIES.get(p);
        return live(b,t)&&(!b.contacted||CONTACT.get()==b);
    }
    public static void impact(Entity p,Entity t,Runnable nativeImpact){
        var b=BODIES.get(p);
        if(b==null||b.contacted||CONTACT.get()!=null||!live(b,t))return;
        b.contacted=true;b.armor=new ItemStack[EquipmentSlot.values().length];
        for(var slot:EquipmentSlot.values())b.armor[slot.ordinal()]=b.f.t.getItemBySlot(slot);
        CONTACT.set(b);
        try{nativeImpact.run();}finally{CONTACT.remove();p.discard();}
    }
    public static boolean hurt(Entity p,Entity t,DamageSource d,float amount,BooleanSupplier nativeHurt){
        if(!marked(p))return nativeHurt.getAsBoolean();
        var b=BODIES.get(p);
        if(b==null||CONTACT.get()!=b||b.attempted||!allow(p,t)||d==null||d.getDirectEntity()!=p||d.getEntity()!=b.f.a
            ||!d.is(TensuraDamageTypes.EARTH_ELEMENTAL)||amount!=b.f.wound.points*.75F
            ||!(d instanceof TensuraDamageSource x)||x.tensura$getAbilityMode()!=MODE
            ||!ProjectedNativeSkill.matches(x.tensura$getAbilityInstance(),b.f.i,b.seal))return false;
        b.attempted=true;
        return b.hurt=nativeHurt.getAsBoolean();
    }
    public static boolean wear(Entity p,LivingEntity t,ItemStack stack,int value,EquipmentSlot slot){
        if(!marked(p))return true;
        var b=BODIES.get(p);
        return b!=null&&CONTACT.get()==b&&b.hurt&&value==10&&allow(p,t)&&b.armor[slot.ordinal()]==stack
            &&t.getItemBySlot(slot)==stack&&slot.getType()!=EquipmentSlot.Type.HAND;
    }
    private static void retire(Cast f){
        if(f.ending)return;
        f.revoked=true;f.ending=true;ACTIVE.remove(f.a,f);
        for(var p:f.bodies){if(!p.isRemoved())p.discard();BODIES.remove(p);}
    }
    private static void retarget(Cast f,Entity who,Entity next){
        if(who==f.a&&next!=f.t||who==f.t&&next!=f.a)f.revoked=true;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var who=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        var f=FRAME.get();if(f!=null)retarget(f,who,next);
        for(var cast:ACTIVE.values())retarget(cast,who,next);
        WOUNDS.entrySet().removeIf(x->who==x.getKey()&&next!=x.getValue().foe.get()||who==x.getValue().foe.get()&&next!=x.getKey());
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var ent=e.getEntity();var f=FRAME.get();if(f!=null)retarget(f,ent,null);
        for(var cast:ACTIVE.values())retarget(cast,ent,null);
        if(marked(ent)){var b=BODIES.get(ent);if(b!=null&&!b.f.armed)b.f.revoked=true;}
        WOUNDS.entrySet().removeIf(x->ent==x.getKey()||ent==x.getValue().foe.get());
        POSTS.remove(ent);
    }
    static void tick(ServerTickEvent.Post e){
        for(var f:new ArrayList<>(ACTIVE.values()))if(f.w.getServer()==e.getServer()&&
            (f.revoked||!pair(f.a,f.t,f.i)||f.w.getGameTime()-f.born>LIMIT||f.bodies.stream().allMatch(Entity::isRemoved)))retire(f);
    }
    static void stopped(ServerStoppedEvent e){
        for(var f:new ArrayList<>(ACTIVE.values()))if(f.w.getServer()==e.getServer())retire(f);
        WOUNDS.keySet().removeIf(m->m.level().getServer()==e.getServer());
        POSTS.keySet().removeIf(m->m.level().getServer()==e.getServer());
        NEXT.keySet().removeIf(m->m.level().getServer()==e.getServer());
    }
}
