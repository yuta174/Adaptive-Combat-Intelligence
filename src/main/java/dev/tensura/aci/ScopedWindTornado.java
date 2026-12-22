package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.magic.aspectual.wind.TornadoBladeMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.projectile.magic.WindTornadoProjectile;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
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

/** Native unmastered entity-triggered tornado: one learned entry, exact body, original recipient. */
public enum ScopedWindTornado implements AciApi.Adapter {
    INPUT;
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:tornado_blade");
    private static final String MARK="tensura_aci_scoped_wind_tornado";
    private static final int CAST=50,MP=40_000,RANGE=12;
    public interface SpellHook{}
    public interface BodyHook{}
    private static final ThreadLocal<Run> RELEASE=new ThreadLocal<>();
    private static final ThreadLocal<WindTornadoProjectile> HITTING=new ThreadLocal<>();
    private static final Map<Mob,Run> LIVE=new IdentityHashMap<>();
    private static final Map<WindTornadoProjectile,Run> BODIES=new IdentityHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final class Run{
        final Mob actor,foe; final ManasSkillInstance skill;final int slot;final ServerLevel w;final long started;
        WindTornadoProjectile body;CompoundTag projection;
        boolean entered,attempted,paid,armed,revoked,spent,contact;
        Run(Mob a,Mob t,ManasSkillInstance i,int k){actor=a;foe=t;skill=i;slot=k;w=(ServerLevel)a.level();started=w.getGameTime();}
        boolean slot(){var l=TensuraStorages.getAbilityFrom(actor);return l!=null&&l.isAbilityInActivePreset(slot,skill.getSkill(),0);}
        boolean eligible(){return !revoked&&slot()&&allowed(actor,foe,skill,true);}
    }
    static boolean shape(ManasSkillInstance i){
        return i!=null&&i.getSkill() instanceof SpellHook&&i.getSkill().getClass()==TornadoBladeMagic.class
            &&ID.equals(i.getSkillId())&&i.getModes()==1&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&Settings.scopedWindTornado&&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static boolean loaded(ServerLevel w,AABB b){return
        Double.isFinite(b.minX)&&Double.isFinite(b.minY)&&Double.isFinite(b.minZ)&&Double.isFinite(b.maxX)
        &&Double.isFinite(b.maxY)&&Double.isFinite(b.maxZ)&&w.getWorldBorder().isWithinBounds(b)
        &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static boolean config(Mob a,ManasSkillInstance i,boolean casting){
        if(!(i.getSkill() instanceof Magic m)||m.getMagiculeCost(a,i,0)!=MP||m.getAuraCost(a,i,0)!=0
            ||m.getDefaultCastTime()!=CAST||m.getCastingTime(i,a)!=CAST||casting&&m.isCastingBlocked(i,a))return false;
        var c=ConfigRegistry.getConfig(AspectualMagicConfig.class).TornadoBlade;
        return c!=null&&c.castTime==CAST&&c.magiculeCost==MP&&c.windDamage==25&&c.magicDamage==150
            &&c.hitRadius==3&&c.burstDelay==20&&c.cooldown==3;
    }
    private static boolean allowed(Mob a,Mob t,ManasSkillInstance i,boolean casting){
        if(!shape(i)||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.isRemoved()||t.isRemoved()
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||!t.isPickable()||t.isInvulnerable()
            ||a.isPassenger()||a.isVehicle()||t.isVehicle()||t.isPassenger()||a.isInLiquid()||t.isInLiquid()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.getTarget()!=t||t.getTarget()!=a
            ||a.distanceToSqr(t)>(casting?RANGE*RANGE:18*18)||casting&&a.distanceToSqr(t)<9||!a.hasLineOfSight(t)
            ||TensuraGameRules.canSkillGrief(w)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||!Combat.ordinaryMovementMob(a)||!Combat.ordinaryMovementMob(t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||i.isMastered(a)||casting&&i.getMastery()+8>=i.getMaxMastery()
            ||!i.canInteractSkill(a)||!config(a,i,casting)||!loaded(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(8)))return false;
        var s=SkillAPI.getSkillsFrom(a);return s!=null&&s.getSkill(ID).orElse(null)==i;
    }
    private static boolean reserve(Mob a){
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=MP+Math.max(1,max*.1D);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&allowed(a,t,i,true)&&!LIVE.containsKey(a)&&BODIES.size()<32
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&reserve(a)
            &&(i.getTag()==null||i.getTag().getInt("MagicCircleID")==0);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public double range(Mob a,ManasSkillInstance i){return RANGE;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return CAST;}
    @Override public double priority(){return 69;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean busy(Mob a){return LIVE.containsKey(a);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getEyePosition());a.setYHeadRot(a.getYRot());return true;
    }
    private static boolean clearPath(ServerLevel w,Entity source,Vec3 start,Vec3 end){
        return loaded(w,new AABB(start,end).inflate(1D))
            &&w.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,source)).getType()==HitResult.Type.MISS;
    }
    private static boolean aiming(Run f){
        Vec3 start=f.actor.getEyePosition(),dir=f.actor.getLookAngle().normalize();
        Vec3 end=start.add(dir.scale(RANGE+1));
        return Double.isFinite(dir.lengthSqr())&&dir.lengthSqr()>.99
            &&f.foe.getBoundingBox().inflate(.18D).clip(start,end).isPresent()
            &&clearPath(f.w,f.actor,start,f.foe.getEyePosition());
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int k,Runnable nativeRelease){
        if(RELEASE.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var f=new Run(a,foe,i,k);if(!f.eligible()||!aiming(f))return false;
        RELEASE.set(f);boolean ok=false;
        try{
            nativeRelease.run();
            ok=f.entered&&f.paid&&f.body!=null&&!f.revoked&&f.w.getEntity(f.body.getUUID())==f.body
                &&bodyShape(f,f.body)&&i.getCoolDown(0)==3&&f.eligible();
            if(ok){f.armed=true;LIVE.put(a,f);}
            return ok;
        }catch(Declined|Combat.InputDeclined no){return false;}finally{
            RELEASE.remove();
            if(f.paid)NEXT.put(a,f.started+(ok?110:60));
            if(!ok)end(f);
        }
    }
    private static Run scope(LivingEntity a){var f=RELEASE.get();return f!=null&&f.actor==a?f:null;}
    private static void foreign(LivingEntity a){
        if(a instanceof Mob m&&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()){
            var old=LIVE.get(m);if(old!=null)end(old);
        }
    }
    public static boolean entry(LivingEntity a,ManasSkillInstance i,int held,int k,int mode){
        var f=scope(a);if(f==null){foreign(a);return true;}
        if(f.entered||f.skill!=i||f.slot!=k||mode!=0||held<CAST||held>CAST+2||!f.eligible()||!aiming(f))return false;
        f.entered=true;return true;
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=scope(a);if(f==null)return original.getAsBoolean();
        if(f.skill!=i||mode!=0||!f.entered||f.attempted||!f.eligible()||!aiming(f)||!reserve(f.actor)
            ||i.onCoolDown(0)||!i.canActivateSkill(a,0))return true;
        f.attempted=true;var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        if(original.getAsBoolean())return true;
        f.paid=e==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-e.getMagicule()-MP)<1.e-5&&ap==e.getAura();
        return !f.paid||!f.eligible()||!aiming(f);
    }
    private static boolean bodyShape(Run f,WindTornadoProjectile b){
        return b.getClass()==WindTornadoProjectile.class&&b instanceof BodyHook&&!b.isRemoved()&&b.getOwner()==f.actor&&b.level()==f.w
            &&b.isNoGravity()&&!b.noPhysics&&!b.isPiercingBlock()&&!b.isPiercingEntity()&&b.getDelayTick()==0
            &&b.getHomingTarget()==null&&b.getLookDistance()==0&&b.getMode()==0&&b.getMpCost()==MP&&b.getApCost()==0&&b.getMagicCircle()==null
            &&b.getHitRadius()==3&&b.getDamage()==25&&b.getSecondaryDamage()==150&&b.getSpeed()==1
            &&b.getLife()==100&&b.getOnExplodeBlades()==0&&b.getBladeDamage()==0&&b.getPullForce()==.20f
            &&b.getExplosionRadius()==0&&b.getArmorHurt()==0&&!b.isIgnoreInvulnerabilityOnHit()
            &&b.getEffectRange()==0&&b.getKnockForce()==0&&b.getMobEffect()==null&&b.getBurnTicks()==0
            &&b.isElementalAttack()&&b.getElement()==Element.WIND&&ProjectedNativeSkill.matches(b,f.skill,f.projection);
    }
    public static boolean add(Level w,Entity e,LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=scope(a);if(f==null)return original.getAsBoolean();
        if(f.skill!=i||mode!=0||w!=f.w||!f.paid||!f.eligible()||!aiming(f)||f.body!=null
            ||!(e instanceof WindTornadoProjectile b))throw new Declined();
        f.projection=ProjectedNativeSkill.seal(b,i);
        if(!bodyShape(f,b)||b.getAge()!=0||b.isBursting()||b.getBurstDelay()!=33
            ||b.position().distanceToSqr(a.getEyePosition().add(a.getLookAngle().normalize()))>1.e-6
            ||b.getDeltaMovement().distanceToSqr(a.getLookAngle().normalize())>1.e-5)throw new Declined();
        b.getPersistentData().putBoolean(MARK,true);f.body=b;BODIES.put(b,f);
        if(!original.getAsBoolean()||b.isRemoved()||f.w.getEntity(b.getUUID())!=b||!f.eligible())throw new Declined();
        return true;
    }
    public static boolean marked(Entity e){return e instanceof WindTornadoProjectile b&&b.getPersistentData().getBoolean(MARK);}
    private static boolean ready(Run f,WindTornadoProjectile b){
        if(f==null||!f.armed||f.revoked||LIVE.get(f.actor)!=f||f.body!=b||f.w.getEntity(b.getUUID())!=b
            ||!bodyShape(f,b)||!allowed(f.actor,f.foe,f.skill,false)||f.w.getNearestPlayer(b,64)!=null
            ||f.w.getGameTime()-f.started>55||b.distanceToSqr(f.actor)>24*24||b.isInLiquid())return false;
        var v=b.getDeltaMovement();
        return Double.isFinite(v.lengthSqr())&&v.lengthSqr()<=1.00001
            &&loaded(f.w,b.getBoundingBox().expandTowards(v).inflate(7))
            &&(b.isBursting()?f.contact&&b.getBurstDelay()>=0&&b.getBurstDelay()<=33
                :b.getBurstDelay()==33&&f.w.getGameTime()-f.started<=19&&clearPath(f.w,b,b.position(),b.position().add(v)));
    }
    public static boolean step(WindTornadoProjectile b){
        if(!marked(b))return true;
        var f=BODIES.get(b);if(ready(f,b))return true;
        if(f==null)b.discard();else end(f);return false;
    }
    public static boolean allow(Entity b,Entity target){
        if(!marked(b))return true;
        var p=(WindTornadoProjectile)b;var f=BODIES.get(p);
        return ready(f,p)&&(target==null||f.foe==target&&clearPath(f.w,b,b.position(),f.foe.getEyePosition()));
    }
    public static boolean flightContact(Entity b,Entity target){
        return !marked(b)||!((WindTornadoProjectile)b).isBursting()&&allow(b,target);
    }
    public static void contact(Entity b,Entity target,Runnable original){
        if(!marked(b)){original.run();return;}
        var p=(WindTornadoProjectile)b;var f=BODIES.get(p);
        if(f!=null&&!f.contact&&flightContact(b,target)){f.contact=true;original.run();}
    }
    public static boolean write(DamageSource source,Entity target){
        var direct=source==null?null:source.getDirectEntity();if(!marked(direct))return true;
        var b=(WindTornadoProjectile)direct;var f=BODIES.get(b);
        return f!=null&&HITTING.get()==b&&b.getBurstDelay()==13&&allow(b,target)&&source.getEntity()==f.actor
            &&source.is(TensuraDamageTypes.WIND_ELEMENTAL)&&source instanceof TensuraDamageSource ds
            &&ds.tensura$getAbilityMode()==0&&ProjectedNativeSkill.matches(ds.tensura$getAbilityInstance(),f.skill,f.projection);
    }
    public static boolean hitCall(WindTornadoProjectile b,Entity t,BooleanSupplier original){
        if(!marked(b))return original.getAsBoolean();
        var f=BODIES.get(b);if(f==null||f.spent||HITTING.get()!=null||b.getBurstDelay()!=13||!allow(b,t))return false;
        f.spent=true;HITTING.set(b);try{return original.getAsBoolean();}finally{HITTING.remove();}
    }
    public static boolean ordinaryHit(Entity b,Entity t){return !marked(b)||HITTING.get()==b&&allow(b,t);}
    public static boolean pull(WindTornadoProjectile b,LivingEntity t,Vec3 v){
        if(!marked(b))return true;
        var f=BODIES.get(b);if(f==null||!b.isBursting()||b.getBurstDelay()<=13||!allow(b,t)
            ||!Double.isFinite(v.lengthSqr())||v.lengthSqr()>1.00001)return false;
        var sweep=t.getBoundingBox().expandTowards(v);
        return loaded(f.w,sweep)&&f.w.noCollision(t,sweep);
    }
    private static void end(Run f){
        if(f.revoked)return;
        f.revoked=true;LIVE.remove(f.actor,f);var b=f.body;
        if(b!=null){BODIES.remove(b,f);if(!b.isRemoved())b.discard();}
    }
    public static void target(LivingChangeTargetEvent ev){
        if(ev.isCanceled()||!(ev.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var m=ev.getEntity();var n=ev.getNewAboutToBeSetTarget();var r=RELEASE.get();
        if(r!=null&&(m==r.actor&&n!=r.foe||m==r.foe&&n!=r.actor))end(r);
        for(var f:new ArrayList<>(LIVE.values()))if(m==f.actor&&n!=f.foe||m==f.foe&&n!=f.actor)end(f);
    }
    public static void leave(EntityLeaveLevelEvent ev){
        var e=ev.getEntity();var r=RELEASE.get();if(r!=null&&(e==r.body||e==r.actor||e==r.foe))end(r);
        for(var f:new ArrayList<>(LIVE.values()))if(e==f.body||e==f.actor||e==f.foe)end(f);
    }
    public static void post(ServerTickEvent.Post ev){
        for(var f:new ArrayList<>(LIVE.values()))if(!ready(f,f.body))end(f);
    }
    public static void stopped(ServerStoppedEvent ev){
        for(var f:new ArrayList<>(LIVE.values()))end(f);NEXT.clear();
    }
}
