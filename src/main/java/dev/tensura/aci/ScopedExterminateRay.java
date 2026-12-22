package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.fire.NapalmBurstMagic;
import com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire;
import com.github.hvnbael.trnightmare.ability.magic.merlin.MerlinMagicHelper;
import com.github.hvnbael.trnightmare.ability.skill.ultimate.MerlinSkill;
import com.github.hvnbael.trnightmare.config.ability.magic.MerlinMagicConfig;
import com.github.hvnbael.trnightmare.entity.merlin.MerlinProjectionEntity;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.OrcDisasterEntity;
import io.github.manasmods.tensura.registry.entity.MonsterEntityTypes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.Tag;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Exact native direct Merlin hand channel. No projected caster, echo, shortened cast or synthetic body. */
public enum ScopedExterminateRay implements AciApi.Adapter {
    INPUT;
    public static final String PREFIX="com.github.hvnbael.trnightmare.ability.magic.merlin.";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:exterminate_ray");
    private static final int MAX=200, STEP=4, DRAIN_STEP=20, CD=12;
    private static final double START=15_000D,DRAIN=6_000D,RANGE=96D,RADIUS=.6D;
    private static final String RAY_ACTIVE="RayActive", RAY_START="RayStart";
    public interface Woven {}
    private static final class Pin {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private enum Phase { PRESS, HOLD, RELEASE }
    private static final class Declined extends RuntimeException {
        Declined(){super(null,null,false,false);}
    }
    private record Line(Vec3 from,Vec3 direction,Vec3 end) {}
    private static final class Ray {
        final Mob a,t; final ServerLevel w; final ManasSkillInstance i,parent; final int key,preset; final long born;
        final SkillStorage storage; final NativeSlot lease; final CompoundTag tag; final Tag priorActive,priorStart;
        TickingSkill h; Phase phase; Line line; DamageSource source;
        int elapsed=-1, age=-1, drainCount, lastDrain=-1, priorIframe;
        boolean input,enter,paid,beam,list,nativeHit,iframe,finished,changed;
        Ray(Mob a,Mob t,ManasSkillInstance i,ManasSkillInstance parent,SkillStorage storage,NativeSlot lease){
            this.a=a;this.t=t;this.i=i;this.parent=parent;this.storage=storage;this.lease=lease;w=(ServerLevel)a.level();born=w.getGameTime();
            key=lease.index();preset=lease.preset();tag=i.getOrCreateTag();
            priorActive=tag.get(RAY_ACTIVE)==null?null:tag.get(RAY_ACTIVE).copy();
            priorStart=tag.get(RAY_START)==null?null:tag.get(RAY_START).copy();
        }
    }
    private static final ThreadLocal<Ray> CONTEXT=new ThreadLocal<>();
    private static final Map<Mob,Ray> HOLDS=new IdentityHashMap<>();
    private static final Map<ManasSkillInstance,Ray> SER=new ConcurrentHashMap<>();
    private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
    static ScopedExterminateRay adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedExterminateRay
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())
            &&i.getModes()==1&&i.getSkill() instanceof Woven&&i.getSkill() instanceof Magic
            &&i.getSkill().getClass().getName().equals(PREFIX+"ExterminateRayMagic")?INPUT:null;
    }
    private static boolean learned(ManasSkillInstance i){return i!=null&&!i.shouldRemove()&&!i.isTemporarySkill()
        &&!i.isSubInstance()&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D;}
    private static ManasSkillInstance parent(Mob a){
        var i=MerlinSkill.getAldanInstance(a);
        return learned(i)&&i.getSkill() instanceof MerlinSkill&&MerlinMagicHelper.holdsMerlin(a)?i:null;
    }
    private static boolean profile(Mob a,ManasSkillInstance i){
        var cfg=MerlinMagicConfig.get();var g=(Magic)i.getSkill();
        return cfg.rayMagiculeCost==START&&cfg.rayDrainPerSecond==DRAIN&&cfg.rayRange==RANGE
            &&cfg.rayRadius==RADIUS&&cfg.rayDamage==30F&&cfg.rayHitIntervalTicks==STEP&&cfg.rayGrowthPerSecond==.6D
            &&cfg.rayMaxGrowth==4D&&cfg.rayMaxHoldTicks==MAX&&cfg.rayCooldown==CD
            &&g.getCastingTime(i,a)==1&&g.getMagiculeCost(a,i,0)==START&&g.getAuraCost(a,i,0)==0D;
    }
    private static boolean resident(Mob a,ServerLevel w){
        return a.level()==w&&a.isAlive()&&!a.isRemoved()&&!a.isBaby()&&!a.isNoAi()&&!a.isInvulnerable()&&a.isPickable()
            &&w.getEntity(a.getId())==a&&w.getEntity(a.getUUID())==a&&w.hasChunkAt(a.blockPosition())
            &&!a.isInLiquid()&&!a.isPassenger()&&!a.isVehicle()&&!NativeOrigins.changing(a)
            &&NativeOwnership.confirmedUnowned(a)&&!SerpentLance.summoned(a)&&!Grimoire.isThrall(a)&&w.getNearestPlayer(a,64D)==null;
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i,ManasSkillInstance m){
        if(a.getClass()!=GoblinEntity.class||a.getType()!=MonsterEntityTypes.GOBLIN.get()
            ||t==null||t.getClass()!=OrcDisasterEntity.class||t.getType()!=MonsterEntityTypes.ORC_DISASTER.get()
            ||t.getMaxHealth()!=700F||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!resident(a,w)||!resident(t,w)||!NativeOwnership.singleOwnerLane(a,t,null)||StockCastOwnership.blocksAci(a)
            ||Combat.operatorDisabled(a)||!Combat.eligibleBaseDelayedAttack(a,t)||!a.canAttack(t)||!t.canAttack(a)
            ||a.getTarget()!=t||t.getTarget()!=a||a.distanceToSqr(t)<2.25D||a.distanceToSqr(t)>576D
            ||a.hasInfiniteMaterials()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||t.getAbsorptionAmount()!=0F||!ScopedNuclearProtection.clear(t)||!MerlinMagicHelper.enemy(a,t)
            ||adapter(i)==null||!learned(i)||i.isToggled()||!i.canInteractSkill(a)||!i.canActivateSkill(a,0)||i.onCoolDown(0)
            ||m==null||parent(a)!=m||!profile(a,i)||MerlinProjectionEntity.of(a)!=null
            ||MerlinSkill.isSpellbookCostReductionContext(a,i))return false;
        var s=SkillAPI.getSkillsFrom(a);
        return s!=null&&s.getSkill(ID).orElse(null)==i;
    }
    private static boolean funds(Mob a,double amount){
        var e=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return e!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=amount+Math.max(1D,max*.1D);
    }
    private static boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean loaded(ServerLevel w,AABB q){
        return q.minY>=w.getMinBuildHeight()&&q.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(q)
            &&w.hasChunksAt(BlockPos.containing(q.minX,q.minY,q.minZ),BlockPos.containing(q.maxX,q.maxY,q.maxZ));
    }
    private static Line line(Mob a,Mob t){
        var w=(ServerLevel)a.level();var from=NapalmBurstMagic.hand(a,1F);var dir=a.getLookAngle();var eye=a.getEyePosition();
        if(!finite(from)||!finite(dir)||!finite(eye)||Math.abs(dir.lengthSqr()-1D)>1e-5
            ||!loaded(w,new AABB(from,from.add(dir.scale(RANGE))).inflate(2D))
            ||!loaded(w,new AABB(eye,eye.add(a.getViewVector(1F).scale(RANGE))).inflate(2D)))return null;
        var end=MerlinMagicHelper.beamEnd(w,a,from,dir,RANGE);
        if(!finite(end)||!loaded(w,new AABB(from,end).inflate(RADIUS+1)))return null;
        var nativeTargets=MerlinMagicHelper.lineTargets(w,a,from,end,RADIUS);
        return nativeTargets.size()==1&&nativeTargets.getFirst()==t?new Line(from,dir,end):null;
    }
    private static void face(Mob a,Mob t){
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||HOLDS.containsKey(a)||!pair(a,t,i,parent(a))
            ||!funds(a,START+DRAIN*(MAX/DRAIN_STEP))||i.getOrCreateTag().getBoolean(RAY_ACTIVE)
            ||a.level().getGameTime()<RETRY.getOrDefault(a,Long.MIN_VALUE)||t.getHealth()<=90F)return false;
        var s=SkillAPI.getSkillsFrom(a);
        return s!=null&&s.getHeldSkills().isEmpty()&&loaded((ServerLevel)a.level(),new AABB(a.getEyePosition(),t.getEyePosition()).inflate(2D));
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!(t instanceof Mob foe)||!candidate(a,i))return false;
        face(a,foe);return line(a,foe)!=null;
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return MAX;}
    public double range(Mob a,ManasSkillInstance i){return 24D;}
    public double priority(){return 79D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slot(Ray f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        return s!=null&&s.getActivePreset()==f.preset&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean nativeActive(Ray f){return f.i.getOrCreateTag()==f.tag&&f.tag.getBoolean(RAY_ACTIVE)
        &&f.tag.getLong(RAY_START)==f.born;}
    private static boolean nativeHolder(Ray f){return f.a.level()==f.w&&f.w.getServer().isSameThread()
        &&SkillAPI.getSkillsFrom(f.a)==f.storage&&f.storage.getSkill(ID).orElse(null)==f.i&&parent(f.a)==f.parent;}
    private static boolean held(Ray f){var h=f.storage.getHeldSkills();return f.h!=null&&h.size()==1&&h.getFirst()==f.h
        &&f.h.matches(f.i.getSkill(),0,f.key);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,NativeSlot lease,BooleanSupplier standard){
        if(CONTEXT.get()!=null||HOLDS.size()>=8||!lease.temporary()||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var f=new Ray(a,foe,i,parent(a),SkillAPI.getSkillsFrom(a),lease);
        if(!slot(f)||!f.storage.getHeldSkills().isEmpty())return false;
        f.phase=Phase.PRESS;CONTEXT.set(f);
        try{
            if(!standard.getAsBoolean()||!f.input||!f.enter||!f.paid||!nativeActive(f)||!slot(f)||!nativeHolder(f)
                ||f.storage.getHeldSkills().size()!=1)return false;
            if(!held(f)||f.h.getDuration()!=0)return false;
            HOLDS.put(a,f);return true;
        }catch(Declined invalid){return false;}
        finally{CONTEXT.remove();if(HOLDS.get(a)!=f)clear(f);}
    }
    public static boolean starting(LivingEntity a){var f=CONTEXT.get();return f!=null&&f.phase==Phase.PRESS&&f.a==a;}
    public static boolean storage(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier stock){
        var f=CONTEXT.get();if(f==null||f.a!=a||f.phase!=Phase.PRESS)return stock.getAsBoolean();
        if(f.input||f.i!=i||key!=f.key||mode!=0||!slot(f)||!nativeHolder(f))return false;
        f.input=true;return stock.getAsBoolean();
    }
    public static void enroll(LivingEntity a,ManasSkill spell,int key,int mode,Runnable stock){
        var f=CONTEXT.get();if(f==null||f.a!=a||f.phase!=Phase.PRESS){stock.run();return;}
        if(!f.enter||!f.paid||!nativeActive(f)||!nativeHolder(f)||!slot(f)||f.h!=null||spell!=f.i.getSkill()
            ||key!=f.key||mode!=0||!f.storage.getHeldSkills().isEmpty())throw new Declined();
        stock.run();
        if(f.storage.getHeldSkills().size()!=1)throw new Declined();
        var h=f.storage.getHeldSkills().getFirst();
        if(!h.matches(spell,mode,key)||h.getDuration()!=0)throw new Declined();
        f.h=h;
    }
    public static void exactInput(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=CONTEXT.get();
        if(f!=null&&f.a==a&&(f.i!=i||key!=f.key||mode!=0))throw new Declined();
    }
    public static void nativePress(ManasSkillInstance i,LivingEntity a,int key,int mode,Runnable stock){
        var f=CONTEXT.get();
        if(f==null||f.a!=a){if(!(a instanceof Mob m)||HOLDS.get(m)==null||HOLDS.get(m).i!=i)stock.run();return;}
        if(f.i!=i||f.phase!=Phase.PRESS||!f.input||f.enter||key!=f.key||mode!=0||!slot(f)
            ||!pair(f.a,f.t,i,f.parent)||line(f.a,f.t)==null)throw new Declined();
        f.enter=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,double amount,boolean initial,BooleanSupplier stock){
        var f=CONTEXT.get();
        if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.i!=i||!f.enter||!slot(f)||!nativeHolder(f)||!pair(f.a,f.t,i,f.parent)||line(f.a,f.t)==null
            ||(initial?f.phase!=Phase.PRESS||f.paid||amount!=START||!funds(f.a,START+DRAIN*(MAX/DRAIN_STEP))
              :f.phase!=Phase.HOLD||!f.paid||!held(f)||!nativeActive(f)||f.elapsed<=0||f.elapsed>MAX
                  ||f.elapsed%DRAIN_STEP!=0||f.lastDrain>=f.elapsed||amount!=DRAIN||!funds(f.a,DRAIN)))return false;
        var x=TensuraStorages.getExistenceFrom(a);if(x==null)return false;
        double old=x.getMagicule(), aura=x.getAura();
        boolean charged=stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==x
            &&Math.abs(old-x.getMagicule()-amount)<1e-6D&&x.getAura()==aura;
        if(charged){if(initial){f.paid=true;SER.put(f.i,f);}else{f.lastDrain=f.elapsed;f.drainCount++;}}
        return charged;
    }
    static boolean drive(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill h,BooleanSupplier call){
        var f=HOLDS.get(a);
        if(f==null||f.i!=i||f.t!=t||f.h!=h||CONTEXT.get()!=null||f.finished||!slot(f)||!nativeHolder(f)||!held(f)
            ||!nativeActive(f)||h.getDuration()!=f.age+1||!pair(a,f.t,i,f.parent))return false;
        long age=f.w.getGameTime()-f.born;
        if(age<0||age>MAX+1||age<=f.elapsed)return false;
        if(age<=MAX){
            face(a,f.t);f.line=line(a,f.t);
            if(f.line==null)return false;
        }
        f.phase=Phase.HOLD;f.age=h.getDuration();f.elapsed=(int)age;f.enter=false;f.beam=false;f.list=false;f.nativeHit=false;f.iframe=false;f.changed=false;
        CONTEXT.set(f);
        try{
            boolean keep=call.getAsBoolean();
            if(!f.enter||age>MAX||!keep||!f.beam||age%DRAIN_STEP==0&&age>0&&f.lastDrain!=age)return false;
            return nativeActive(f)&&pair(a,f.t,i,f.parent);
        }catch(Declined invalid){return false;}
        finally{CONTEXT.remove();f.line=null;}
    }
    public static boolean nativeHold(ManasSkillInstance i,LivingEntity a,int age,int mode,BooleanSupplier stock){
        var f=CONTEXT.get();
        if(f==null||f.a!=a)return !(a instanceof Mob m&&HOLDS.get(m)!=null&&HOLDS.get(m).i==i)&&stock.getAsBoolean();
        if(f.i!=i||f.phase!=Phase.HOLD||f.enter||age!=f.age||mode!=0||!held(f)||!slot(f)||!nativeHolder(f)||!nativeActive(f))return false;
        f.enter=true;return stock.getAsBoolean();
    }
    private static float damage(Ray f){return 30F*(float)Math.min(4D,1D+.6D*(double)f.elapsed/20D);}
    private static boolean authority(Ray f){return f.phase==Phase.HOLD&&f.enter&&f.elapsed>=0&&f.elapsed<=MAX&&HOLDS.get(f.a)==f
        &&nativeHolder(f)&&nativeActive(f)&&held(f)&&slot(f)&&pair(f.a,f.t,f.i,f.parent);}
    public static Vec3 beamEnd(ServerLevel w,Entity body,Vec3 from,Vec3 dir,double range,Supplier<Vec3> stock){
        var f=CONTEXT.get();if(f==null||body!=f.a)return stock.get();
        if(!authority(f)||f.beam||w!=f.w||body!=f.a||range!=RANGE||f.line==null
            ||!f.line.from().equals(from)||!f.line.direction().equals(dir))throw new Declined();
        var v=stock.get();if(!f.line.end().equals(v))throw new Declined();
        f.beam=true;return v;
    }
    public static List<LivingEntity> recipients(ServerLevel w,LivingEntity a,Vec3 from,Vec3 end,double radius,Supplier<List<LivingEntity>> stock){
        var f=CONTEXT.get();if(f==null||a!=f.a)return stock.get();
        if(!authority(f)||!f.beam||f.list||f.elapsed%STEP!=0||w!=f.w||a!=f.a||radius!=RADIUS
            ||!f.line.from().equals(from)||!f.line.end().equals(end))throw new Declined();
        var actual=stock.get();
        if(actual.size()!=1||actual.getFirst()!=f.t)throw new Declined();
        f.list=true;return actual;
    }
    public static <T> T projection(LivingEntity a,Supplier<T> stock){
        var t=stock.get();var f=CONTEXT.get();
        if(f!=null&&f.a==a&&t!=null)throw new Declined();
        return t;
    }
    public static boolean pulse(Magic magic,ManasSkillInstance i,LivingEntity a,LivingEntity t,float n,BooleanSupplier stock){
        var f=CONTEXT.get();if(f==null||a!=f.a)return stock.getAsBoolean();
        if(!authority(f)||!f.list||f.nativeHit||magic!=f.i.getSkill()||i!=f.i||a!=f.a||t!=f.t||n!=damage(f))throw new Declined();
        f.nativeHit=true;f.priorIframe=t.invulnerableTime;
        try{return stock.getAsBoolean();}
        finally{if(f.iframe&&!f.changed&&t.isAlive()&&t.invulnerableTime==0)t.invulnerableTime=f.priorIframe;}
    }
    public static void iframe(LivingEntity causing,LivingEntity t,int tick,Runnable stock){
        var f=CONTEXT.get();
        if(f==null||causing!=f.a||!f.nativeHit){stock.run();return;}
        if(f.iframe||!authority(f)||t!=f.t||tick!=0||t.invulnerableTime!=f.priorIframe)throw new Declined();
        f.iframe=true;stock.run();
    }
    public static boolean hurt(LivingEntity causing,LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var f=CONTEXT.get();if(f==null||causing!=f.a||!f.nativeHit)return stock.getAsBoolean();
        if(!f.iframe||f.source!=null||!authority(f)||t!=f.t||t.invulnerableTime!=0||amount!=damage(f)
            ||!(d instanceof TensuraDamageSource nativeSource)||!d.is(TensuraDamageTypes.MAGIC_GENERIC)
            ||d.getEntity()!=f.a||d.getDirectEntity()!=f.a||nativeSource.tensura$getAbilityInstance()!=f.i
            ||nativeSource.tensura$getAbilityMode()!=0)return false;
        f.source=d;float before=t.getHealth();
        try{
            boolean landed=ScopedNativePegasusContactFrame.external(t,d,f.a,amount,()->authority(f)&&f.source==d
                &&(t.getBoundingBox().inflate(RADIUS).contains(f.line.from())
                    ||t.getBoundingBox().inflate(RADIUS).clip(f.line.from(),f.line.end()).isPresent()),stock);
            if(landed&&t.getHealth()<before){f.changed=true;Combat.directOutcome(f.a,t,ID,true);}
            return landed;
        }finally{f.source=null;}
    }
    public static boolean blocked(LivingEntity t,DamageSource d){
        var f=CONTEXT.get();return f!=null&&f.source==d&&d!=null&&(t!=f.t||!authority(f));
    }
    public static CompoundTag serialize(ManasSkillInstance i,CompoundTag live,Supplier<CompoundTag> original){
        var copy=original.get();var f=SER.get(i);
        if(f!=null&&f.i==i&&f.tag==live&&nativeActive(f)){
            restore(copy,RAY_ACTIVE,f.priorActive);restore(copy,RAY_START,f.priorStart);
        }
        return copy;
    }
    private static void restore(CompoundTag target,String k,Tag prior){if(prior==null)target.remove(k);else target.put(k,prior.copy());}
    public static void stop(ManasSkillInstance i,LivingEntity a,int mode,Runnable stock){
        var f=CONTEXT.get();
        if(f==null||f.a!=a){if(!(a instanceof Mob m)||HOLDS.get(m)==null||HOLDS.get(m).i!=i)stock.run();return;}
        if(f.i!=i||mode!=0||f.finished||!f.enter||f.phase==Phase.PRESS||!nativeHolder(f)||!nativeActive(f)||!slot(f))throw new Declined();
        stock.run();f.finished=!f.tag.getBoolean(RAY_ACTIVE)&&i.onCoolDown(0);
    }
    public static void nativeRelease(ManasSkillInstance i,LivingEntity a,int age,int key,int mode,Runnable stock){
        var f=CONTEXT.get();
        if(f==null||f.a!=a){if(!(a instanceof Mob m)||HOLDS.get(m)==null||HOLDS.get(m).i!=i)stock.run();return;}
        if(f.i!=i||f.phase!=Phase.RELEASE||f.enter||age!=f.h.getDuration()||key!=f.key||mode!=0
            ||!slot(f)||!held(f)||!nativeHolder(f)||!nativeActive(f))throw new Declined();
        f.enter=true;stock.run();
    }
    public static boolean releasing(LivingEntity a){var f=CONTEXT.get();return f!=null&&f.a==a&&f.phase==Phase.RELEASE;}
    public static boolean normalRelease(LivingEntity a,ManasSkillInstance i,int key,int mode,boolean forced,Runnable stock){
        var f=CONTEXT.get();
        if(f==null||f.a!=a||f.phase!=Phase.RELEASE){stock.run();return true;}
        if(f.input||f.i!=i||key!=f.key||mode!=0||forced||!slot(f)||!held(f)||!nativeHolder(f)||!nativeActive(f))return false;
        f.input=true;stock.run();return true;
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=HOLDS.get(a);if(f==null||i!=null&&i!=f.i)return;
        try{
            if(!f.finished&&CONTEXT.get()==null&&a.isAlive()&&nativeHolder(f)&&held(f)&&nativeActive(f)){
                f.phase=Phase.RELEASE;f.enter=false;f.input=false;
                f.lease.perform(a,f.i,0,()->{
                    CONTEXT.set(f);
                    try{f.storage.handleSkillRelease(f.i,f.key,0,false);return f.finished;}
                    catch(Declined invalid){return false;}
                    finally{CONTEXT.remove();}
                });
            }
        }finally{HOLDS.remove(a,f);clear(f);}
    }
    static void leave(Mob a){var f=HOLDS.remove(a);if(f!=null)clear(f);}
    static void stopped(ServerStoppedEvent e){
        for(var f:List.copyOf(HOLDS.values()))if(f.w.getServer()==e.getServer())leave(f.a);
    }
    private static void clear(Ray f){
        if(f.paid)RETRY.put(f.a,f.w.getGameTime()+20L*CD);
        if(f.h!=null)f.storage.getHeldSkills().removeIf(h->h==f.h);
        // Only when stock teardown never got a release (lost slot, cancelled listener, unload):
        // remove this exact paid transient state, never invoke stop directly to override native refusal.
        if(f.paid&&nativeActive(f)){restore(f.tag,RAY_ACTIVE,f.priorActive);restore(f.tag,RAY_START,f.priorStart);f.i.markDirty();}
        SER.remove(f.i,f);
    }
}
