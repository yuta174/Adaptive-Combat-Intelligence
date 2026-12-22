package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.spiritual.light.SolarRainMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.projectile.LightArrowProjectile;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Native paid retained-target flight for a bounded vanilla-inspired light-arrow volley. */
public enum ScopedNativeLightVolley implements AciApi.Adapter {
    SOLAR;
    public static final String SOLAR_MAGIC="io.github.manasmods.tensura.ability.magic.spiritual.light.SolarRainMagic";
    public interface ReleaseCapability {}
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:solar_rain");
    private static final String TAG="tensura_aci_native_light_volley_v1";
    private static final int CAST=80,COUNT=10,LIFE=50,COOLDOWN=5,LIMIT=24;
    private static final double COST=8000,RANGE=12,NATIVE_REACH=20,SPREAD=2.5;
    private static final float RAW=30,RAD=0.017453292F;
    private static final int MAX_VOLLEYS=6;
    private static final ThreadLocal<Cast> FRAME=new ThreadLocal<>();
    private static final ThreadLocal<LightArrowProjectile> CONTACT=new ThreadLocal<>();
    private static final HashMap<Mob,Cast> ACTIVE=new HashMap<>();
    private static final HashMap<Mob,Prepared> PREPARED=new HashMap<>();
    private static final WeakHashMap<LightArrowProjectile,Body> BODIES=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Decline extends RuntimeException{
        static final Decline TOKEN=new Decline();
        private Decline(){super(null,null,false,false);}
    }
    private static final class Cast{
        final Mob actor,foe;
        final ServerLevel world;
        final ManasSkillInstance skill;
        final int key;
        final long born;
        final Vec3 eye,point;
        final float pitch,yaw;
        final List<LightArrowProjectile> children=new ArrayList<>(COUNT);
        boolean entered,attempted,paid,selected,armed,revoked,ending;
        int configured;
        Cast(Mob a,Mob foe,ManasSkillInstance i,int key){
            actor=a;this.foe=foe;skill=i;this.key=key;world=(ServerLevel)a.level();born=world.getGameTime();
            eye=a.getEyePosition();point=foe.getEyePosition();pitch=a.getXRot();yaw=a.getYRot();
        }
        Vec3 origin(int at){return eye.add(new Vec3(0D,SPREAD,0D).zRot((36*at-18F)*RAD).xRot(-pitch*RAD).yRot(-yaw*RAD));}
    }
    private static final class Prepared{
        final ServerLevel world;
        final Mob foe;
        final ManasSkillInstance skill;
        final int key;
        final long born;
        TickingSkill held;
        boolean revoked;
        Prepared(ServerLevel w,Mob t,ManasSkillInstance i,int key){world=w;foe=t;skill=i;this.key=key;born=w.getGameTime();}
    }
    private static final class Body{
        final Cast cast;
        final CompoundTag projection;
        boolean contacted,spent;
        Body(Cast f,CompoundTag seal){cast=f;projection=seal;}
    }
    static ScopedNativeLightVolley adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.nativeLightVolley
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof ReleaseCapability
            &&i.getSkill().getClass()==SolarRainMagic.class?SOLAR:null;
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return Double.isFinite(b.minX)&&Double.isFinite(b.minY)&&Double.isFinite(b.minZ)
            &&Double.isFinite(b.maxX)&&Double.isFinite(b.maxY)&&Double.isFinite(b.maxZ)
            &&w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean sight(ServerLevel w,Entity e,Vec3 from,Vec3 to){
        return loaded(w,new AABB(from,to).inflate(.5))
            &&w.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,e)).getType()==HitResult.Type.MISS;
    }
    private static boolean stable(Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isVehicle()||a.isPassenger()||t.isVehicle()||t.isPassenger()
            ||a.isUsingItem()||a.isShiftKeyDown()||a.isSleeping()||a.isInLiquid()||t.isInLiquid()||t.isInvulnerable()||!t.isPickable()
            ||a.getTarget()!=t||t.getTarget()!=a||!a.canAttack(t)||!t.canAttack(a)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||!ProjectileSpells.supportsBasicTrajectory(a)||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||i.isMastered(a)||!i.canInteractSkill(a))return false;
        var book=SkillAPI.getSkillsFrom(a);var spirit=TensuraStorages.getSpiritFrom(a);
        var level=spirit==null?null:spirit.getSpiritLevel(Element.LIGHT);
        return book!=null&&book.getSkill(ID).orElse(null)==i&&level!=null
            &&level.compareTo(((SolarRainMagic)i.getSkill()).getLevel())>=0&&a.distanceToSqr(t)<=RANGE*RANGE
            &&a.hasLineOfSight(t)&&loaded(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(5D));
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        var m=(SolarRainMagic)i.getSkill();
        var c=ConfigRegistry.getConfig(SpiritualMagicConfig.class).SolarRain;
        return c!=null&&c.castTime==CAST&&c.castTimeMastered==CAST&&c.magiculeCost==COST
            &&c.range==NATIVE_REACH&&c.rangeMastered==30F&&c.arrowNumber==COUNT&&c.arrowNumberMastered==20
            &&c.arrowDamage==RAW&&c.cooldown==COOLDOWN&&c.cooldownMastered==3
            &&m.getDefaultCastTime()==CAST&&m.getCastingTime(i,a)==CAST&&m.getMagiculeCost(a,i,0)==COST&&m.getAuraCost(a,i,0)==0D;
    }
    private static boolean reserve(Mob a){
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return ep!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=COST+Math.max(1D,max*.1D);
    }
    static boolean busy(Mob a){return ACTIVE.containsKey(a);}
    static boolean press(Mob a,LivingEntity target,ManasSkillInstance i,int key,BooleanSupplier original){
        if(!(target instanceof Mob t)||FRAME.get()!=null||PREPARED.containsKey(a)
            ||PREPARED.size()+ACTIVE.size()>=MAX_VOLLEYS||!aim(a,t,i))return false;
        var storage=TensuraStorages.getAbilityFrom(a);var book=SkillAPI.getSkillsFrom(a);
        if(storage==null||book==null||!book.getHeldSkills().isEmpty()||!storage.isAbilityInActivePreset(key,i.getSkill(),0))return false;
        var p=new Prepared((ServerLevel)a.level(),t,i,key);PREPARED.put(a,p);
        boolean accepted=false;
        try{
            if(!original.getAsBoolean()||p.revoked||!stable(a,t,i))return false;
            for(var held:book.getHeldSkills())if(held.getMode()==0&&held.getKeyNumber()==key&&held.getSkill()==i.getSkill()){
                if(p.held!=null)return false;
                p.held=held;
            }
            return accepted=p.held!=null;
        }finally{if(!accepted)PREPARED.remove(a,p);}
    }
    static void finishPreparation(Mob a,ManasSkillInstance i){
        var p=PREPARED.get(a);
        if(p!=null&&p.skill==i)PREPARED.remove(a,p);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&stable(a,t,i)&&a.distanceToSqr(t)>=16D
            &&(PREPARED.get(a)==null||!PREPARED.get(a).revoked&&PREPARED.get(a).skill==i&&PREPARED.get(a).foe==t)
            &&i.getMastery()+8<i.getMaxMastery()&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&reserve(a)&&config(a,i)
            &&!busy(a)&&ACTIVE.size()<MAX_VOLLEYS&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L);
    }
    private static boolean looked(Mob a,Mob t){
        var w=(ServerLevel)a.level();var eye=a.getEyePosition();
        return loaded(w,new AABB(eye,eye.add(a.getViewVector(1F).scale(NATIVE_REACH))).inflate(1D))
            &&ObjectSelectionHelper.getTargetingEntity(a,NATIVE_REACH,false,true)==t;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob m)||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getEyePosition());a.setYHeadRot(a.getYRot());
        return looked(a,m);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 61;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public int castTicks(Mob a,ManasSkillInstance i){return CAST;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slot(Cast f){
        var storage=TensuraStorages.getAbilityFrom(f.actor);
        return storage!=null&&storage.isAbilityInActivePreset(f.key,f.skill.getSkill(),0);
    }
    private static boolean commit(Cast f){
        return !f.revoked&&f.born==f.world.getGameTime()&&stable(f.actor,f.foe,f.skill)&&config(f.actor,f.skill)
            &&slot(f)&&f.eye.equals(f.actor.getEyePosition())&&f.point.equals(f.foe.getEyePosition())
            &&f.pitch==f.actor.getXRot()&&f.yaw==f.actor.getYRot();
    }
    private static boolean opportunity(Cast f){
        for(int n=0;n<COUNT;n++)if(sight(f.world,f.actor,f.origin(n),f.point))return true;
        return false;
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable original){
        if(FRAME.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var prep=PREPARED.get(a);var storage=TensuraStorages.getAbilityFrom(a);var book=SkillAPI.getSkillsFrom(a);
        if(prep==null||prep.revoked||prep.skill!=i||prep.foe!=t||prep.key!=key||prep.world!=a.level()
            ||prep.world.getGameTime()-prep.born>CAST+4||prep.held==null||prep.held.getDuration()!=CAST
            ||storage==null||book==null||!book.getHeldSkills().contains(prep.held))return false;
        var f=new Cast(a,foe,i,key);
        if(!commit(f)||!opportunity(f))return false;
        FRAME.set(f);
        try{
            original.run();
            if(!f.paid||!f.selected||f.children.size()!=COUNT||f.configured!=COUNT||i.getCoolDown(0)!=COOLDOWN
                ||!commit(f)||ACTIVE.size()>=MAX_VOLLEYS||ACTIVE.putIfAbsent(a,f)!=null)return false;
            return f.armed=true;
        }catch(Decline ignored){return false;}finally{
            FRAME.remove();PREPARED.remove(a,prep);
            if(f.paid)NEXT.put(a,f.born+40);
            if(!f.armed)retire(f);
        }
    }
    private static Cast frame(LivingEntity a){var f=FRAME.get();return f!=null&&f.actor==a?f:null;}
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode){
        var f=frame(a);
        if(f==null){
            var p=a instanceof Mob m?PREPARED.get(m):null;
            return p==null||p.skill!=i||p.key!=key||mode!=0; // No unscoped release of this exact ACI hold.
        }
        if(f.entered||f.skill!=i||f.key!=key||mode!=0||ticks!=CAST||!commit(f)||!i.canActivateSkill(a,0)
            ||i.onCoolDown(0)||!looked(f.actor,f.foe))return false;
        return f.entered=true;
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=frame(a);if(f==null)return original.getAsBoolean();
        if(!f.entered||f.attempted||f.skill!=i||mode!=0||!commit(f)||!reserve(f.actor)||!looked(f.actor,f.foe))return true;
        f.attempted=true;var ep=TensuraStorages.getExistenceFrom(a);
        double mp=ep.getMagicule(),ap=ep.getAura();
        if(original.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-COST)<1e-6&&ep.getAura()==ap;
        return !f.paid||!commit(f);
    }
    public static LivingEntity select(LivingEntity a,double reach,boolean first,boolean second,LivingEntity nativeResult){
        var f=frame(a);if(f==null)return nativeResult;
        if(!f.paid||f.selected||nativeResult!=f.foe||reach!=NATIVE_REACH||first||!second||!commit(f))throw Decline.TOKEN;
        f.selected=true;
        return nativeResult;
    }
    public static void launch(LightArrowProjectile b,Vec3 direction,LivingEntity a,Runnable original){
        var f=frame(a);if(f==null){original.run();return;}
        if(!f.selected||!commit(f)||f.configured!=f.children.size()||f.configured>=COUNT
            ||b.getOwner()!=a||b.getSpeed()!=2F||b.position().distanceToSqr(f.origin(f.configured))>1e-11
            ||direction.distanceToSqr(f.point.subtract(b.position()).normalize())>1e-12)throw Decline.TOKEN;
        f.configured++;
        original.run();
    }
    private static boolean shape(Cast f,LightArrowProjectile b){
        return b.getClass()==LightArrowProjectile.class&&b.getOwner()==f.actor&&b.level()==f.world&&b.getMode()==0
            &&b.getLife()==LIFE&&b.getSpeed()==2F&&b.getDamage()==RAW&&b.getSecondaryDamage()==0F
            &&b.getMpCost()==COST&&b.getApCost()==0D&&b.isElementalAttack()&&b.getElement()==Element.LIGHT
            &&b.getDelayTick()==0&&b.getHomingTarget()==null&&!b.isPiercingEntity()&&b.isPiercingBlock()
            &&b.isIgnoreInvulnerabilityOnHit()&&!b.isVehicle()&&!b.isPassenger()&&b.getMobEffect()==null&&b.getBurnTicks()==0&&b.getKnockForce()==0F
            &&b.getHitRadius()==0F&&b.getArmorHurt()==0&&b.getExplosionRadius()==0F;
    }
    public static boolean insert(Level w,Entity ent,ManasSkillInstance i,LivingEntity a,Vec3 point,int count,double spread,int mode,BooleanSupplier original){
        var f=frame(a);if(f==null)return original.getAsBoolean();
        int n=f.children.size();
        if(!f.selected||!commit(f)||i!=f.skill||w!=f.world||!f.point.equals(point)||count!=COUNT||spread!=SPREAD||mode!=0
            ||n>=COUNT||f.configured!=n+1||!(ent instanceof LightArrowProjectile b)||!shape(f,b)||marked(b)
            ||b.position().distanceToSqr(f.origin(n))>1e-11
            ||b.getDeltaMovement().distanceToSqr(point.subtract(b.position()).normalize().scale(2D))>1e-11)throw Decline.TOKEN;
        var seal=ProjectedNativeSkill.seal(b,f.skill);
        if(!loaded(f.world,b.getBoundingBox().inflate(1D))||seal==null)throw Decline.TOKEN;
        b.getPersistentData().putBoolean(TAG,true);
        BODIES.put(b,new Body(f,seal));f.children.add(b);
        if(!original.getAsBoolean()||b.isRemoved()||f.world.getEntity(b.getUUID())!=b||!commit(f))throw Decline.TOKEN;
        return true;
    }
    public static boolean marked(Entity p){
        return p instanceof LightArrowProjectile&&p.level() instanceof ServerLevel&&p.getPersistentData().getBoolean(TAG);
    }
    private static boolean live(LightArrowProjectile p,Body binding,Entity target){
        if(binding==null)return false;
        var f=binding.cast;var v=p.getDeltaMovement();var from=p.position();
        if(!f.armed||f.revoked||ACTIVE.get(f.actor)!=f||f.world.getEntity(p.getUUID())!=p||p.isRemoved()||p.getAge()>LIMIT
            ||f.world.getGameTime()-f.born>LIMIT||target!=null&&target!=f.foe||!stable(f.actor,f.foe,f.skill)
            ||!ProjectedNativeSkill.matches(p,f.skill,binding.projection)||!shape(f,p)
            ||p.isInLiquid()||!Double.isFinite(v.lengthSqr())||v.lengthSqr()<=0D||v.lengthSqr()>9D||from.distanceToSqr(f.point)>256D)return false;
        return sight(f.world,p,from,from.add(v))&&(target==null||sight(f.world,p,from,f.foe.getEyePosition()));
    }
    public static boolean allow(Entity p,Entity t){
        if(!marked(p))return true;
        var b=BODIES.get(p);
        return b!=null&&(!b.contacted||CONTACT.get()==p)&&live((LightArrowProjectile)p,b,t);
    }
    public static void impact(Entity p,Entity t,Runnable original){
        if(!(p instanceof LightArrowProjectile shot)||!marked(shot))return;
        var b=BODIES.get(shot);
        if(b==null||b.contacted||CONTACT.get()!=null||!live(shot,b,t))return;
        b.contacted=true;
        CONTACT.set(shot);
        try{original.run();}finally{CONTACT.remove();shot.discard();}
    }
    public static boolean damage(Entity p,Entity target,DamageSource source,float amount){
        if(!marked(p))return true;
        var b=BODIES.get(p);
        if(b==null||b.spent||CONTACT.get()!=p||!allow(p,target)||amount!=RAW||source==null||source.getDirectEntity()!=p
            ||source.getEntity()!=b.cast.actor||!source.is(TensuraDamageTypes.LIGHT_ELEMENTAL)||!(source instanceof TensuraDamageSource nativeSource)
            ||nativeSource.tensura$getAbilityMode()!=0
            ||!ProjectedNativeSkill.matches(nativeSource.tensura$getAbilityInstance(),b.cast.skill,b.projection))return false;
        b.spent=true;return true;
    }
    private static void retire(Cast f){
        if(f.ending)return;
        f.revoked=true;f.ending=true;
        ACTIVE.remove(f.actor,f);
        for(var p:f.children){BODIES.remove(p);if(!p.isRemoved())p.discard();}
    }
    private static void retarget(Cast f,LivingChangeTargetEvent e){
        if(e.getEntity()==f.actor&&e.getNewAboutToBeSetTarget()!=f.foe||e.getEntity()==f.foe&&e.getNewAboutToBeSetTarget()!=f.actor)f.revoked=true;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=FRAME.get();if(f!=null)retarget(f,e);
        for(var x:new ArrayList<>(ACTIVE.values()))retarget(x,e);
        for(var x:new ArrayList<>(PREPARED.entrySet())){
            var p=x.getValue();
            if(e.getEntity()==x.getKey()&&e.getNewAboutToBeSetTarget()!=p.foe
                ||e.getEntity()==p.foe&&e.getNewAboutToBeSetTarget()!=x.getKey())p.revoked=true;
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var ent=e.getEntity();var f=FRAME.get();
        if(f!=null&&(ent==f.actor||ent==f.foe))f.revoked=true;
        // The leave callback may run in the entity section manager's traversal.
        // Revoke now; the post tick owns optional discard and the tombstones remain fenced.
        for(var x:new ArrayList<>(ACTIVE.values()))if(ent==x.actor||ent==x.foe)x.revoked=true;
        for(var x:new ArrayList<>(PREPARED.entrySet()))if(ent==x.getKey()||ent==x.getValue().foe)x.getValue().revoked=true;
        if(marked(ent)){var b=BODIES.get(ent);if(b!=null&&!b.cast.armed)b.cast.revoked=true;}
    }
    static void tick(ServerTickEvent.Post e){
        PREPARED.entrySet().removeIf(x->x.getValue().world.getServer()==e.getServer()
            &&(x.getKey().isRemoved()||x.getValue().world.getGameTime()-x.getValue().born>CAST+5));
        for(var f:new ArrayList<>(ACTIVE.values()))if(f.world.getServer()==e.getServer()&&
            (f.revoked||f.world.getGameTime()-f.born>LIMIT||f.children.stream().allMatch(Entity::isRemoved)||!stable(f.actor,f.foe,f.skill)))retire(f);
    }
    static void stopped(ServerStoppedEvent e){
        for(var f:new ArrayList<>(ACTIVE.values()))if(f.world.getServer()==e.getServer())retire(f);
        PREPARED.entrySet().removeIf(x->x.getValue().world.getServer()==e.getServer());
        NEXT.keySet().removeIf(a->a.level().getServer()==e.getServer());
    }
}
