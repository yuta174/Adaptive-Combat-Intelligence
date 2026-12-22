package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareTimeMagicConfig;
import dev.tensura.aci.mixin.ScopedTimeReactionState;
import dev.tensura.aci.mixin.ScopedJuliusReactionState;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Prepared native reactive self-spells, original actor pair boundaries for future defensive and echo writes. */
public enum ScopedTimeReactions implements AciApi.Adapter {
    GLIMPSE("future_glimpse","FutureGlimpseMagic",40),
    ECHO("temporal_echo","TemporalEchoMagic",25);
    public static final String P="com.github.hvnbael.trnightmare.ability.magic.time.";
    public static final String TIME=P+"TimeMagic", JULIUS=P+"JuliusMagic";
    private final ResourceLocation id;
    private final String impl;
    private final int cooldown;
    ScopedTimeReactions(String path,String type,int cooldown){
        id=ResourceLocation.fromNamespaceAndPath("trnightmare",path);impl="com.github.hvnbael.trnightmare.ability.magic.time."+type;this.cooldown=cooldown;
    }
    private static final class Install {static final boolean PIN=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    public interface ReactionState {LivingEntity aci$reactionActor(); int aci$reactionLeft();}
    public interface EchoState {
        LivingEntity aci$echoAttacker();
        LivingEntity aci$echoTarget();
        DamageSource aci$echoSource();
        float aci$echoAmount();
        int aci$echoLeft();
    }
    private static final class F {
        final ScopedTimeReactions r;final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;final long born;
        WeakReference<Object> state;
        boolean tried,paid,arm,revoked,used;int echoes;
        F(ScopedTimeReactions r,Mob a,Mob t,ManasSkillInstance i,int key){
            this.r=r;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();born=w.getGameTime();
        }
    }
    private static final Map<Object,F> CONTROLS=new WeakHashMap<>(), ECHOES=new WeakHashMap<>();
    private static final ThreadLocal<F> ACTIVE=new ThreadLocal<>(), DODGING=new ThreadLocal<>();
    static ScopedTimeReactions adapter(ManasSkillInstance i){
        if(!Settings.scopedTimeReactions||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic
            ||Settings.legacyNativeAdapters||!Install.PIN||!StockCastOwnership.pinnedPair()||!VerifiedLanes.pinnedCore()
            ||i==null||i.getModes()!=1||!(i.getSkill() instanceof Magic))return null;
        for(var n:values())if(n.id.equals(i.getSkillId())&&n.impl.equals(i.getSkill().getClass().getName()))return n;
        return null;
    }
    private Map<?,?> controls(){return this==GLIMPSE?ScopedJuliusReactionState.aci$glimpses():ScopedTimeReactionState.aci$echoers();}
    private boolean config(Mob a,ManasSkillInstance i){
        var m=(Magic)i.getSkill();
        if(m.getCastingTime(i,a)!=1||m.getMagiculeCost(a,i,0)!=12000D||m.getAuraCost(a,i,0)!=0||!m.canLearnSkill(i,a))return false;
        var n=NightmareTimeMagicConfig.get();
        if(this==GLIMPSE){
            var p=n.FutureGlimpse;return p.castTicks==0&&p.magiculeCost==12000D&&p.durationTicks==200&&p.cooldown==cooldown
                &&p.radius==20D&&p.windupRange==4D&&p.negateHealthFraction==.25F&&p.blinkDistance==3D;
        }
        var p=n.TemporalEcho;return p.castTicks==0&&p.magiculeCost==12000D&&p.durationTicks==200&&p.cooldown==cooldown
            &&p.echoDelayTicks==20&&p.echoDamageFraction==.5F&&p.echoRange==32D;
    }
    private static boolean loaded(ServerLevel w,AABB box){return w.getWorldBorder().isWithinBounds(box)
        &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));}
    private static boolean live(ScopedTimeReactions r,Mob a,Mob t,ManasSkillInstance i){
        if(r==null||a==null||t==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a||!a.isAlive()||!t.isAlive()
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isSpectator()||t.isInvulnerable()||a.isInvulnerable()
            ||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.isInLiquid()||t.isInLiquid()
            ||!a.canAttack(t)||!t.canAttack(a)||!a.hasLineOfSight(t)||a.distanceToSqr(t)>100
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.shouldRemove()||!i.canInteractSkill(a)||!r.config(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(r.id).orElse(null)==i&&loaded(w,a.getBoundingBox().inflate(8,7,8));
    }
    private static boolean ready(Mob a,Mob t,ManasSkillInstance i,ScopedTimeReactions r){
        if(!live(r,a,t,i)||r.controls().containsKey(a.getUUID())||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!a.onGround()||!t.onGround()
            ||r==GLIMPSE&&a.getHealth()>a.getMaxHealth()*.8F||r==ECHO&&a.distanceToSqr(t)>25D||i.isMastered(a)
            ||i.getMastery()<0||!Double.isFinite(i.getMastery()))return false;
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getAura())&&Double.isFinite(ep.getMagicule())
            &&ep.getMagicule()>=12000D+Math.max(1D,max*.1D);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return a.getTarget() instanceof Mob t&&ready(a,t,i,adapter(i));}
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return 0;}
    public double priority(){return this==GLIMPSE?79:65;}
    public double range(Mob a,ManasSkillInstance i){return 10;}
    public int castTicks(Mob a,ManasSkillInstance i){return 1;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a==t&&candidate(a,i);}
    private static boolean slot(F f){var s=TensuraStorages.getAbilityFrom(f.a);return s!=null&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);}
    static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,int key,Runnable original){
        if(ACTIVE.get()!=null||a!=target||!(a.getTarget() instanceof Mob foe)||!candidate(a,i))return false;
        var f=new F(adapter(i),a,foe,i,key);if(!slot(f))return false;ACTIVE.set(f);
        try{
            original.run();var state=f.state==null?null:f.state.get();
            f.arm=f.paid&&!f.revoked&&state!=null&&f.r.controls().get(a.getUUID())==state&&i.onCoolDown(0)
                &&live(f.r,a,foe,i);
            return f.arm;
        }finally{if(!f.arm)f.revoked=true;ACTIVE.remove();}
    }
    public static boolean debit(LivingEntity actor,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null||f.a!=actor)return original.getAsBoolean();
        if(f.i!=i||mode!=0||f.tried||f.revoked||!slot(f)||!ready(f.a,f.t,i,f.r))return true;
        var ep=TensuraStorages.getExistenceFrom(actor);double mp=ep.getMagicule(),ap=ep.getAura();f.tried=true;
        if(original.getAsBoolean())return true;
        f.paid=ep==TensuraStorages.getExistenceFrom(actor)&&Math.abs(mp-ep.getMagicule()-12000D)<=1e-5&&ap==ep.getAura();
        return !f.paid||f.revoked||!live(f.r,f.a,f.t,i)||!slot(f);
    }
    public static Object arm(Map<Object,Object> map,Object key,Object state,ServerLevel w,LivingEntity a,boolean glimpse,Supplier<Object> original){
        var f=ACTIVE.get();if(f==null||f.a!=a)return original.get();
        if(!f.paid||f.revoked||f.state!=null||w!=f.w||glimpse!=(f.r==GLIMPSE)||map!=f.r.controls()
            ||!a.getUUID().equals(key)||map.containsKey(key)||!slot(f)||!live(f.r,f.a,f.t,f.i)
            ||!(state instanceof ReactionState x)||x.aci$reactionActor()!=a||x.aci$reactionLeft()!=200)return null;
        var previous=original.get();if(previous!=null||map.get(key)!=state){f.revoked=true;return previous;}
        f.state=new WeakReference<>(state);CONTROLS.put(state,f);return previous;
    }
    private static F get(ScopedTimeReactions r,Entity a){
        return a==null?null:CONTROLS.get(r.controls().get(a.getUUID()));
    }
    private static boolean active(F f,boolean identity){
        return f.arm&&!f.revoked&&!f.used&&f.w.getGameTime()-f.born<200&&live(f.r,f.a,f.t,f.i)
            &&(!identity||f.state!=null&&f.state.get()!=null&&f.r.controls().get(f.a.getUUID())==f.state.get());
    }
    private static boolean plain(DamageSource d,LivingEntity from){
        return d!=null&&d.getEntity()==from&&d.getDirectEntity()==from&&d.is(DamageTypes.MOB_ATTACK)
            &&(!(d instanceof TensuraDamageSource s)||s.tensura$getAbilityInstance()==null);
    }
    public static boolean dodge(LivingEntity a,DamageSource from,float amount,BooleanSupplier original){
        var f=get(GLIMPSE,a);if(f==null)return original.getAsBoolean();
        if(DODGING.get()!=null||!active(f,true)||!plain(from,f.t)||!Float.isFinite(amount)||amount<=0)return false;
        DODGING.set(f);
        try{boolean v=original.getAsBoolean();if(v)f.used=true;return v;}
        finally{DODGING.remove();}
    }
    public static boolean landing(ServerLevel w,Entity e,AABB shape,BooleanSupplier original){
        var f=DODGING.get();if(f==null||f.a!=e)return original.getAsBoolean();
        if(w!=f.w||!active(f,false)||!loaded(w,shape.inflate(.2))||e.position().distanceToSqr(shape.getCenter())>35D)return false;
        var floor=BlockPos.containing(shape.getCenter().x,shape.minY-.05,shape.getCenter().z);
        return w.getFluidState(floor).isEmpty()&&w.getFluidState(floor.above()).isEmpty()
            &&w.getBlockState(floor).isFaceSturdy(w,floor,net.minecraft.core.Direction.UP)
            &&!w.getBlockState(floor).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
            &&!w.getBlockState(floor).is(net.minecraft.world.level.block.Blocks.CAMPFIRE)&&original.getAsBoolean();
    }
    public static boolean echoQueue(Object record,LivingEntity t,DamageSource d,float base,BooleanSupplier original){
        var f=get(ECHO,d==null?null:d.getEntity());if(f==null)return original.getAsBoolean();
        if(!active(f,true)||f.t!=t||f.echoes>=8||!plain(d,f.a)||!Float.isFinite(base)||base<=0F||base>128F
            ||!(record instanceof EchoState e)||e.aci$echoAttacker()!=f.a||e.aci$echoTarget()!=t||e.aci$echoSource()!=d
            ||e.aci$echoLeft()!=20||e.aci$echoAmount()!=base*.5F)return false;
        if(!original.getAsBoolean())return false;
        f.echoes++;ECHOES.put(record,f);return true;
    }
    public static boolean echoHit(Object record,LivingEntity t,DamageSource d,float n,BooleanSupplier original){
        var f=ECHOES.get(record);if(f==null)return original.getAsBoolean();
        if(t!=f.t||!plain(d,f.a)||!active(f,true)||!(record instanceof EchoState e)||e.aci$echoAmount()!=n||e.aci$echoSource()!=d)return false;
        ECHOES.remove(record);return original.getAsBoolean();
    }
    private static void revoke(java.util.function.Predicate<F> rule){
        var v=ACTIVE.get();if(v!=null&&rule.test(v))v.revoked=true;
        for(var f:CONTROLS.values())if(rule.test(f))f.revoked=true;
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel w&&w.getServer().isSameThread())
            revoke(f->e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a);
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())revoke(f->e.getEntity()==f.a||e.getEntity()==f.t);
    }
}
