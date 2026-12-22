package dev.tensura.aci;


import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.magic.aspectual.earth.MudSpearsMagic;
import io.github.manasmods.tensura.ability.magic.aspectual.ice.IcicleSpearMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.magic.spike.IcicleSpikeEntity;
import io.github.manasmods.tensura.entity.magic.spike.MudSpikeEntity;
import io.github.manasmods.tensura.entity.magic.spike.SpikeEntity;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Core native ground-spike families. Uses original grounded mob and exact native spawned geometry, not replacement damage. */
public enum ScopedCoreSpikes implements AciApi.Adapter {
    ICE("icicle_spear",IcicleSpearMagic.class,IcicleSpikeEntity.class,1,120,40000),
    MUD("mud_spears",MudSpearsMagic.class,MudSpikeEntity.class,2,80,70000);
    private static final String MARK="tensura_aci_scoped_core_spike";
    private final ResourceLocation id;
    private final Class<? extends Magic> spell;
    private final Class<? extends SpikeEntity> body;
    private final int modes,cast,mp;
    ScopedCoreSpikes(String id,Class<? extends Magic> spell,Class<? extends SpikeEntity> body,int modes,int cast,int mp){
        this.id=ResourceLocation.parse("tensura:"+id);this.spell=spell;this.body=body;this.modes=modes;this.cast=cast;this.mp=mp;
    }
    private record Preparation(WeakReference<Mob> foe,WeakReference<ManasSkillInstance> skill,Vec3 point,int key,long born){}
    private static final class Cast {
        final ScopedCoreSpikes row;
        final WeakReference<Mob> actor, foe;
        final WeakReference<ManasSkillInstance> skill;
        final ServerLevel world;
        final Vec3 point;
        final int key, expected;
        final long born;
        final List<WeakReference<SpikeEntity>> bodies=new ArrayList<>(9);
        boolean enteringRelease,entered,selected,attempted,paid,armed,revoked;
        Cast(ScopedCoreSpikes r,Mob a,Mob t,ManasSkillInstance i,int k,Vec3 point,int expected){
            row=r;actor=new WeakReference<>(a);foe=new WeakReference<>(t);skill=new WeakReference<>(i);
            this.point=point;key=k;this.expected=expected;world=(ServerLevel)a.level();born=world.getGameTime();
        }
    }
    private record Body(Cast cast,Vec3 point,net.minecraft.nbt.CompoundTag projection){}
    private static final ThreadLocal<Cast> INPUT=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Preparation> PREPARED=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Cast> GROUPS=new WeakHashMap<>();
    private static final WeakHashMap<SpikeEntity,Body> BODIES=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    static ScopedCoreSpikes adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.scopedCoreSpikes
            ||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()||i==null)return null;
        for(var row:values())if(row.id.equals(i.getSkillId())&&i.getModes()==row.modes&&i.getSkill().getClass()==row.spell)return row;
        return null;
    }
    private boolean config(Mob a,ManasSkillInstance i){
        var m=(Magic)i.getSkill();var conf=ConfigRegistry.getConfig(AspectualMagicConfig.class);
        if(m.getDefaultCastTime()!=cast||m.getCastingTime(i,a)!=cast||m.getMagiculeCost(a,i,0)!=mp||m.getAuraCost(a,i,0)!=0)return false;
        if(this==ICE){var c=conf.IcicleSpear;
            return c.castTime==cast&&c.magiculeCost==mp&&c.range==20&&c.icicleRadius==3&&c.icicleRadiusMastered==4
                &&c.magicDamage==200&&c.cooldown==5&&c.cooldownMastered==3;}
        var c=conf.MudSpears;
        return c.castTime==cast&&c.castTimeMudHand==40&&c.magiculeCost==mp&&c.range==20&&c.earthDamage==50
            &&c.magicDamage==250&&c.magicDamageBonus==50&&c.cooldown==3&&c.cooldownMastered==1
            &&"mud_spears.target".equals(m.getModeId(i,0));
    }
    private static boolean loaded(ServerLevel w,AABB box){return w.getWorldBorder().isWithinBounds(box)
        &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));}
    private static boolean common(ScopedCoreSpikes row,Mob a,Mob t,ManasSkillInstance i){
        if(row==null||a==null||t==null||adapter(i)!=row||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()
            ||!a.canAttack(t)||!t.canAttack(a)||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||t.isPassenger()
            ||a.isVehicle()||t.isVehicle()||a.isUsingItem()||a.isShiftKeyDown()||a.isSleeping()||a.isInLiquid()||t.isInLiquid()
            ||t.isInvulnerable()||t.getType().is(TensuraEntityTags.NO_FORCED_MOVE)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||!i.canInteractSkill(a))return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(row.id).orElse(null)==i;
    }
    private static boolean ground(Mob a,Mob t){
        var w=(ServerLevel)a.level();var box=new AABB(a.position(),t.position()).inflate(9,9,9);
        double distance=a.distanceToSqr(t);
        return distance>=16&&distance<=64&&Math.abs(a.getY()-t.getY())<=.5&&a.onGround()&&t.onGround()
            &&loaded(w,box)&&w.getBlockState(t.getOnPos().below()).isSolid()&&a.hasLineOfSight(t);
    }
    private static boolean reserve(Mob a,ScopedCoreSpikes r){
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=r.mp+Math.max(1,max*.1);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        if(r==null||!(a.getTarget() instanceof Mob t)||!common(r,a,t,i)||!ground(a,t)||!r.config(a,i)
           ||i.isMastered(a)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!reserve(a,r)||busy(a)
           ||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        return ((ServerLevel)a.level()).getEntitiesOfClass(SpikeEntity.class,a.getBoundingBox().inflate(18),b->b.getOwner()==a).isEmpty();
    }
    private static boolean busy(Mob a){var c=GROUPS.get(a);return c!=null&&!c.revoked&&c.world.getGameTime()<=c.born+24;}
    private static boolean look(Mob a,Mob t){
        var w=(ServerLevel)a.level();var eye=a.getEyePosition();var end=eye.add(a.getViewVector(1).scale(20));
        return loaded(w,new AABB(eye,end).inflate(1))&&ObjectSelectionHelper.getTargetingEntity(a,20D,false,true)==t;
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 62;}
    public double range(Mob a,ManasSkillInstance i){return 8;}
    public int castTicks(Mob a,ManasSkillInstance i){return cast;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob mob)||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,mob.getEyePosition());a.setYHeadRot(a.getYRot());
        return look(a,mob);
    }
    private static boolean slot(Mob a,ManasSkillInstance i,int key){
        var b=TensuraStorages.getAbilityFrom(a);return b!=null&&b.isAbilityInActivePreset(key,i.getSkill(),0);
    }
    private static Vec3 icicle(ManasSkillInstance i){
        var data=i.getOrCreateTag();return new Vec3(data.getDouble("icicleX"),data.getDouble("icicleY"),data.getDouble("icicleZ"));
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        var row=adapter(i);
        if(INPUT.get()!=null||row==null||!(t instanceof Mob foe)||!aim(a,t,i)||!slot(a,i,key))return false;
        PREPARED.remove(a);
        if(row==MUD)return original.getAsBoolean();
        Vec3 point=t.position();
        if(point.equals(Vec3.ZERO))return false;
        var c=new Cast(row,a,foe,i,key,point,9);INPUT.set(c);
        try{
            if(!original.getAsBoolean()||!c.selected||c.revoked||!icicle(i).equals(point)||!common(row,a,foe,i)||!slot(a,i,key))return false;
            PREPARED.put(a,new Preparation(new WeakReference<>(foe),new WeakReference<>(i),point,key,c.born));
            return true;
        }catch(Decline ignored){return false;}finally{INPUT.remove();}
    }
    private static boolean payable(Cast c){
        var a=c.actor.get();var t=c.foe.get();var i=c.skill.get();
        return !c.revoked&&common(c.row,a,t,i)&&candidate(a,i)&&look(a,t)&&slot(a,i,c.key)
            &&(!c.enteringRelease||c.row!=ICE||icicle(i).equals(c.point)&&t.position().distanceToSqr(c.point)<=1.44);
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable original){
        var row=adapter(i);if(INPUT.get()!=null||row==null||!(t instanceof Mob foe)||!aim(a,t,i)||!slot(a,i,key))return false;
        var prep=PREPARED.remove(a);Vec3 point=foe.position();
        if(row==ICE){
            if(prep==null||prep.foe.get()!=foe||prep.skill.get()!=i||prep.key!=key
                ||a.level().getGameTime()-prep.born>row.cast+4||!icicle(i).equals(prep.point)||point.distanceToSqr(prep.point)>1.44)return false;
            point=prep.point;
        }
        int expected=row==ICE?9:(int)Math.floor(a.position().distanceTo(point)/2D);
        if(expected<2||expected>9)return false;
        var c=new Cast(row,a,foe,i,key,point,expected);c.enteringRelease=true;boolean ok=false;INPUT.set(c);
        try{
            original.run();
            ok=c.paid&&!c.revoked&&c.bodies.size()==expected&&common(row,a,foe,i)&&slot(a,i,key);
            if(ok){c.armed=true;GROUPS.put(a,c);}
            return ok;
        }catch(Decline ignored){return false;}finally{
            INPUT.remove();
            if(c.paid)NEXT.put(a,c.born+100);
            if(!ok){c.revoked=true;for(var ref:c.bodies){var b=ref.get();if(b!=null)b.discard();}}
        }
    }
    public static final class Decline extends RuntimeException{private Decline(){super(null,null,false,false);}}
    private static Cast forActor(LivingEntity a){var c=INPUT.get();return c!=null&&c.actor.get()==a?c:null;}
    public static boolean claim(LivingEntity a,ManasSkillInstance i,int hold,int key,int mode,boolean release){
        var c=forActor(a);if(c==null)return true;
        if(c.entered||c.skill.get()!=i||c.key!=key||mode!=0||c.revoked||release!=c.enteringRelease)return false;
        if(release&&(hold<c.row.cast||hold>c.row.cast+2||!payable(c)))return false;
        if(!release&&(c.row!=ICE||!payable(c)))return false;
        c.entered=true;return true;
    }
    public static LivingEntity select(LivingEntity actor,double reach,boolean first,boolean second,LivingEntity chosen){
        var c=forActor(actor);if(c==null)return chosen;
        if(!c.entered||c.selected||chosen!=c.foe.get()||reach!=20D||first||!second||!payable(c))throw new Decline();
        c.selected=true;return chosen;
    }
    public static boolean allowMudHand(LivingEntity actor,boolean nativeValue){
        var c=forActor(actor);if(c!=null&&c.entered&&c.row==MUD&&nativeValue)throw new Decline();
        return nativeValue;
    }
    public static boolean payment(LivingEntity actor,ManasSkillInstance i,int mode,BooleanSupplier original){
        var c=forActor(actor);if(c==null)return original.getAsBoolean();
        if(!c.entered||c.attempted||i!=c.skill.get()||mode!=0||c.row==MUD&&!c.selected||!payable(c))return true;
        c.attempted=true;var ep=TensuraStorages.getExistenceFrom(actor);
        double before=ep.getMagicule(),aura=ep.getAura();
        if(original.getAsBoolean())return true;
        c.paid=ep==TensuraStorages.getExistenceFrom(actor)&&Math.abs(before-ep.getMagicule()-c.row.mp)<1e-5&&ep.getAura()==aura;
        return !c.paid||c.revoked;
    }
    private static boolean safe(Cast c,SpikeEntity b){
        var a=c.actor.get();var t=c.foe.get();var i=c.skill.get();var p=b.position();
        return b.level()==c.world&&b.getClass()==c.row.body&&b.getOwner()==a&&i!=null&&b.getMode()==0
            &&b.getMpCost()==c.row.mp&&b.getApCost()==0&&b.getBurnTicks()==0&&b.getKnockForce()==0&&b.getMobEffect()==null
            &&b.getContactDamage()==0&&b.getAoeDamage()==0&&b.getBreakEffect()==null&&!b.isPushEntityUp()
            &&b.getExtendingTick()==4&&Float.isFinite(b.getSize())&&b.getSize()>0&&b.getSize()<=9
            &&b.getSecondaryDamage()==(c.row==ICE?200F:250F)&&Float.isFinite(b.getDamage())&&b.getDamage()>=0
            &&(c.row==ICE?b.getDamage()<=100:b.getDamage()==50)
            &&p.distanceToSqr(c.point)<=36&&loaded(c.world,b.getBoundingBox().inflate(9))
            &&a!=null&&t!=null&&Math.abs(p.y-c.point.y)<=1.1;
    }
    public static boolean spawn(Level w,Entity e,LivingEntity owner,ManasSkillInstance i,BooleanSupplier original){
        var c=forActor(owner);if(c==null)return original.getAsBoolean();
        if(!c.paid||c.revoked||w!=c.world||i!=c.skill.get()||!(e instanceof SpikeEntity b)||c.bodies.size()>=c.expected
            ||!common(c.row,c.actor.get(),c.foe.get(),i)||!safe(c,b))throw new Decline();
        if(c.row==ICE&&c.bodies.isEmpty()&&b.position().distanceToSqr(c.point.add(0,.1,0))>1e-6)throw new Decline();
        var projection=ProjectedNativeSkill.seal(b,i);if(projection==null)throw new Decline();
        var ref=new WeakReference<>(b);
        b.getPersistentData().putBoolean(MARK,true);BODIES.put(b,new Body(c,b.position(),projection));c.bodies.add(ref);
        if(!original.getAsBoolean()||c.world.getEntity(b.getUUID())!=b||b.isRemoved()||c.revoked){b.discard();throw new Decline();}
        return true;
    }
    public static boolean marked(Entity e){return e instanceof SpikeEntity&&e.level() instanceof ServerLevel&&e.getPersistentData().getBoolean(MARK);}
    public static boolean live(Entity e){
        if(!marked(e))return true;
        var b=(SpikeEntity)e;var lease=BODIES.get(b);if(lease==null)return false;
        var c=lease.cast;var a=c.actor.get();var t=c.foe.get();var i=c.skill.get();
        return c.armed&&!c.revoked&&a!=null&&GROUPS.get(a)==c&&c.world.getEntity(b.getUUID())==b&&!b.isRemoved()
            &&c.world.getGameTime()<=c.born+24&&b.position().equals(lease.point)&&common(c.row,a,t,i)&&safe(c,b)
            &&ProjectedNativeSkill.matches(b,i,lease.projection)
            &&a.hasLineOfSight(t)&&t.distanceToSqr(c.point)<=49;
    }
    public static boolean allow(Entity body,Entity target){
        if(!marked(body))return true;
        var b=BODIES.get(body);return b!=null&&b.cast.foe.get()==target&&live(body);
    }
    public static boolean source(Entity target,DamageSource source){
        if(source==null||!marked(source.getDirectEntity()))return true;
        var b=BODIES.get(source.getDirectEntity());
        return b!=null&&source.getEntity()==b.cast.actor.get()&&source instanceof TensuraDamageSource tx
            &&ProjectedNativeSkill.matches(tx.tensura$getAbilityInstance(),b.cast.skill.get(),b.projection)
            &&tx.tensura$getAbilityMode()==0&&allow(source.getDirectEntity(),target);
    }
    public static List<Entity> filter(Entity e,List<Entity> targets){return !marked(e)?targets:targets.stream().filter(t->allow(e,t)).toList();}
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var caster=INPUT.get();if(caster!=null)revoke(caster,e);
        for(var c:GROUPS.values())revoke(c,e);
        PREPARED.entrySet().removeIf(p->p.getKey()==e.getEntity()&&e.getNewAboutToBeSetTarget()!=p.getValue().foe.get()
            ||p.getValue().foe.get()==e.getEntity()&&e.getNewAboutToBeSetTarget()!=p.getKey());
    }
    private static void revoke(Cast c,LivingChangeTargetEvent e){
        var a=c.actor.get();var t=c.foe.get();
        if(e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a)c.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent event){
        var e=event.getEntity();if(e instanceof SpikeEntity b)BODIES.remove(b);
        if(e instanceof Mob m){var c=GROUPS.remove(m);if(c!=null)c.revoked=true;
            for(var q:GROUPS.values())if(q.foe.get()==m)q.revoked=true;
            PREPARED.entrySet().removeIf(p->p.getKey()==m||p.getValue().foe.get()==m);}
    }
}
