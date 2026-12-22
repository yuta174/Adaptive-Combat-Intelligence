package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

/** Exact one-shot native Freezing Breath, using true per-carrier core modifier and rotation custody. */
public enum ScopedTrueDragonFreezingBreath implements AciApi.Adapter {
    INPUT;
    public interface Hook {}
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.magic.truedragon.frost.TrueDragonFreezingBreathMagic";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:true_dragon_freezing_breath");
    private static final ResourceKey<MobEffect> CUE=ResourceKey.create(Registries.MOB_EFFECT,ResourceLocation.parse("trnightmare:freezing_breath"));
    private static final double MP=3500D;
    private static final float DAMAGE=350F,RANGE=14F,ANGLE=30F;
    private static final int FROST_TICKS=200, CUE_TICKS=24;
    private static final class Pin {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Cast> ACTIVE=new ThreadLocal<>();
    private static final class Cast {
        final Mob caster;final Warden target;final ManasSkillInstance i;final int key;final ServerLevel w;
        final BooleanSupplier lease=this::still;
        boolean store,entered,attempted,paid,roster,reset,hitAttempt,hit,frost,revoked;
        int beforeFrames;DamageSource damage;
        Cast(Mob a,Warden t,ManasSkillInstance i,int k){caster=a;target=t;this.i=i;key=k;w=(ServerLevel)a.level();}
        boolean still(){return !revoked&&pair(caster,target,i);}
    }
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedTrueDragonFreezingBreath
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Hook&&i.getSkill() instanceof Magic&&i.getSkill().getClass().getName().equals(IMPL);
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        try{
            var m=(Magic)i.getSkill();var method=m.getClass().getDeclaredMethod("cfg");
            if(!method.trySetAccessible())return false;
            var c=method.invoke(null);if(c==null)return false;var k=c.getClass();
            return m.canLearnSkill(i,a)&&!m.isCastingBlocked(i,a)&&m.getMagiculeCost(a,i,0)==MP&&m.getAuraCost(a,i,0)==0D
                &&m.getDefaultCastTime()==0&&k.getField("magiculeCost").getDouble(c)==MP&&k.getField("damage").getFloat(c)==DAMAGE
                &&k.getField("range").getFloat(c)==RANGE&&k.getField("halfAngleDegrees").getFloat(c)==ANGLE
                &&k.getField("frostTicks").getInt(c)==FROST_TICKS;
        }catch(ReflectiveOperationException|RuntimeException e){return false;}
    }
    private static boolean pair(Mob a,Warden t,ManasSkillInstance i){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||t.getClass()!=Warden.class||t.getType()!=EntityType.WARDEN
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)||TensuraGameRules.canSkillGrief(w)
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()
            ||a.getTarget()!=t||t.getTarget()!=a||!a.hasLineOfSight(t)||!t.canTargetEntity(a)||a.isAlliedTo(t)||t.isAlliedTo(a)
            ||a.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.hasInfiniteMaterials()||t.isInvulnerable()||!t.isPickable()
            ||t.getMaxHealth()!=500F||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)
            ||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)||!NativeOwnership.confirmedUnowned(a)
            ||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)||NativeOrigins.changing(a)
            ||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||a.distanceTo(t)>RANGE
            ||i.isSubInstance()||i.shouldRemove()||i.isTemporarySkill()||i.isToggled()||!i.canInteractSkill(a)
            ||!((Magic)i.getSkill()).canLearnSkill(i,a))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),
            BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static AABB search(Mob a){return new AABB(a.getEyePosition(),a.getEyePosition()).inflate(RANGE);}
    private static boolean geometry(Mob a,Warden t,boolean faced){
        var d=t.getBoundingBox().getCenter().subtract(a.getEyePosition());var n=d.length();
        if(!Double.isFinite(n)||n<2D||n>RANGE+t.getBbWidth()*.5D||!loaded((ServerLevel)a.level(),search(a)))return false;
        return !faced||d.scale(1D/n).dot(a.getLookAngle().normalize())>=Math.cos(Math.toRadians(ANGLE));
    }
    private static boolean budget(Mob a){
        var e=TensuraStorages.getExistenceFrom(a);return e!=null&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())&&e.getMagicule()>=MP+1D;
    }
    private static boolean hasCue(Mob a){return a.getActiveEffects().stream().anyMatch(x->x.getEffect().is(CUE));}
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Warden t&&pair(a,t,i)&&geometry(a,t,false)
            &&Float.isFinite(t.getHealth())&&t.getHealth()>DAMAGE+1F
            &&t.getActiveEffects().isEmpty()&&ScopedNativeFrost.vacant(t)&&!hasCue(a)&&config(a,i)&&budget(a)
            &&!i.isMastered(a)&&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L);
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public boolean pressed(){return true;}
    @Override public int mode(){return 0;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public double priority(){return 75;}
    @Override public double range(Mob a,ManasSkillInstance i){return RANGE;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    private static Cast frame(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.caster==a?f:null;}
    private static boolean input(Cast f){
        if(f==null||!f.still()||!Combat.authorizesDirectPress(f.caster,f.target,f.i,0))return false;
        var slots=TensuraStorages.getAbilityFrom(f.caster);
        return slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    public static boolean scoped(LivingEntity a){return frame(a)!=null;}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(ACTIVE.get()!=null||a.getTarget()!=t||!(t instanceof Warden w)||!candidate(a,i))return false;
        var f=new Cast(a,w,i,key);if(!input(f))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        if(!geometry(a,w,true))return false;
        ACTIVE.set(f);
        try{return stock.getAsBoolean()&&f.paid&&f.hit;}
        finally{
            if(f.reset&&!f.hitAttempt&&f.target.invulnerableTime==0)f.target.invulnerableTime=f.beforeFrames;
            ACTIVE.remove();
        }
    }
    public static boolean store(LivingEntity a,ManasSkillInstance i,int k,int m,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!input(f)||f.store||i!=f.i||k!=f.key||m!=0)return false;
        f.store=true;return stock.getAsBoolean();
    }
    public static boolean noHold(LivingEntity a,ManasSkill i,int m){
        var f=frame(a);return f!=null&&f.store&&i==f.i.getSkill()&&m==0;
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int m){
        var f=frame(a);if(f==null)return true;
        if(!input(f)||!f.store||f.entered||key!=f.key||i!=f.i||m!=0||!candidate(f.caster,i)||!geometry(f.caster,f.target,true))return false;
        f.entered=true;return true;
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!input(f)||!f.entered||f.attempted||i!=f.i||m!=0||!budget(f.caster)
            ||!geometry(f.caster,f.target,true)||!ScopedNativeFrost.vacant(f.target))return true;
        f.attempted=true;var d=TensuraStorages.getExistenceFrom(a);double mp=d.getMagicule(),ap=d.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==d&&Math.abs(mp-d.getMagicule()-MP)<1e-5D&&d.getAura()==ap;
        if(f.paid)NEXT.put(f.caster,f.w.getGameTime()+60L); // pacing, not a synthesized skill cooldown
        return !f.paid||!input(f);
    }
    public static boolean removeCue(LivingEntity a,Holder<MobEffect> id,BooleanSupplier stock){
        return frame(a)==null?stock.getAsBoolean():false; // candidate required vacant, never remove any foreign cue
    }
    public static boolean cue(LivingEntity a,MobEffectInstance e,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        return f.paid&&input(f)&&e.getEffect().is(CUE)&&e.isAmbient()&&!e.isVisible()&&!e.showIcon()
            &&!hasCue(f.caster)&&ScopedNativeFrost.install(f,f.caster,f.target,a,e,null,CUE_TICKS,false,f.lease,stock);
    }
    public static <T extends Entity> List<T> roster(LivingEntity a,Level l,Class<T> type,AABB b,Predicate<? super T> p,
                                                       Function<Predicate<? super T>,List<T>> stock){
        var f=frame(a);if(f==null)return stock.apply(p);
        if(!f.paid||f.roster||!input(f)||l!=f.w||!LivingEntity.class.equals(type)||!search(f.caster).equals(b)
            ||!geometry(f.caster,f.target,true)||!ScopedNativeFrost.vacant(f.target))return List.of();
        var out=stock.apply(e->e==f.target&&p.test(e));
        if(out.size()!=1||out.getFirst()!=f.target)return List.of();
        f.roster=true;return out;
    }
    public static boolean reset(LivingEntity a,LivingEntity t,int value){
        var f=frame(a);if(f==null)return true;
        if(!f.paid||!f.roster||f.reset||f.hitAttempt||t!=f.target||value!=0||!input(f)
            ||t.getHealth()<=DAMAGE+1F||!ScopedNativeFrost.vacant(t))return false;
        f.beforeFrames=t.invulnerableTime;f.reset=true;return true;
    }
    public static boolean hit(LivingEntity a,LivingEntity t,DamageSource source,float raw,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.paid||!f.roster||!f.reset||f.hitAttempt||t!=f.target||!input(f)||t.getHealth()<=DAMAGE+1F||raw!=DAMAGE
            ||!source.is(TensuraDamageTypes.ICE_BREATH)||source.getEntity()!=a||source.getDirectEntity()!=a
            ||!(source instanceof TensuraDamageSource ts)||ts.tensura$getAbilityInstance()!=f.i||ts.tensura$getAbilityMode()!=0)return false;
        f.hitAttempt=true;f.damage=source;try{return f.hit=stock.getAsBoolean();}finally{f.damage=null;}
    }
    public static void damage(LivingDamageEvent.Pre e){
        var f=ACTIVE.get();
        if(f==null||e.getEntity()!=f.target||e.getSource()!=f.damage)return;
        float damage=e.getNewDamage();
        if(!input(f)||!Float.isFinite(damage)||damage>DAMAGE||damage>=f.target.getHealth()-1F)e.setNewDamage(0F);
    }
    public static boolean frost(LivingEntity a,LivingEntity t,MobEffectInstance e,Entity source,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.paid||!f.hit||f.frost||t!=f.target||source!=a||!input(f)||!geometry(f.caster,f.target,true)
            ||!ScopedNativeFrost.isFrost(e)||e.isAmbient()||!e.isVisible()||!e.showIcon()||!ScopedNativeFrost.vacant(t))return false;
        f.frost=true;return ScopedNativeFrost.install(f,f.caster,f.target,t,e,a,FROST_TICKS,true,f.lease,stock);
    }
    public static void target(LivingChangeTargetEvent e){
        var f=ACTIVE.get();if(f==null||e.isCanceled())return;
        if(e.getEntity()==f.caster&&e.getNewAboutToBeSetTarget()!=f.target
            ||e.getEntity()==f.target&&e.getNewAboutToBeSetTarget()!=f.caster)f.revoked=true;
    }
    public static void leave(EntityLeaveLevelEvent e){
        var f=ACTIVE.get();if(f!=null&&(e.getEntity()==f.caster||e.getEntity()==f.target))f.revoked=true;
    }
    public static boolean grief(LivingEntity caster,BooleanSupplier stock){return frame(caster)==null&&stock.getAsBoolean();}
}
