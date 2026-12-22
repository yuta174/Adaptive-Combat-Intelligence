package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.gravity.GravityMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareTimeMagicConfig;
import dev.tensura.aci.mixin.ScopedTempoFieldAccess;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Native exact Tempo Field on one reciprocal independent pair, not a general AoE whitelist. */
public enum ScopedTempoField implements AciApi.Adapter {
    INPUT;
    public static final String TIME=ScopedTime.TIME, TYPE=ScopedTime.PKG+"TempoFieldMagic", FIELD=TIME+"$Field";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:tempo_field");
    private static final double RANGE=8, AIM=24, RADIUS=10, MP=16000;
    private static final int CHANT=30, CD=30, LIFE=200, EFFECT=30;
    private static final class Pin {
        static final boolean OK=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    public interface NativeField {
        ServerLevel aci$tempoLevel(); LivingEntity aci$tempoCaster(); Vec3 aci$tempoCenter();
        double aci$tempoRadius(); int aci$tempoLeft(); void aci$tempoLeft(int left);
    }
    private static final class Declined extends RuntimeException { Declined(){super(null,null,false,false);} }
    private static final Map<Object,Lease> OWNED=new IdentityHashMap<>();
    private static final ThreadLocal<Start> START=new ThreadLocal<>();
    private static final ThreadLocal<Lease> TICK=new ThreadLocal<>();
    private static final ThreadLocal<EffectCall> EFFECT_CALL=new ThreadLocal<>();
    private record EffectCall(Lease l,LivingEntity actor,Holder<MobEffect> kind,int amp) {}
    private static final class Start {
        final Mob a,t; final ManasSkillInstance i; final ServerLevel w; final int key;
        Vec3 center; Lease lease; boolean tried,paid,entered,usedAim,revoked;
        Start(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;w=(ServerLevel)a.level();this.key=key;}
    }
    private static final class Lease {
        final Mob a,t; final ManasSkillInstance i; final ServerLevel w; final Vec3 center;
        final Object entry; final long until; boolean armed,revoked,ended;
        Lease(Start s,Object e){a=s.a;t=s.t;i=s.i;w=s.w;center=s.center;entry=e;until=w.getGameTime()+LIFE+EFFECT+1;}
    }
    static ScopedTempoField adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedTempoField
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Magic&&TYPE.equals(i.getSkill().getClass().getName())?INPUT:null;
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        var c=NightmareTimeMagicConfig.get().TempoField; var m=(Magic)i.getSkill();
        return c!=null&&c.castTicks==CHANT&&c.magiculeCost==MP&&c.cooldown==CD&&c.aimRange==AIM
            &&c.radius==RADIUS&&c.durationTicks==LIFE&&c.allySpeedAmplifier==1&&c.allyHasteAmplifier==1
            &&c.enemySlownessAmplifier==2&&c.enemyMiningFatigueAmplifier==1&&c.enemyAttackSpeedPenalty==.4D
            &&c.projectileSpeedMultiplier==.3D&&m.getCastingTime(i,a)==CHANT&&m.getMagiculeCost(a,i,0)==MP
            &&m.getAuraCost(a,i,0)==0&&m.canLearnSkill(i,a);
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isInvulnerable()||t.isInvulnerable()||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()
            ||!a.canAttack(t)||!t.canAttack(a)||a.isSleeping()||a.isInLiquid()||t.isInLiquid()
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||DragonForceModes.carrying(a)
            ||t.getAttribute(Attributes.ATTACK_SPEED)!=null||ExplosionAlly.test(a,t)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!i.canInteractSkill(a)||!config(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    // Exact native ally test (including self) via the same provider helper.
    private static final class ExplosionAlly {
        static boolean test(LivingEntity a,LivingEntity t){
            return com.github.hvnbael.trnightmare.ability.magic.fire.explosion.ExplosionBlasts.ally(a,t);
        }
    }
    private static boolean loaded(ServerLevel w,AABB box){
        return w.getWorldBorder().isWithinBounds(box)&&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
            BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static AABB box(Vec3 p,double r){return new AABB(p.x-r-1,p.y-3,p.z-r-1,p.x+r+1,p.y+r,p.z+r+1);}
    private static boolean in(Vec3 p,LivingEntity a){
        double dx=a.getX()-p.x,dz=a.getZ()-p.z,dy=a.getY()-p.y,r=RADIUS+a.getBbWidth()*.5D;
        return dy> -3&&dy<10&&dx*dx+dz*dz<=r*r&&box(p,RADIUS).intersects(a.getBoundingBox());
    }
    private static boolean isolated(ServerLevel w,Vec3 p,Object except){
        for(Object e:ScopedTempoFieldAccess.aci$tempoFields()){
            if(e==except)continue;
            if(!(e instanceof NativeField f))return false;
            if(f.aci$tempoLevel()==w&&f.aci$tempoLeft()>0
                &&box(p,RADIUS).inflate(1).intersects(box(f.aci$tempoCenter(),f.aci$tempoRadius())))return false;
        }
        return true;
    }
    private static boolean candidateBase(Mob a,Mob t,ManasSkillInstance i){
        return pair(a,t,i)&&a.onGround()&&t.onGround()&&!a.isUsingItem()&&!a.isShiftKeyDown()
            &&a.distanceToSqr(t)<=RANGE*RANGE&&a.hasLineOfSight(t)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)
            &&ScopedNightmareHybridStatus.availablePlain(null,a,MobEffects.MOVEMENT_SPEED)
            &&ScopedNightmareHybridStatus.availablePlain(null,a,MobEffects.DIG_SPEED)
            &&ScopedNightmareHybridStatus.availablePlain(null,t,MobEffects.MOVEMENT_SLOWDOWN)
            &&ScopedNightmareHybridStatus.availablePlain(null,t,MobEffects.DIG_SLOWDOWN)
            &&funds(a);
    }
    private static boolean funds(Mob a){
        var e=TensuraStorages.getExistenceFrom(a); double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&a.getAttribute(TensuraAttributes.MAGIC_COST_MULTIPLIER)!=null
            &&a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)==1D&&Double.isFinite(max)&&max>0
            &&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())&&e.getMagicule()>=MP+Math.max(1D,max*.1D);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return a.getTarget() instanceof Mob t&&candidateBase(a,t,i);}
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    public double priority(){return 70;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slot(Start f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&s!=null&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean current(Start f){return slot(f)&&pair(f.a,f.t,f.i);}
    private static boolean aimable(Start f){
        var end=f.a.getEyePosition().add(f.a.getLookAngle().scale(AIM));
        if(!loaded(f.w,new AABB(f.a.getEyePosition(),end).inflate(3))||
            !loaded(f.w,box(f.t.position(),RADIUS).inflate(0,33,0)))return false;
        LivingEntity aimed=ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,f.a,AIM,1.5D,true,true,true);
        return aimed==f.t||aimed==null&&f.a.getTarget()==f.t&&f.a.distanceTo(f.t)<=AIM;
    }
    private static boolean center(Start f,Vec3 p){
        return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z)
            &&p.x==f.t.getX()&&p.z==f.t.getZ()&&Math.abs(p.y-f.t.getY())<=1D
            &&in(p,f.a)&&in(p,f.t)&&loaded(f.w,box(p,RADIUS))&&isolated(f.w,p,null);
    }
    static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,int key,Runnable nativeRelease){
        if(START.get()!=null||!(target instanceof Mob t)||!INPUT.eligible(a,t,i))return false;
        var f=new Start(a,t,i,key);if(!current(f))return false; START.set(f);
        try {
            nativeRelease.run();
            if(f.lease==null||!f.paid||!current(f)||!i.onCoolDown(0)||i.getCoolDown(0)!=CD
                ||!ScopedTempoFieldAccess.aci$tempoFields().contains(f.lease.entry))return false;
            f.lease.armed=true;return true;
        } catch(Declined unused){return false;}
        finally {try{if(f.lease!=null&&!f.lease.armed)revoke(f.lease);}finally{START.remove();}}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=START.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.tried||f.i!=i||mode!=0||!current(f)||!candidateBase(f.a,f.t,f.i)||!aimable(f))return true;
        f.center=GravityMagic.aimPoint(f.w,a,AIM);if(!center(f,f.center))return true;
        var x=TensuraStorages.getExistenceFrom(a); double m=x.getMagicule(),p=x.getAura(); f.tried=true;
        f.paid=!stock.getAsBoolean()&&x==TensuraStorages.getExistenceFrom(a)&&Math.abs(m-x.getMagicule()-MP)<1e-6&&p==x.getAura();
        return !f.paid||!current(f);
    }
    public static void begin(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var f=START.get();if(f==null||f.a!=a){stock.run();return;}
        if(!f.paid||f.entered||f.i!=i||mode!=0||!current(f))throw new Declined();
        f.entered=true;stock.run();
    }
    public static Vec3 aim(ServerLevel w,LivingEntity a,double range,Supplier<Vec3> stock){
        var f=START.get();if(f==null||f.a!=a)return stock.get();
        if(f.usedAim||!f.entered||w!=f.w||range!=AIM||!current(f)||!aimable(f))throw new Declined();
        var p=stock.get();if(!Objects.equals(f.center,p)||!center(f,p))throw new Declined();f.usedAim=true;return p;
    }
    public static boolean admission(List<?> list,Object e,ServerLevel w,LivingEntity a,Vec3 p,BooleanSupplier stock){
        var f=START.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.usedAim||!f.paid||f.lease!=null||w!=f.w||!Objects.equals(p,f.center)||!current(f)
            ||!center(f,p)||list!=ScopedTempoFieldAccess.aci$tempoFields()||!(e instanceof NativeField n)
            ||!FIELD.equals(e.getClass().getName())||n.aci$tempoCaster()!=a||n.aci$tempoLevel()!=w
            ||!Objects.equals(p,n.aci$tempoCenter())||n.aci$tempoRadius()!=RADIUS||n.aci$tempoLeft()!=LIFE)throw new Declined();
        if(!stock.getAsBoolean()||!list.contains(e))throw new Declined();
        f.lease=new Lease(f,e); OWNED.put(e,f.lease);return true;
    }
    private static boolean live(Lease l){
        return l.armed&&!l.revoked&&l.w.getGameTime()<l.until&&l.a.level()==l.w&&pair(l.a,l.t,l.i)
            &&loaded(l.w,box(l.center,RADIUS))&&isolated(l.w,l.center,l.entry);
    }
    private static void revoke(Lease l){
        l.revoked=true;
        if(!l.ended&&l.entry instanceof NativeField n)n.aci$tempoLeft(0);
        ScopedNightmareHybridStatus.revoke(l);
    }
    public static void tick(MinecraftServer s,Runnable stock){
        var prior=TICK.get();TICK.remove();
        try {
            for(var l:List.copyOf(OWNED.values()))if(l.w.getServer()==s){
                if(!live(l))revoke(l);
                if((l.ended||l.revoked)&&!ScopedTempoFieldAccess.aci$tempoFields().contains(l.entry)
                    &&(l.revoked||l.w.getGameTime()>=l.until))OWNED.remove(l.entry);
            }
            stock.run();
        } finally {if(prior==null)TICK.remove();else TICK.set(prior);}
    }
    public static Object field(Object e,MinecraftServer s){
        TICK.remove();var l=OWNED.get(e);
        if(l!=null&&l.w.getServer()==s){
            TICK.set(l);
            if(!live(l))revoke(l);
            else if(e instanceof NativeField n&&n.aci$tempoLeft()==1)l.ended=true; // Stock removes this row before any effect calls.
        }
        return e;
    }
    private static boolean active(Lease l){return !l.ended&&live(l);}
    public static <E extends Entity> List<E> query(ServerLevel w,Class<E> type,AABB footprint,Predicate<? super E> filter,Function<Predicate<? super E>,List<E>> stock){
        var l=TICK.get();if(l==null)return stock.apply(filter);
        if(w!=l.w||!active(l)||!box(l.center,RADIUS).equals(footprint)||type.equals(Projectile.class))return List.of();
        if(!type.equals(LivingEntity.class))return List.of();
        return stock.apply(e->(e==l.a||e==l.t)&&filter.test(e));
    }
    public static boolean pace(BooleanSupplier stock){return TICK.get()==null&&stock.getAsBoolean();}
    private static int expected(Lease l,LivingEntity t,Holder<MobEffect> kind){
        if(t==l.a&&(kind==MobEffects.MOVEMENT_SPEED||kind==MobEffects.DIG_SPEED))return 1;
        if(t==l.t&&kind==MobEffects.MOVEMENT_SLOWDOWN)return 2;
        if(t==l.t&&kind==MobEffects.DIG_SLOWDOWN)return 1;
        return -1;
    }
    public static void nativeEffect(LivingEntity a,Holder<MobEffect> kind,int duration,int amp,Runnable stock){
        var l=TICK.get();if(l==null){stock.run();return;}
        if(EFFECT_CALL.get()!=null||!active(l)||duration!=EFFECT||amp<0||amp!=expected(l,a,kind)||!in(l.center,a))return;
        EFFECT_CALL.set(new EffectCall(l,a,kind,amp));try{stock.run();}finally{EFFECT_CALL.remove();}
    }
    public static boolean install(LivingEntity a,MobEffectInstance e,BooleanSupplier stock){
        var call=EFFECT_CALL.get();if(call==null)return stock.getAsBoolean();
        var l=call.l;
        if(a!=call.actor||!e.is(call.kind)||e.getDuration()!=EFFECT||e.getAmplifier()!=call.amp
            ||e.isAmbient()||!e.isVisible()||!e.showIcon()||!active(l))return false;
        EFFECT_CALL.remove();
        try{return call.amp==2?ScopedNightmareHybridStatus.hazardRefresh(l,a,e,()->live(l),stock)
            :ScopedNightmareHybridStatus.plainRefresh(l,a,e,EFFECT,call.amp,()->live(l),stock);}
        finally{EFFECT_CALL.set(call);}
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var f=START.get();
        if(f!=null&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))f.revoked=true;
        for(var l:List.copyOf(OWNED.values()))if(e.getEntity()==l.a&&e.getNewAboutToBeSetTarget()!=l.t
            ||e.getEntity()==l.t&&e.getNewAboutToBeSetTarget()!=l.a)revoke(l);
    }
    static void leave(EntityLeaveLevelEvent e){
        var f=START.get();if(f!=null&&(e.getEntity()==f.a||e.getEntity()==f.t))f.revoked=true;
        for(var l:List.copyOf(OWNED.values()))if(e.getEntity()==l.a||e.getEntity()==l.t)revoke(l);
    }
    static void stop(ServerStoppedEvent e){
        OWNED.entrySet().removeIf(x->{var l=x.getValue();if(l.w.getServer()!=e.getServer())return false;revoke(l);return true;});
    }
}
