package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.fire.explosion.ExplosionBlasts;

import com.github.hvnbael.trnightmare.ability.battlewill.ArtSupport;
import com.github.hvnbael.trnightmare.ability.magic.earth.wood.WoodMagic;
import com.github.hvnbael.trnightmare.ability.magic.gravity.GravityMagic;
import com.github.hvnbael.trnightmare.ability.magic.water.bubble.BubbleMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareGravityMagicConfig;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import dev.tensura.aci.mixin.ScopedHeavenDropAccess;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Original-only native Heaven Drop; retains native lift, slam and paired damage, not splash or shared fall protection. */
public enum ScopedHeavenDrop implements AciApi.Adapter {
    INPUT;
    public static final String GRAVITY="com.github.hvnbael.trnightmare.ability.magic.gravity.",
        TYPE=GRAVITY+"HeavenDropMagic", NATIVE=GRAVITY+"GravityMagic";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:heaven_drop");
    private static final double RANGE=32D, WIDTH=10D, HEIGHT=15D, MP=49000D;
    private static final int CHANT=50, CD=60, LIFT=20, HOLD=10, MAX_AGE=95;
    private static final class Pin {static final boolean OK=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)
        &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();}
    public interface Woven {}
    public interface Drop {
        ServerLevel aci$world();LivingEntity aci$caster();DamageSource aci$source();Vec3 aci$center();
        long aci$start();float aci$scale();List<?> aci$lifted();
    }
    public interface Lifted {
        LivingEntity aci$target();double aci$startY();double aci$peakY();double aci$highest();boolean aci$landed();
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final class Cast {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;
        final Map<UUID,Long> nativeFall=new HashMap<>();
        Vec3 center, feet;float scale;long born,lastMove=Long.MIN_VALUE,guardTick=Long.MIN_VALUE;
        boolean entered,paid,attempted,begin,roster,armed,revoked,cooled,airborne,slam,completed,foreign;
        Drop body;Lifted lifted;DamageSource source;
        Cast(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();}
    }
    private static final class Step {
        final Cast f;
        boolean original,fall,navigation,wrote,announced;
        Step(Cast f){this.f=f;}
    }
    private static final class Split {
        final Cast f;final float amount;
        DamageSource first,second;int reads,parts,writes;
        boolean initial;
        Split(Cast f,float amount){this.f=f;this.amount=amount;}
    }
    private static final Map<Drop,Cast> DROPS=new IdentityHashMap<>();
    private static final Map<Mob,Cast> FALLS=new IdentityHashMap<>();
    private static final ThreadLocal<Cast> START=new ThreadLocal<>(), HOLDING=new ThreadLocal<>(), GUARD=new ThreadLocal<>(), LAND=new ThreadLocal<>();
    private static final ThreadLocal<Step> STEP=new ThreadLocal<>();
    private static final ThreadLocal<Split> HIT=new ThreadLocal<>(), DOUBLE=new ThreadLocal<>();
    static ScopedHeavenDrop adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.experimentalHeavenDrop
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Woven&&i.getSkill() instanceof Magic&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        var config=NightmareGravityMagicConfig.get();if(config==null||config.General==null)return false;
        var q=config.HeavenDrop;var m=(Magic)i.getSkill();
        return q!=null&&q.castTicks==CHANT&&q.magiculeCost==MP&&q.cooldown==CD&&q.aimRange==RANGE&&q.radius==WIDTH
            &&q.liftHeight==HEIGHT&&q.bossLiftHeight==5D&&q.liftTicks==LIFT&&q.holdTicks==HOLD&&q.slamSpeed==3D
            &&q.damagePerBlock==16F&&q.maxDamage==400F&&q.immovableDamage==80F
            &&q.shockwaveRadius==3D&&q.shockwaveDamage==30F&&q.shockwaveKnockback==.6D
            &&config.General.masteredDamageMultiplier==1.5F&&m.getMagiculeCost(a,i,0)==MP&&m.getAuraCost(a,i,0)==0D;
    }
    private static boolean clean(LivingEntity t){
        var p=t.getPersistentData();
        return !t.isInLiquid()&&!t.isNoGravity()&&!t.isFallFlying()&&!t.hasEffect(MobEffects.LEVITATION)&&!t.hasEffect(MobEffects.SLOW_FALLING)
            &&!t.hasEffect(NightmareMobEffects.WEIGHTLESS)&&!p.contains("trnightmareZeroGravitySlam")&&!p.contains("trnightmareZeroGravityBy");
    }
    private static boolean pair(Cast f){
        var a=f.a;var t=f.t;var w=f.w;var i=f.i;
        if(adapter(i)==null||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!w.getServer().isSameThread()
            ||a.level()!=w||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()||a.getTarget()!=t||t.getTarget()!=a
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isUsingItem()||a.isSleeping()
            ||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()||t.isInvulnerable()||!t.isPickable()
            ||!clean(t)||a.isInLiquid()||BubbleMagic.imprisoned(t)||ArtSupport.noForcedMove(t)||WoodMagic.isBoss(t)||!ExplosionBlasts.enemy(a,t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||DragonForceModes.carrying(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0D||!i.canInteractSkill(a)||!config(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private static boolean funding(Cast f){
        var e=TensuraStorages.getExistenceFrom(f.a);double cap=EnergyHelper.getMaxMagicule(f.a);
        return ((Magic)f.i.getSkill()).getCastingTime(f.i,f.a)==CHANT&&!f.a.hasInfiniteMaterials()&&e!=null&&Double.isFinite(cap)&&cap>0D&&Double.isFinite(e.getMagicule())
            &&Double.isFinite(e.getAura())&&e.getMagicule()>=MP+Math.max(1D,cap*.1D)&&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0);
    }
    private static boolean stockFall(Cast f){
        var until=ScopedHeavenDropAccess.fallGuard().get(f.t.getUUID());
        return until!=null&&until>=f.w.getGameTime();
    }
    private static boolean idle(Cast f){
        if(FALLS.containsKey(f.t)||FALLS.size()>=48||stockFall(f))return false;
        for(var d:ScopedHeavenDropAccess.drops())if(d instanceof Drop row){
            if(row.aci$caster()==f.a)return false;
            for(Object p:row.aci$lifted())if(p instanceof Lifted l&&l.aci$target()==f.t&&!l.aci$landed())return false;
        }
        return true;
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<=w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean column(Cast f,Vec3 base){
        var t=f.t;var w=f.w;
        var b=t.getBoundingBox().move(base.subtract(t.position())).expandTowards(0D,HEIGHT+.75D,0D).deflate(.02D);
        if(!loaded(w,b.inflate(1D))||w.getBlockCollisions(t,b).iterator().hasNext())return false;
        return w.getEntities(t,b,e->e!=f.a&&e.isAlive()&&(e.isPickable()||e.canBeCollidedWith())).isEmpty();
    }
    private static AABB roster(Vec3 c){
        return new AABB(c.x-WIDTH-1D,c.y-4D,c.z-WIDTH-1D,c.x+WIDTH+1D,c.y+10D,c.z+WIDTH+1D);
    }
    private static boolean opportunity(Cast f){
        var a=f.a;var t=f.t;var w=f.w;
        if(!a.onGround()||!t.onGround()||!a.hasLineOfSight(t)||a.distanceToSqr(t)<4D||a.distanceToSqr(t)>24D*24D
            ||!loaded(w,new AABB(a.getEyePosition(),a.getEyePosition().add(a.getViewVector(1F).scale(RANGE))).inflate(1D))
            ||GravityMagic.aimedEnemy(a,RANGE)!=t
            ||ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,RANGE,1.5D,true,true,true)!=t
            ||!column(f,t.position()))return false;
        var p=GravityMagic.aimPoint(w,a,RANGE);
        if(p==null||!Double.isFinite(p.x)||!Double.isFinite(p.y)||!Double.isFinite(p.z)||Math.abs(p.y-t.getY())>.12D
            ||Math.abs(p.x-t.getX())>1e-6||Math.abs(p.z-t.getZ())>1e-6||!loaded(w,roster(p)))return false;
        var floor=w.clip(new ClipContext(t.position().add(0,.15D,0),t.position().add(0,-.4D,0),
            ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,t));
        if(floor.getType()!=HitResult.Type.BLOCK||Math.abs(floor.getLocation().y-t.getY())>.12D)return false;
        f.center=p;f.feet=t.position();return true;
    }
    private static Cast draft(Mob a,LivingEntity x,ManasSkillInstance i,int key){
        return x instanceof Mob t&&a.level() instanceof ServerLevel?new Cast(a,t,i,key):null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=draft(a,a.getTarget(),i,-1);
        return f!=null&&pair(f)&&funding(f)&&idle(f)&&a.onGround()&&f.t.onGround()&&a.distanceToSqr(f.t)<=24D*24D;
    }
    static boolean aim(Mob a,LivingEntity x,ManasSkillInstance i){
        if(x!=a.getTarget()||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,x.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return opportunity(draft(a,x,i,-1));
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    public double range(Mob a,ManasSkillInstance i){return 24D;}
    public double priority(){return 86D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slot(Cast f){
        var r=TensuraStorages.getAbilityFrom(f.a);return r!=null&&r.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick,BooleanSupplier stock){
        var f=draft(a,t,i,key);
        if(f==null||HOLDING.get()!=null||tick<0||tick>CHANT||!aim(a,t,i)||!slot(f))return false;
        HOLDING.set(f);try{return stock.getAsBoolean()&&pair(f)&&slot(f);}finally{HOLDING.remove();}
    }
    public static boolean circle(LivingEntity a,ManasSkillInstance i,int m){
        var f=HOLDING.get();return f==null||f.a!=a||f.i!=i||m!=0;
    }
    static boolean release(Mob a,LivingEntity x,ManasSkillInstance i,int key,Runnable stock){
        var f=draft(a,x,i,key);
        if(f==null||START.get()!=null||!slot(f)||!aim(a,x,i)||!opportunity(f))return false;
        START.set(f);
        try{
            stock.run();f.armed=f.paid&&f.cooled&&f.body!=null&&pair(f)&&slot(f);
            if(f.armed)FALLS.put(f.t,f);
            return f.armed;
        }catch(Declined no){return false;}
        finally{
            START.remove();if(!f.armed){f.revoked=true;if(f.body!=null)ScopedHeavenDropAccess.drops().remove(f.body);DROPS.remove(f.body);}
        }
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var f=START.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.i!=i||m!=0||f.attempted||!pair(f)||!slot(f)||!idle(f)||!funding(f)||!opportunity(f))return true;
        f.attempted=true;f.born=f.w.getGameTime();f.scale=i.isMastered(a)?1.5F:1F;
        var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        f.paid=!stock.getAsBoolean()&&e==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-e.getMagicule()-MP)<1e-6&&ap==e.getAura();
        return !f.paid||!pair(f)||!slot(f);
    }
    private static boolean source(Cast f,DamageSource d){
        return d!=null&&d.getEntity()==f.a&&d.getDirectEntity()==f.a&&d instanceof TensuraDamageSource s
            &&s.tensura$getAbilityInstance()==f.i&&s.tensura$getAbilityMode()==0;
    }
    public static void start(ServerLevel w,LivingEntity a,DamageSource d,Vec3 center,float scale,Runnable stock){
        var f=START.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.begin||!f.paid||f.w!=w||!pair(f)||!slot(f)||!idle(f)||!source(f,d)||!d.is(TensuraDamageTypes.GRAVITY_ELEMENTAL)
            ||scale!=f.scale||!center.equals(f.center)||!f.feet.equals(f.t.position())||!column(f,f.feet))throw new Declined();
        f.begin=true;f.source=d;stock.run();
        if(f.body==null)throw new Declined();
    }
    public static <T extends LivingEntity> List<T> select(ServerLevel w,Class<T> t,AABB box,Predicate<? super T> p,
        Function<Predicate<? super T>,List<T>> stock){
        var f=START.get();if(f==null)return stock.apply(p);
        if(!f.begin||f.roster||!slot(f)||!pair(f)||w!=f.w||!t.equals(LivingEntity.class)||!box.equals(roster(f.center))
            ||!loaded(w,box)||!column(f,f.feet))throw new Declined();
        f.roster=true;return stock.apply(x->x==f.t&&p.test(x));
    }
    public static boolean addLift(List<?> l,Object row,BooleanSupplier stock){
        var f=START.get();if(f==null){
            if(row instanceof Lifted q&&q.aci$target() instanceof Mob t){
                var owned=FALLS.get(t);if(owned!=null){owned.revoked=true;owned.foreign=true;}
            }
            return stock.getAsBoolean();
        }
        if(!f.roster||f.lifted!=null||!f.begin||!pair(f)||!slot(f)||!(row instanceof Lifted t)||t.aci$target()!=f.t
            ||t.aci$landed()||t.aci$startY()!=f.feet.y||t.aci$highest()!=f.feet.y||t.aci$peakY()!=f.feet.y+HEIGHT
            ||!l.isEmpty()||!column(f,f.feet))throw new Declined();
        if(!stock.getAsBoolean()||l.size()!=1||l.get(0)!=t)throw new Declined();
        f.lifted=t;return true;
    }
    public static boolean addDrop(List<?> l,Object row,BooleanSupplier stock){
        var f=START.get();if(f==null)return stock.getAsBoolean();
        if(!f.roster||!f.begin||f.body!=null||f.lifted==null||!pair(f)||!slot(f)||l!=ScopedHeavenDropAccess.drops()
            ||!(row instanceof Drop d)||d.aci$caster()!=f.a||d.aci$world()!=f.w||d.aci$source()!=f.source
            ||d.aci$start()!=f.born||d.aci$scale()!=f.scale||!d.aci$center().equals(f.center)||d.aci$lifted().size()!=1
            ||d.aci$lifted().get(0)!=f.lifted||!Long.valueOf(f.born+110L).equals(f.nativeFall.get(f.t.getUUID())))throw new Declined();
        if(!stock.getAsBoolean()||!l.contains(row))throw new Declined();
        f.body=d;DROPS.put(d,f);return true;
    }
    public static boolean immovableDamage(BooleanSupplier stock){
        return START.get()==null&&stock.getAsBoolean();
    }
    public static void cooldown(ManasSkillInstance i,int seconds,int mode,Runnable stock){
        var f=START.get();if(f==null){stock.run();return;}
        if(f.i!=i||mode!=0||seconds!=CD||!f.paid||f.body==null||f.cooled||!pair(f)||!slot(f))throw new Declined();
        stock.run();f.cooled=i.getCoolDown(0)==CD;
    }
    private static long age(Cast f){return f.w.getGameTime()-f.born;}
    private static boolean inColumn(Cast f){
        return f.feet!=null&&Math.abs(f.feet.x-f.t.getX())<=.65D&&Math.abs(f.feet.z-f.t.getZ())<=.65D
            &&f.t.getY()>=f.feet.y-.25D&&f.t.getY()<=f.feet.y+HEIGHT+1.5D;
    }
    private static boolean live(Cast f){
        return f.armed&&!f.revoked&&!f.completed&&FALLS.get(f.t)==f&&age(f)>=0&&age(f)<=MAX_AGE
            &&pair(f)&&inColumn(f)&&column(f,f.feet)&&ScopedHeavenDropAccess.drops().contains(f.body)
            &&!stockFall(f);
    }
    public static void tick(MinecraftServer s,Runnable stock){
        if(DROPS.isEmpty()&&FALLS.isEmpty()){stock.run();return;}
        ScopedHeavenDropAccess.drops().removeIf(row->row instanceof Drop d&&DROPS.containsKey(d)&&d.aci$world().getServer()==s&&!live(DROPS.get(d)));
        STEP.remove();
        try{stock.run();}finally{
            STEP.remove();
            DROPS.entrySet().removeIf(e->e.getValue().w.getServer()==s&&!ScopedHeavenDropAccess.drops().contains(e.getKey()));
            FALLS.entrySet().removeIf(e->{var f=e.getValue();if(f.w.getServer()!=s)return false;
                return !live(f)&&(!guardLive(f)||f.t.onGround()&&f.w.getGameTime()-f.lastMove>1L);
            });
        }
    }
    public static Object nextDrop(Object row){
        STEP.remove();var f=row instanceof Drop d?DROPS.get(d):null;if(f!=null)STEP.set(new Step(f));return row;
    }
    public static Object nextLift(Object row){
        var q=STEP.get();if(q!=null)q.original=row==q.f.lifted&&live(q.f);
        return row;
    }
    private static boolean step(Step q,LivingEntity t){return q!=null&&q.original&&t==q.f.t&&live(q.f);}
    public static boolean fallDistance(LivingEntity t,float v,boolean terminal){
        var q=STEP.get();if(q==null)return true;
        if(!step(q,t)||v!=0F)return false;
        if(terminal)return LAND.get()==q.f&&q.f.slam;
        q.fall=true;return true;
    }
    public static void guard(LivingEntity t,int ticks,Runnable stock){
        var f=START.get();var q=STEP.get();
        if(f==null&&q==null){stock.run();return;}
        if(f!=null){
            if(!f.begin||f.lifted==null||f.t!=t||!pair(f)||!slot(f)||ticks!=110)return;
        }else{
            f=q.f;
            if(!step(q,t)||!q.fall||ticks!=(LAND.get()==f?10:20))return;
        }
        if(GUARD.get()!=null)return;
        GUARD.set(f);try{stock.run();}finally{GUARD.remove();}
    }
    public static Object guardWrite(Map<?,?> map,Object key,Object until,BiFunction<?,?,?> merge,
            Function<Map<?,?>,Object> stock){
        var f=GUARD.get();if(f==null)return stock.apply(map);
        if(!key.equals(f.t.getUUID())||!(until instanceof Long v)||!f.w.getServer().isSameThread()||f.t.level()!=f.w
            ||v!=f.w.getGameTime()+(START.get()==f?110L:LAND.get()==f?10L:20L))return null;
        Object old=stock.apply(f.nativeFall);
        if(f.nativeFall.get(key)!=null&&f.nativeFall.get(key)>=v)f.guardTick=f.w.getGameTime();
        return old;
    }
    public static boolean canStopNavigation(PathNavigation p){
        var q=STEP.get();if(q==null)return true;
        return step(q,q.f.t)&&q.fall&&q.f.guardTick==q.f.w.getGameTime()&&p==q.f.t.getNavigation()&&(q.navigation=true);
    }
    private static double vertical(Cast f){
        long a=age(f);
        if(a<=LIFT){
            double y=(1D-Math.pow(1D-a/(double)LIFT,3D))*(f.lifted.aci$peakY()-f.lifted.aci$startY())+f.lifted.aci$startY();
            return Mth.clamp(y-f.t.getY(),-1D,2D);
        }
        if(a<=LIFT+HOLD)return Mth.clamp((f.lifted.aci$peakY()-f.t.getY())*.5D,-.5D,.5D);
        return -3D;
    }
    public static void move(LivingEntity t,double x,double y,double z,Runnable stock){
        var q=STEP.get();if(q==null){stock.run();return;}
        if(!step(q,t)||!q.navigation||q.wrote||q.f.lastMove==q.f.w.getGameTime()||x!=0D||z!=0D||Math.abs(y-vertical(q.f))>1e-8
            ||!loaded(q.f.w,t.getBoundingBox().expandTowards(0D,y,0D)))return;
        stock.run();q.wrote=t.getDeltaMovement().equals(new Vec3(x,y,z));
        if(q.wrote){q.f.lastMove=q.f.w.getGameTime();if(y>.1D)q.f.airborne=true;}
    }
    public static boolean mark(LivingEntity t,boolean b){
        var q=STEP.get();return q==null||step(q,t)&&q.wrote&&b&&!q.announced&&(q.announced=true);
    }
    private static boolean guardLive(Cast f){
        var w=f.w;var t=f.t;var deadline=f.nativeFall.get(t.getUUID());
        return f.armed&&!f.foreign&&f.airborne&&w.getServer().isSameThread()&&t.level()==w&&w.getEntity(t.getUUID())==t
            &&t.isAlive()&&!t.isRemoved()&&deadline!=null&&deadline>=w.getGameTime()&&inColumn(f)&&clean(t)&&!BubbleMagic.imprisoned(t)
            &&loaded(w,t.getBoundingBox());
    }
    public static boolean naturalFall(LivingEntity t,LivingIncomingDamageEvent event,BooleanSupplier stock){
        if(stock.getAsBoolean())return true;
        var f=t instanceof Mob m?FALLS.get(m):null;
        if(f==null||event.getEntity()!=t||!guardLive(f))return false;
        var d=event.getSource();
        return d.is(DamageTypes.FALL)&&d.getEntity()==null&&d.getDirectEntity()==null;
    }
    public static void land(Object body,Object lift,Runnable stock){
        var q=STEP.get();if(q==null){stock.run();return;}
        var f=q.f;
        if(!step(q,f.t)||f.body!=body||f.lifted!=lift||!f.lifted.aci$landed()||!q.navigation||f.slam||!f.airborne
            ||!f.t.onGround()||age(f)<=31L||f.lifted.aci$highest()-f.t.getY()<1D||f.lifted.aci$highest()-f.t.getY()>18D
            ||f.w.getGameTime()-f.lastMove>1L)return;
        f.slam=true;LAND.set(f);
        try{stock.run();}finally{LAND.remove();f.completed=true;}
    }
    public static <T extends LivingEntity> List<T> noSplash(Supplier<List<T>> stock){
        return LAND.get()==null?stock.get():List.of();
    }
    public static boolean direct(LivingEntity t,DamageSource d,float damage,boolean reset,BooleanSupplier stock){
        var f=LAND.get();if(f==null)return stock.getAsBoolean();
        var q=STEP.get();float actual=Math.min(400F*f.scale,(float)Math.max(0D,f.lifted.aci$highest()-t.getY())*16F*f.scale);
        if(!step(q,t)||t!=f.t||!f.slam||HIT.get()!=null||d!=f.source||!source(f,d)||!reset||damage!=actual||damage<=0F
            ||f.guardTick!=f.w.getGameTime())return false;
        var p=new Split(f,damage);HIT.set(p);
        try{boolean accepted=stock.getAsBoolean();if(p.parts>0)Combat.directOutcome(f.a,t,ID,accepted);return accepted;}
        finally{HIT.remove();}
    }
    public static boolean splitSource(LivingEntity t,DamageSource d,float total,float ratio,boolean reset){
        var p=HIT.get();return p==null||p.f.t==t&&p.f.source==d&&total==p.amount&&ratio==.3F&&reset&&
            step(STEP.get(),t)&&p.reads++==0;
    }
    public static boolean firstReset(LivingEntity t,int n,DamageSource d){
        var p=HIT.get();return p==null||p.reads==1&&n==0&&p.f.source==d&&step(STEP.get(),t)&&!p.initial&&(p.initial=true);
    }
    public static boolean directFallback(BooleanSupplier stock){return HIT.get()==null&&stock.getAsBoolean();}
    public static boolean split(Entity t,DamageSource a,float x,DamageSource b,float y,BooleanSupplier stock){
        var p=HIT.get();if(p==null)return stock.getAsBoolean();
        if(t!=p.f.t||!step(STEP.get(),p.f.t)||!p.initial||DOUBLE.get()!=null||!source(p.f,a)||!source(p.f,b)||a==b
            ||!a.is(TensuraDamageTypes.GRAVITY_ELEMENTAL)||!b.is(TensuraDamageTypes.MAGIC_GENERIC)
            ||x!=p.amount*.3F||y!=p.amount-x)return false;
        p.first=a;p.second=b;DOUBLE.set(p);
        try{return stock.getAsBoolean();}finally{DOUBLE.remove();}
    }
    public static boolean halvesReset(Entity t,int n,DamageSource a,DamageSource b){
        var p=DOUBLE.get();return p==null||t==p.f.t&&p.first==a&&p.second==b&&p.writes<2
                    &&(n==0?p.parts==1:n==20&&p.parts==2)&&step(STEP.get(),p.f.t)&&++p.writes>0;
    }
    public static boolean half(Entity t,DamageSource d,float amount,BooleanSupplier stock){
        var p=DOUBLE.get();if(p==null)return stock.getAsBoolean();
        float first=p.amount*.3F;int n=p.parts;
        if(t!=p.f.t||!step(STEP.get(),p.f.t)||!source(p.f,d)||(n==0?d!=p.second||amount!=p.amount-first:n!=1||d!=p.first||amount!=first))return false;
        p.parts++;
        var q=STEP.get();var l=LAND.get();
        DOUBLE.remove();HIT.remove();STEP.remove();LAND.remove();
        try{return stock.getAsBoolean();}finally{STEP.set(q);LAND.set(l);HIT.set(p);DOUBLE.set(p);}
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        revoke(w,f->e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        revoke(w,f->e.getEntity()==f.a||e.getEntity()==f.t);
        if(e.getEntity() instanceof Mob m)FALLS.remove(m);
    }
    private static void revoke(ServerLevel w,Predicate<Cast> p){
        var f=START.get();if(f!=null&&f.w==w&&p.test(f))f.revoked=true;
        for(var q:List.copyOf(FALLS.values()))if(q.w==w&&p.test(q))q.revoked=true;
    }
    static void stop(ServerStoppedEvent e){
        var s=e.getServer();
        ScopedHeavenDropAccess.drops().removeIf(r->r instanceof Drop d&&d.aci$world().getServer()==s&&DROPS.containsKey(d));
        DROPS.entrySet().removeIf(x->x.getValue().w.getServer()==s);
        FALLS.entrySet().removeIf(x->x.getValue().w.getServer()==s);
    }
}
