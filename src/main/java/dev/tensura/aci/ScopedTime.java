package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.gravity.GravityMagic;
import com.github.hvnbael.trnightmare.ability.magic.time.JuliusMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareTimeMagicConfig;
import dev.tensura.aci.mixin.ScopedTimeState;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;

/** Two original-foe ChantedTimeMagic branches; no teleport, cooldown acceleration or timestop. */
public enum ScopedTime implements AciApi.Adapter {
    INPUT;
    public static final String PKG="com.github.hvnbael.trnightmare.ability.magic.time.";
    public static final String ENTROPY=PKG+"EntropyMagic", STEAL=PKG+"TimeStealMagic", TIME=PKG+"TimeMagic", AGING=TIME+"$Aging";
    private enum Lane {
        SIPHON("time_steal",STEAL,1,800,16,14), AGE("entropy",ENTROPY,40,42000,24,20);
        final String id,type;final int ticks,mp,ray,reach;
        Lane(String id,String type,int ticks,int mp,int ray,int reach){
            this.id=id;this.type=type;this.ticks=ticks;this.mp=mp;this.ray=ray;this.reach=reach;
        }
    }
    private static final class Pinned {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    public interface AgingCarrier {
        LivingEntity aci$agingTarget();
        Frame aci$timeFrame();
        void aci$timeFrame(Frame f);
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>(), EFFECT=new ThreadLocal<>(), HIT=new ThreadLocal<>();
    private record Pair(Frame f, Entity t, DamageSource one, DamageSource two){}
    private static final ThreadLocal<Pair> SPLIT=new ThreadLocal<>();
    private static final Map<Mob,WeakReference<Frame>> LIVE=new WeakHashMap<>();
    private static final class Rejected extends RuntimeException {Rejected(){super(null,null,false,false);}}
    public static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final Lane f;final ServerLevel w;final long born;final int key;
        boolean paid,paying,entered,committed,revoked,issued,tried,reserved;float scale;
        Frame(Mob a,Mob t,ManasSkillInstance i,Lane f,int key){
            this.a=a;this.t=t;this.i=i;this.f=f;this.key=key;w=(ServerLevel)a.level();born=w.getGameTime();
        }
        boolean live(){long age=w.getGameTime()-born;return !revoked&&age>=0&&age<=163&&valid(a,t,i,f);}
        boolean armed(){var slots=TensuraStorages.getAbilityFrom(a);return live()&&slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),0);}
    }
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedTime
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Pinned.MATCH&&StockCastOwnership.pinnedPair();}
    private static Lane shape(Mob a,ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!enabled()||i.getModes()!=1||!"trnightmare".equals(i.getSkillId().getNamespace())
            ||!(i.getSkill() instanceof Magic m))return null;
        try{
            Lane f=null;for(var l:Lane.values())if(l.id.equals(i.getSkillId().getPath())&&l.type.equals(m.getClass().getName()))f=l;
            if(f==null||a!=null&&(m.getCastingTime(i,a)!=f.ticks||m.getMagiculeCost(a,i,0)!=f.mp||m.getAuraCost(a,i,0)!=0))return null;
            var c=NightmareTimeMagicConfig.get();
            if(f==Lane.SIPHON){var p=c.TimeSteal;return p.castTicks==0&&p.cooldown==3&&p.range==16&&p.damage==25.31f&&p.slownessAmplifier==1
                &&p.slownessTicks==60&&p.reserveSeconds==5&&p.bossMultiplier==2&&c.TimeReserve.maxSecondsUnlearned==20
                &&c.TimeReserve.maxSeconds==60?f:null;}
            var p=c.Entropy;return p.cooldown==50&&p.range==24&&p.durationTicks==160&&p.maxHealthFractionPerSecond==.04f
                &&p.maxDamagePerSecond==80&&p.bossDamagePerSecond==40&&p.armorDurabilityPerSecond==6
                &&p.stripBeneficialEffects&&p.weaknessAmplifier==1?f:null;
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    static ScopedTime adapter(ManasSkillInstance i){return shape(null,i)==null?null:INPUT;}
    private static boolean valid(Mob a,LivingEntity t,ManasSkillInstance i,Lane f){
        if(f==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t==null||t.getClass()!=Zombie.class||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||a.isBaby()||t.isBaby()||a.isSleeping()||a.isUsingItem()||!a.hasLineOfSight(t)||a.distanceToSqr(t)>f.reach*f.reach
            ||w.getNearestPlayer(a,40)!=null||NativeOrigins.changing(a)||DragonForceModes.carrying(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||shape(a,i)!=f)return false;
        var s=SkillAPI.getSkillsFrom(a);var area=new AABB(a.getEyePosition(),t.getEyePosition()).inflate(f.ray+2,4,f.ray+2);
        return s!=null&&s.getSkill(i.getSkillId()).orElse(null)==i&&w.getWorldBorder().isWithinBounds(area)
            &&w.hasChunksAt(BlockPos.containing(area.minX,area.minY,area.minZ),BlockPos.containing(area.maxX,area.maxY,area.maxZ));
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane f){
        var v=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return v!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(v.getMagicule())&&v.getMagicule()>=f.mp+.1*max
            &&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean idle(Mob a,LivingEntity t,Lane f){
        if(f==Lane.SIPHON)return Float.isFinite(JuliusMagic.reserve(a))&&JuliusMagic.reserve(a)<20;
        var existing=LIVE.get(a);if(existing!=null&&existing.get()!=null&&existing.get().live())return false;
        return ScopedTimeState.aci$aging().stream().noneMatch(o->!(o instanceof AgingCarrier c)||c.aci$agingTarget()==t);
    }
    private static boolean ray(Mob a,LivingEntity t,Lane f){
        return ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,f.ray,1,true,true,true)==t
            &&GravityMagic.aimedEnemy(a,f.ray)==t;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){var f=shape(a,i);var t=a.getTarget();
        return valid(a,t,i,f)&&idle(a,t,f)&&budget(a,i,f);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        var f=shape(a,i);return f!=null&&ray(a,t,f);
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public double priority(){return 83;}
    public double range(Mob a,ManasSkillInstance i){var f=shape(a,i);return f==null?0:f.reach;}
    public int castTicks(Mob a,ManasSkillInstance i){var f=shape(a,i);return f==null?-1:f.ticks;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!(t instanceof Mob mob)||!aim(a,t,i))return false;
        var f=shape(a,i);if(f==null)return false;
        var x=new Frame(a,mob,i,f,key);ACTIVE.set(x);
        try{stock.run();x.committed=x.paid&&x.entered&&x.issued&&i.onCoolDown(0);return x.committed;}
        catch(Rejected declined){return false;}finally{if(!x.committed)x.revoked=true;ACTIVE.remove();}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=a)return stock.getAsBoolean();
        if(x.i!=i||mode!=0||x.entered||x.paid||x.paying||!x.armed()||!ray(x.a,x.t,x.f)||!idle(x.a,x.t,x.f)||!budget(x.a,i,x.f))return true;
        x.paying=true;try{boolean refused=stock.getAsBoolean();x.paid=!refused;return refused;}finally{x.paying=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.a!=a){stock.run();return;}
        if(x.i!=i||mode!=0||x.entered||!x.paid||!x.armed()||!idle(x.a,x.t,x.f)||!ray(x.a,x.t,x.f))throw new Rejected();
        x.entered=true;stock.run();if(!x.issued)throw new Rejected();
    }
    private static boolean source(DamageSource d,Frame x){
        return d!=null&&d.getEntity()==x.a&&d instanceof TensuraDamageSource q&&q.tensura$getAbilityInstance()==x.i&&q.tensura$getAbilityMode()==0;
    }
    public static void siphon(ServerLevel w,LivingEntity a,LivingEntity t,DamageSource d,float damage,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.a!=a){stock.run();return;}
        if(x.f!=Lane.SIPHON||x.w!=w||x.t!=t||!x.paid||!x.entered||x.issued||!x.armed()||!source(d,x)
            ||!Float.isFinite(damage)||damage<=0||damage>102||EFFECT.get()!=null)throw new Rejected();
        x.scale=damage;EFFECT.set(x);
        try{stock.run();x.issued=x.tried;}finally{EFFECT.remove();}
    }
    public static boolean admit(ServerLevel w,LivingEntity a,LivingEntity t,DamageSource d,float scale,Object record,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=a)return stock.getAsBoolean();
        if(x.f!=Lane.AGE||x.w!=w||x.t!=t||!x.paid||!x.entered||x.issued||!x.armed()||!source(d,x)
            ||!Float.isFinite(scale)||scale<=0||scale>4||!(record instanceof AgingCarrier c)||c.aci$agingTarget()!=t
            ||c.aci$timeFrame()!=null||!record.getClass().getName().equals(AGING))throw new Rejected();
        c.aci$timeFrame(x);if(!stock.getAsBoolean()){c.aci$timeFrame(null);throw new Rejected();}
        x.scale=scale;x.issued=true;LIVE.put(x.a,new WeakReference<>(x));return true;
    }
    public static boolean beforeAging(LivingEntity a,LivingEntity t){
        var x=ACTIVE.get();return x==null||x.a!=a||x.t==t&&x.f==Lane.AGE&&x.armed()&&idle(x.a,t,x.f);
    }
    public static void actualAge(Object record,Runnable stock){
        if(!(record instanceof AgingCarrier c)||c.aci$timeFrame()==null){stock.run();return;}
        var x=c.aci$timeFrame();if(!x.committed||c.aci$agingTarget()!=x.t||!x.live()||EFFECT.get()!=null)return;
        EFFECT.set(x);try{stock.run();}finally{EFFECT.remove();}
    }
    public static boolean damage(LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var x=EFFECT.get();if(x==null)return stock.getAsBoolean();
        if(x.t!=t||!x.live()||!source(d,x)||!Float.isFinite(amount)||amount<=0)return false;
        if(x.f==Lane.SIPHON){if(x.tried||x.scale!=amount)return false;x.tried=true;}
        else if(amount>80*x.scale)return false;
        var old=HIT.get();HIT.set(x);try{return stock.getAsBoolean();}finally{if(old==null)HIT.remove();else HIT.set(old);}
    }
    public static boolean split(Entity t,DamageSource first,DamageSource second,BooleanSupplier stock){
        var x=HIT.get();if(x==null||x.t!=t||!source(first,x)||!source(second,x))return stock.getAsBoolean();
        if(!x.live())return false;
        var old=SPLIT.get();SPLIT.set(new Pair(x,t,first,second));try{return stock.getAsBoolean();}finally{if(old==null)SPLIT.remove();else SPLIT.set(old);}
    }
    public static boolean splitNext(Entity t,DamageSource first,DamageSource second){
        var s=SPLIT.get();return s==null||s.t!=t||s.one!=first||s.two!=second||s.f.live();
    }
    public static boolean mutable(LivingEntity t){var x=EFFECT.get();return x==null||x.t==t&&x.live();}
    public static boolean slow(LivingEntity t,MobEffectInstance e,Entity a){
        var x=EFFECT.get();return x==null||x.f==Lane.SIPHON&&x.a==a&&x.tried&&mutable(t)
            &&e.is(MobEffects.MOVEMENT_SLOWDOWN)&&e.getDuration()==60&&e.getAmplifier()==1;
    }
    public static float reserve(LivingEntity a,float offered,Supplier<Float> stock){
        var x=EFFECT.get();if(x==null||x.a!=a)return stock.get();
        if(x.f!=Lane.SIPHON||!x.tried||x.reserved||offered!=5||a.level()!=x.w||!a.isAlive()
            ||x.w.getEntity(a.getUUID())!=a||!NativeOwnership.confirmedUnowned(a)
            ||x.t.isAlive()&&!x.live()||!x.t.isAlive()&&x.a.getTarget()!=null&&x.a.getTarget()!=x.t)return JuliusMagic.reserve(a);
        x.reserved=true;return stock.get();
    }
    public static void prune(net.minecraft.server.MinecraftServer server){
        if(!server.isSameThread()||LIVE.isEmpty())return;
        ScopedTimeState.aci$aging().removeIf(record->record instanceof AgingCarrier c&&c.aci$timeFrame()!=null
            &&c.aci$timeFrame().w.getServer()==server&&!c.aci$timeFrame().live());
        LIVE.entrySet().removeIf(e->{var x=e.getValue().get();return x==null||x.w.getServer()==server&&!x.live();});
    }
    private static void invalidate(Entity who,java.util.function.Predicate<Frame> test){
        var a=ACTIVE.get();if(a!=null&&test.test(a))a.revoked=true;
        for(var ref:LIVE.values()){var x=ref.get();if(x!=null&&x.w==who.level()&&test.test(x))x.revoked=true;}
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel w&&w.getServer().isSameThread()){
            var who=e.getEntity();var next=e.getNewAboutToBeSetTarget();
            invalidate(who,x->x.a==who&&x.t!=next||x.t==who&&x.a!=next);
        }
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread()){
            var who=e.getEntity();invalidate(who,x->x.a==who||x.t==who);
        }
    }
}
