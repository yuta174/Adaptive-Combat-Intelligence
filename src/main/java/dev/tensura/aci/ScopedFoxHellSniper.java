package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.magic.beam.BeamProjectile;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Paid native charge -> Fox normal circle -> native homing beam. Never substitutes an effect. */
public enum ScopedFoxHellSniper implements AciApi.Adapter {
    INPUT;
    public static final String SKILL="com.foxablazeultimate.ability.skill.hellsniper.HellSniperSkill";
    public static final String CIRCLE="com.foxablazeultimate.entity.HellSniperCircleEntity";
    public static final String BEAM="com.foxablazeultimate.entity.HellSniperBeamEntity";
    private static final ResourceLocation ID=ResourceLocation.parse("foxablazeultimate:hell_sniper");
    private static final String SEAL="aci_fox_hell_sniper_v1";
    private static final int HOLD=40, FIRE=113, POST=6, COOLDOWN=3;
    private static final double COST=5000D, RAY=100D, RANGE=32D;
    public interface Woven {}
    public interface Body {
        Lease aci$sniper();
        void aci$sniper(Lease f);
        Optional<UUID> getTargetId();
    }
    public interface Circle extends Body {
        Optional<UUID> getOwnerId();
        long getCastStart();
        int getFireAtTicks();
        int getPostFireDurationTicks();
        boolean isInfiniteSniping();
    }
    public static final class Lease {
        final WeakReference<Mob> actor,foe;
        final WeakReference<ManasSkillInstance> skill;
        final WeakReference<ServerLevel> world;
        final int key;
        final UUID token=UUID.randomUUID();
        final long opened;
        int ticks;
        long circleTime,beamTime;
        WeakReference<Entity> circle=new WeakReference<>(null),beam=new WeakReference<>(null);
        Vec3 from;
        boolean press,entered,aimed,tried,paid,official,launchTried,fired,hit,closed;
        Lease(Mob a,Mob t,ManasSkillInstance i,int key) {
            actor=new WeakReference<>(a);foe=new WeakReference<>(t);skill=new WeakReference<>(i);
            world=new WeakReference<>((ServerLevel)a.level());this.key=key;opened=a.level().getGameTime();
        }
    }
    private enum Phase { PRESS,HOLD,RELEASE,FIRE }
    private record Dispatch(Lease f,Phase phase){}
    private static final ThreadLocal<Dispatch> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Lease> PAIRS=new WeakHashMap<>(), INPUTS=new WeakHashMap<>();
    // Keep the exact synthetic key briefly after revoking the effect. ManasCore may dispatch
    // a native interruption release after ACI returns false and restores the temporary slot.
    private static Lease leasedInput(Mob a,ManasSkillInstance i){
        var f=INPUTS.get(a);
        if(f==null||f.skill.get()!=i)return null;
        long elapsed=a.level().getGameTime()-f.opened;
        if(a.level()!=f.world.get()||elapsed<0||elapsed>HOLD+8){INPUTS.remove(a,f);return null;}
        return f;
    }
    private static final Map<Mob,Long> BACKOFF=new WeakHashMap<>();
    private static final class Rejected extends RuntimeException { Rejected(){super(null,null,false,false);} }
    private static final class Install {
        static final boolean MATCH=pinned();
        private static boolean pinned(){
            try{
                return OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
                    &&NightmareDiscovery.hasDigest("foxablazeultimate","90cab0f9274f804e2e6eafac15dd1521385d317a563a0583661e089d911e5472");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return false;}
        }
    }
    static ScopedFoxHellSniper adapter(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(SKILL)
            &&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.foxHellSniper&&Install.MATCH
            &&(i.getModes()==1||i.getModes()==2)?INPUT:null;
    }
    private static boolean config(){
        try{
            var klass=Class.forName("com.foxablazeultimate.config.HellSniperConfig",false,ScopedFoxHellSniper.class.getClassLoader());
            var c=klass.getMethod("settings").invoke(null);var k=c.getClass();
            return k.getField("targetingRange").getDouble(c)==RAY&&k.getField("magiculeCost").getDouble(c)==COST
                &&k.getField("cooldownSeconds").getInt(c)==COOLDOWN&&k.getField("snipingChargeSeconds").getInt(c)*20==HOLD
                &&k.getField("appearanceDurationTicks").getInt(c)==3&&k.getField("aimingDurationTicks").getInt(c)==80
                &&k.getField("firingWarmupTicks").getInt(c)==30&&k.getField("postFireDurationTicks").getInt(c)==POST
                &&k.getField("damage").getDouble(c)==500D&&k.getField("damageMastered").getDouble(c)==800D
                &&k.getField("projectileSpeed").getDouble(c)==2D&&k.getField("projectileLaunchDistance").getDouble(c)==1D
                &&k.getField("verticalAimLimitDegrees").getDouble(c)==35D&&k.getField("verticalAimStepDegrees").getDouble(c)==4D;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(a==null||t==null||adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()
            ||a.getTarget()!=t||t.getTarget()!=a||!t.isPickable()||t.isInvulnerable()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isUsingItem()||a.isShiftKeyDown()||a.isSleeping()
            ||a.isInLiquid()||t.isInLiquid()||a.isAlliedTo(t)||t.isAlliedTo(a)||a.distanceToSqr(t)>RANGE*RANGE
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0||!i.canInteractSkill(a))return false;
        var n=i.getTag();
        if(n!=null&&(n.contains("HellSniperInfiniteEnd")||n.contains("HellSniperInfiniteDimension")))return false;
        var book=SkillAPI.getSkillsFrom(a);
        return book!=null&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        var e=TensuraStorages.getExistenceFrom(a); double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=COST+Math.max(1D,max*.1D)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)
            &&i.getSkill() instanceof Skill s&&s.getMagiculeCost(a,i,0)==COST&&s.getAuraCost(a,i,0)==0D;
    }
    private static boolean loaded(ServerLevel w,Vec3 p,Vec3 q,double extra){
        if(p==null||q==null||!Double.isFinite(p.lengthSqr()+q.lengthSqr()))return false;
        var b=new AABB(p,q).inflate(extra);
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean nearOwner(Lease f,Entity b,double range){
        var a=f.actor.get();return a!=null&&b.distanceToSqr(a)<range*range;
    }
    private static boolean unoccupied(Mob a){
        var w=(ServerLevel)a.level();
        return w.getEntities(a,a.getBoundingBox().inflate(40),e->e instanceof Body b&&(
            b instanceof Circle c&&c.getOwnerId().filter(a.getUUID()::equals).isPresent()
            ||e instanceof BeamProjectile beam&&beam.getOwner()==a)).isEmpty();
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!live(a,t,i)||a.distanceToSqr(t)<16D||!a.hasLineOfSight(t)||!budget(a,i))return false;
        var f=freshPair(a);
        return f==null?freshPair(t)==null&&a.level().getGameTime()>=BACKOFF.getOrDefault(a,0L)
            :f.actor.get()==a&&f.foe.get()==t&&f.skill.get()==i&&!f.closed&&!f.official;
    }
    private static boolean ray(Mob a,Mob t){
        var w=(ServerLevel)a.level();var eye=a.getEyePosition();var end=eye.add(a.getLookAngle().scale(RAY));
        return loaded(w,eye,end,.5D)&&ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,RAY,.25D,true,true,true)==t;
    }
    static boolean aim(Mob a,LivingEntity target,ManasSkillInstance i){
        if(target!=a.getTarget()||!(target instanceof Mob t)||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return ray(a,t);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 72D;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public int castTicks(Mob a,ManasSkillInstance i){return HOLD;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slot(Lease f){
        var a=f.actor.get();var i=f.skill.get();var s=a==null?null:TensuraStorages.getAbilityFrom(a);
        return i!=null&&s!=null&&s.isAbilityInActivePreset(f.key,i.getSkill(),0);
    }
    private static Lease freshPair(Mob m){
        var f=PAIRS.get(m);var w=f==null?null:f.world.get();
        if(f!=null&&!f.official&&(w==null||w.getGameTime()-f.opened>HOLD+8)){abort(f);return null;}
        return f;
    }
    private static boolean current(Lease f){
        var a=f.actor.get();var t=f.foe.get();
        return !f.closed&&a!=null&&t!=null&&a.level()==f.world.get()&&PAIRS.get(a)==f&&PAIRS.get(t)==f;
    }
    private static boolean input(Lease f){
        var w=f.world.get();
        return current(f)&&w!=null&&w.getGameTime()>=f.opened&&w.getGameTime()-f.opened<=HOLD+8
            &&live(f.actor.get(),f.foe.get(),f.skill.get())&&slot(f);
    }
    static boolean press(Mob a,LivingEntity foe,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(ACTIVE.get()!=null||!(foe instanceof Mob t)||freshPair(a)!=null||freshPair(t)!=null
            ||!aim(a,t,i)||!config()||!unoccupied(a))return false;
        var f=new Lease(a,t,i,key); if(!slot(f))return false;
        PAIRS.put(a,f);PAIRS.put(t,f);INPUTS.put(a,f);ACTIVE.set(new Dispatch(f,Phase.PRESS));
        boolean ok=false;
        try{ok=stock.getAsBoolean()&&f.press&&input(f);return ok;}
        catch(Rejected ignored){return false;}
        finally{ACTIVE.remove();if(!ok)abort(f);}
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick,BooleanSupplier stock){
        var f=PAIRS.get(a);
        if(ACTIVE.get()!=null||f==null||f.actor.get()!=a||f.foe.get()!=t||f.skill.get()!=i||f.key!=key
            ||!input(f)||f.ticks!=tick||tick>=HOLD||!budget(a,i))return false;
        ACTIVE.set(new Dispatch(f,Phase.HOLD));
        try{if(!stock.getAsBoolean()||!input(f))return false;f.ticks++;return true;}
        catch(Rejected ignored){return false;}
        finally{ACTIVE.remove();}
    }
    static boolean release(Mob a,LivingEntity foe,ManasSkillInstance i,int key,Runnable stock){
        var f=PAIRS.get(a);
        if(ACTIVE.get()!=null||f==null||f.actor.get()!=a||f.foe.get()!=foe||f.skill.get()!=i||f.key!=key
            ||f.ticks!=HOLD||!input(f)||!budget(a,i)||!config()||!ray(a,f.foe.get())||!unoccupied(a))return false;
        ACTIVE.set(new Dispatch(f,Phase.RELEASE));
        try{
            stock.run();
            f.official=f.paid&&f.circle.get()!=null&&input(f)&&i.getCoolDown(0)==COOLDOWN;
            return f.official;
        }catch(Rejected ignored){return false;}
        finally{
            if(f.tried)BACKOFF.put(a,a.level().getGameTime()+60);
            ACTIVE.remove();if(!f.official)abort(f);
        }
    }
    static void finishHold(Mob a,ManasSkillInstance i){
        var f=PAIRS.get(a);if(f!=null&&f.actor.get()==a&&f.skill.get()==i&&!f.official)abort(f);
    }
    private static Dispatch active(LivingEntity a){
        var d=ACTIVE.get();return d!=null&&d.f.actor.get()==a?d:null;
    }
    public static void nativePress(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var d=active(a);
        if(d==null){
            // Stock input wins. Do not adopt or steal the separate native cast.
            if(a instanceof Mob m){
                var old=leasedInput(m,i);if(old!=null)INPUTS.remove(m,old);
                var f=PAIRS.get(m);if(f!=null&&f.actor.get()==m&&f.skill.get()==i)abort(f);
            }
            stock.run();return;
        }
        var f=d.f;
        if(d.phase!=Phase.PRESS||f.press||f.skill.get()!=i||key!=f.key||mode!=0||!input(f))throw new Rejected();
        f.press=true; stock.run();
    }
    public static boolean nativeHold(LivingEntity a,ManasSkillInstance i,int tick,int mode,BooleanSupplier stock){
        var d=active(a);
        if(d==null)return !(a instanceof Mob m&&mode==0&&leasedInput(m,i)!=null)&&stock.getAsBoolean();
        var f=d.f;
        return d.phase==Phase.HOLD&&f.skill.get()==i&&tick==f.ticks&&mode==0&&input(f)&&stock.getAsBoolean();
    }
    public static void nativeRelease(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode,Runnable stock){
        var d=active(a);
        if(d==null){
            if(a instanceof Mob m){
                var f=leasedInput(m,i);
                if(f!=null&&key==f.key&&mode==0)return;
            }
            stock.run();return;
        }
        var f=d.f;
        if(d.phase!=Phase.RELEASE||f.entered||f.skill.get()!=i||key!=f.key||ticks!=HOLD||mode!=0||!input(f))throw new Rejected();
        f.entered=true;stock.run();
    }
    public static LivingEntity picked(LivingEntity a,Supplier<LivingEntity> stock){
        var d=active(a);if(d==null)return stock.get();
        var f=d.f;if(d.phase!=Phase.RELEASE||!f.entered||f.aimed||!input(f))throw new Rejected();
        var t=stock.get();
        if(t!=f.foe.get()||!input(f))throw new Rejected();
        f.aimed=true;return t;
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var d=active(a);if(d==null)return stock.getAsBoolean();
        var f=d.f;
        if(d.phase!=Phase.RELEASE||!f.entered||!f.aimed||f.tried||mode!=0||f.skill.get()!=i||!input(f)||!budget(f.actor.get(),i))return true;
        var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();f.tried=true;
        if(stock.getAsBoolean())return true;
        f.paid=e==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-e.getMagicule()-COST)<1e-6&&e.getAura()==ap;
        return !f.paid||!input(f);
    }
    public static boolean insertCircle(ServerLevel w,Entity e,ManasSkillInstance i,LivingEntity a,LivingEntity t,int mode,BooleanSupplier stock){
        var d=active(a);if(d==null)return stock.getAsBoolean();
        var f=d.f;
        if(!(e instanceof Circle b)||!CIRCLE.equals(e.getClass().getName())||d.phase!=Phase.RELEASE||!f.paid||mode!=0
            ||e.level()!=w||w!=f.world.get()||f.skill.get()!=i||f.foe.get()!=t||f.circle.get()!=null||b.aci$sniper()!=null
            ||b.isInfiniteSniping()||b.getCastStart()!=w.getGameTime()||b.getFireAtTicks()!=FIRE||b.getPostFireDurationTicks()!=POST
            ||b.getOwnerId().filter(a.getUUID()::equals).isEmpty()||b.getTargetId().filter(t.getUUID()::equals).isEmpty()
            ||e.position().distanceToSqr(a.getEyePosition().add(a.getLookAngle().normalize()))>1e-8D
            ||!input(f)||!loaded(w,e.position(),t.getBoundingBox().getCenter(),2D))throw new Rejected();
        f.circleTime=w.getGameTime();f.from=e.position();f.circle=new WeakReference<>(e);
        b.aci$sniper(f); e.getPersistentData().putUUID(SEAL,f.token);
        if(!stock.getAsBoolean()||w.getEntity(e.getUUID())!=e)throw new Rejected();
        return true;
    }
    private static boolean marked(Entity e,Lease f){
        var n=e.getPersistentData();return n.hasUUID(SEAL)&&f.token.equals(n.getUUID(SEAL));
    }
    public static boolean saving(Entity e){return e instanceof Body&&e.getPersistentData().contains(SEAL);}
    private static boolean body(Entity e,Lease f,boolean circle){
        var w=f.world.get();var a=f.actor.get();var t=f.foe.get();
        if(!f.official||w==null||e.level()!=w||e.isRemoved()||!marked(e,f)||w.getEntity(e.getUUID())!=e
            ||!current(f)||!live(a,t,f.skill.get())||!nearOwner(f,e,RANGE+3)||
            !(e instanceof Body b)||b.aci$sniper()!=f||b.getTargetId().filter(t.getUUID()::equals).isEmpty()
            ||!loaded(w,e.position(),t.getBoundingBox().getCenter(),2D))return false;
        long now=w.getGameTime();
        if(circle)return f.circle.get()==e&&b instanceof Circle c&&!c.isInfiniteSniping()
            &&c.getOwnerId().filter(a.getUUID()::equals).isPresent()&&now>=f.circleTime&&now-f.circleTime<=FIRE+POST+2
            &&f.from.equals(e.position());
        return f.beam.get()==e&&e instanceof BeamProjectile p&&p.getOwner()==a&&p.getMode()==0&&now>=f.beamTime&&now-f.beamTime<=60;
    }
    public static void tick(Entity e,boolean circle,Runnable stock){
        if(e.level().isClientSide()||!saving(e)){stock.run();return;}
        var b=(Body)e;var f=b.aci$sniper();
        if(f==null||!body(e,f,circle)){
            if(f==null||f.closed)e.discard();else abort(f);return;
        }
        stock.run();
    }
    public static boolean fire(Entity circle,LivingEntity a,LivingEntity t,Vec3 point,BooleanSupplier stock){
        if(!saving(circle))return stock.getAsBoolean();
        var f=((Body)circle).aci$sniper();
        if(ACTIVE.get()!=null||f==null||f.launchTried||!body(circle,f,true)||!config()
            ||f.actor.get()!=a||f.foe.get()!=t||!f.from.equals(point)||f.world.get().getGameTime()-f.circleTime<FIRE)return false;
        f.launchTried=true;ACTIVE.set(new Dispatch(f,Phase.FIRE));
        try{f.fired=stock.getAsBoolean()&&f.beam.get()!=null;return f.fired;}
        catch(Rejected ignored){return false;}
        finally{ACTIVE.remove();if(!f.fired)abort(f);}
    }
    public static boolean insertBeam(ServerLevel w,Entity e,LivingEntity a,LivingEntity t,Vec3 point,int mode,boolean mastery,BooleanSupplier stock){
        var d=active(a);if(d==null)return stock.getAsBoolean();
        var f=d.f;var c=f.circle.get();var i=f.skill.get();
        if(!(e instanceof Body b)||!(e instanceof BeamProjectile p)||!BEAM.equals(e.getClass().getName())||d.phase!=Phase.FIRE
            ||!f.launchTried||f.beam.get()!=null||!mastery||mode!=0||w!=f.world.get()||e.level()!=w
            ||c==null||!body(c,f,true)||t!=f.foe.get()||!f.from.equals(point)||!point.equals(e.position())
            ||p.getOwner()!=a||p.getMode()!=0||p.getRange()!=100f||p.getDamage()!=(i.isMastered(a)?800f:500f)
            ||p.getMpCost()!=COST||p.getApCost()!=0D||p.getSkill()==null||!ID.equals(p.getSkill().getSkillId())
            ||b.aci$sniper()!=null||b.getTargetId().filter(t.getUUID()::equals).isEmpty())throw new Rejected();
        f.beamTime=w.getGameTime();f.beam=new WeakReference<>(e);
        b.aci$sniper(f);e.getPersistentData().putUUID(SEAL,f.token);
        if(!stock.getAsBoolean()||w.getEntity(e.getUUID())!=e)throw new Rejected();
        return true;
    }
    public static boolean hurt(Entity e,LivingEntity victim,DamageSource source,float amount,BooleanSupplier stock){
        if(!saving(e))return stock.getAsBoolean();
        var f=((Body)e).aci$sniper();
        if(f==null||!f.fired||f.hit||!body(e,f,false)||victim!=f.foe.get()||source.getDirectEntity()!=e||source.getEntity()!=f.actor.get()
            ||!Float.isFinite(amount)||amount<=0||amount!=((BeamProjectile)e).getDamage())return false;
        var a=f.actor.get();f.hit=true;boolean hit=stock.getAsBoolean();
        Combat.projectileOutcome(a,victim,ID,hit);return hit;
    }
    private static void abort(Lease f){revoke(f,true);}
    private static void revoke(Lease f,boolean removeBodies){
        if(f.closed)return;f.closed=true;
        var a=f.actor.get();var t=f.foe.get();if(a!=null)PAIRS.remove(a,f);if(t!=null)PAIRS.remove(t,f);
        if(!removeBodies)return; // Never mutate entity-section iteration from the leave callback.
        var c=f.circle.get();var b=f.beam.get();if(c!=null&&!c.isRemoved())c.discard();if(b!=null&&!b.isRemoved())b.discard();
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity() instanceof Mob m)||!(m.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=PAIRS.get(m);
        if(f!=null&&(m==f.actor.get()&&e.getNewAboutToBeSetTarget()!=f.foe.get()
                ||m==f.foe.get()&&e.getNewAboutToBeSetTarget()!=f.actor.get()))abort(f);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        if(e.getEntity() instanceof Mob m){var f=PAIRS.get(m);if(f!=null)revoke(f,false);return;}
        if(!(e.getEntity() instanceof Body b)||b.aci$sniper()==null)return;
        var f=b.aci$sniper();if(f.closed)return;
        if(f.circle.get()==e.getEntity()){
            var beam=f.beam.get();
            if(!f.fired||w.getGameTime()-f.circleTime<=FIRE+POST||beam==null||beam.isRemoved())revoke(f,false);
        }else if(f.beam.get()==e.getEntity()){
            var c=f.circle.get();if(c==null||c.isRemoved())revoke(f,false);
        }
    }
}
