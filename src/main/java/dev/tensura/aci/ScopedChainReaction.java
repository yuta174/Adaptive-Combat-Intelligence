package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.fire.explosion.ExplosionBlasts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareExplosionMagicConfig;
import com.github.hvnbael.trnightmare.util.damage.NightmareDamageTypes;
import dev.tensura.aci.mixin.ScopedChainReactionAccess;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.GreaterDaemonEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Actual stock aspectual Cast: one genuine bomb contact, then native six-tick original Sparks. */
public enum ScopedChainReaction implements AciApi.Adapter {
    INPUT;
    public static final String PKG="com.github.hvnbael.trnightmare.ability.magic.fire.explosion.";
    public static final String TYPE=PKG+"ChainReactionMagic";
    public interface Woven {}
    public interface Row {
        ServerLevel aci$world(); LivingEntity aci$actor(); DamageSource aci$source(); boolean aci$mastered();
        Map<UUID,Integer> aci$hits(); Set<UUID> aci$burst(); List<?> aci$sparks();
        Vec3 aci$pos(); Vec3 aci$vel(); int aci$age(); int aci$life(); boolean aci$live(); int aci$count();
    }
    public interface Spark {
        LivingEntity aci$target(); Vec3 aci$from(); Vec3 aci$aim(); int aci$age(); int aci$hops();
    }
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:chain_reaction");
    private static final int CHANT=30,CD=12,LIFE=30,SPARK_TICKS=6;
    private static final double COST=2500D,RANGE=24D,SPEED=1.6D;
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final class Flight {
        final Mob a;final Warden t;final ManasSkillInstance i;final ServerLevel w;final int key;
        final Set<Object> sparks=Collections.newSetFromMap(new IdentityHashMap<>());
        Row r;Vec3 contact;TickingSkill held;long born=-1,contactAt=-1;
        boolean paid,armed,cooled,revoked,bombTried,pressed,registered,releaseSeen,providerSeen,observed;
        int sparkBursts,last;
        Flight(Mob a,Warden t,ManasSkillInstance i,int key){
            this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();
        }
    }
    private static final class Native {
        final Flight f;final boolean bomb;
        boolean clipped,queried,fired;
        Vec3 hit;
        Native(Flight f,boolean bomb){this.f=f;this.bomb=bomb;}
    }
    private static final class Strike{
        final Flight f;final Vec3 c;final float amount;final double radius;
        boolean consumed,reset,pushed,marked;int oldTimer;
        Strike(Flight f,Vec3 c,float amount,double radius){this.f=f;this.c=c;this.amount=amount;this.radius=radius;}
    }
    private static final ThreadLocal<Flight> RELEASING=new ThreadLocal<>(),HOLD=new ThreadLocal<>(),PRESS=new ThreadLocal<>();
    private static final ThreadLocal<Native> AIR=new ThreadLocal<>();
    private static final ThreadLocal<Strike> STRIKE=new ThreadLocal<>(),BLAST=new ThreadLocal<>(),PUSH=new ThreadLocal<>();
    private static final Map<Mob,Flight> STARTED=new IdentityHashMap<>();
    private static final Map<Row,Flight> LIVE=new IdentityHashMap<>();

    static ScopedChainReaction adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.experimentalChainReaction
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Magic&&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean config(){
        var root=NightmareExplosionMagicConfig.get();if(root==null||root.ChainReaction==null)return false;
        var c=root.ChainReaction;
        return c.castTicks==CHANT&&c.magiculeCost==COST&&c.cooldown==CD&&c.bombSpeed==SPEED&&c.bombRange==48D
            &&c.bombDamage==60F&&c.bombRadius==3D&&c.terrainRadius==2D&&c.sparks==4&&c.hopRange==8D
            &&c.hops==2&&c.masteredHops==6&&c.hopTicks==SPARK_TICKS&&c.sparkDamage==25F&&c.sparkRadius==1.5D
            &&c.maxHitsPerTarget==3&&c.corpseDamage==20F&&c.corpseRadius==2.5D;
    }
    private static boolean bothRules(ServerLevel w){
        return !TensuraGameRules.canSkillGrief(w)&&!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }
    private static boolean finite(Vec3 x){return x!=null&&Double.isFinite(x.x)&&Double.isFinite(x.y)&&Double.isFinite(x.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean id(ServerLevel w,LivingEntity x){
        return x.isAlive()&&!x.isRemoved()&&x.level()==w&&w.getEntity(x.getUUID())==x&&w.getEntity(x.getId())==x;
    }
    private static boolean pair(Flight f){
        var a=f.a;var t=f.t;var w=f.w;var i=f.i;var b=SkillAPI.getSkillsFrom(a);
        return !f.revoked&&adapter(i)!=null&&config()&&w.getServer().isSameThread()&&bothRules(w)
            &&(a.getClass()==GoblinEntity.class||a.getClass()==GreaterDaemonEntity.class)
            &&t.getClass()==Warden.class&&t.getType()==EntityType.WARDEN&&t.getMaxHealth()==500F
            &&id(w,a)&&id(w,t)&&a.getTarget()==t&&t.getTarget()==a&&t.canTargetEntity(a)&&a.canAttack(t)
            &&!a.isNoAi()&&!a.isBaby()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()
            &&!t.isInvulnerable()&&t.isPickable()&&ExplosionBlasts.enemy(a,t)&&!t.isAlliedTo(a)
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)&&!StockCastOwnership.blocksAci(a)
            &&!StockCastOwnership.blocksAci(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&w.players().stream().noneMatch(p->p.distanceToSqr(a)<64D*64D||p.distanceToSqr(t)<64D*64D)
            &&b!=null&&b.getSkill(ID).orElse(null)==i&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&!i.isToggled()&&i.canInteractSkill(a);
    }
    private static boolean funds(Flight f){
        var ep=TensuraStorages.getExistenceFrom(f.a);var m=(Magic)f.i.getSkill();double max=EnergyHelper.getMaxMagicule(f.a);
        return ep!=null&&!f.a.hasInfiniteMaterials()&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=COST+Math.max(1D,max*.1D)&&!f.i.isMastered(f.a)&&!f.i.onCoolDown(0)
            &&!m.isCastingBlocked(f.i,f.a)&&m.getCastingTime(f.i,f.a)==CHANT&&m.getMagiculeCost(f.a,f.i,0)==COST&&m.getAuraCost(f.a,f.i,0)==0D
            &&f.i.canActivateSkill(f.a,0)&&ScopedNuclearProtection.clear(f.t);
    }
    private static boolean slot(Flight f){
        var slots=TensuraStorages.getAbilityFrom(f.a);return slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static Flight draft(Mob a,LivingEntity t,ManasSkillInstance i,int key){
        return t instanceof Warden q&&a.level() instanceof ServerLevel?new Flight(a,q,i,key):null;
    }
    private static Vec3 origin(Flight f){return f.a.getEyePosition().add(f.a.getLookAngle().scale(.8D)).add(0,-.25D,0);}
    private static boolean room(Flight f,Vec3 p){
        if(!finite(p))return false;
        var b=new AABB(p,p).inflate(10D);
        return loaded(f.w,b)&&f.w.getEntitiesOfClass(LivingEntity.class,b,t->t!=f.a&&t!=f.t&&t.isAlive()&&!t.isSpectator()).isEmpty();
    }
    private static boolean unique(Flight f){
        for(Object x:ScopedChainReactionAccess.casts())if(x instanceof Row r&&(r.aci$actor()==f.a||LIVE.containsKey(r)&&LIVE.get(r).t==f.t))return false;
        return LIVE.size()<24;
    }
    private static boolean choose(Flight f,boolean turn){
        if(!pair(f)||!funds(f)||!unique(f)||f.t.getHealth()<=140F||!f.a.hasLineOfSight(f.t)
            ||f.a.distanceToSqr(f.t)<9D||f.a.distanceToSqr(f.t)>RANGE*RANGE||!room(f,f.t.position()))return false;
        var t=f.t.getBoundingBox().getCenter();
        if(turn){f.a.lookAt(Anchor.EYES,t);f.a.setYHeadRot(f.a.getYRot());}
        Vec3 p=origin(f),delta=t.subtract(p),dir=f.a.getLookAngle();double d=delta.dot(dir);
        return d>0&&delta.subtract(dir.scale(d)).lengthSqr()<.5D&&loaded(f.w,new AABB(p,t).inflate(2D))
            &&f.w.clip(new ClipContext(p,t,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,net.minecraft.world.phys.shapes.CollisionContext.empty())).getType()==HitResult.Type.MISS;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=draft(a,a.getTarget(),i,-1);return f!=null&&pair(f)&&funds(f)&&unique(f)&&a.distanceToSqr(f.t)<=RANGE*RANGE&&f.t.getHealth()>140F;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var f=draft(a,t,i,-1);return t==a.getTarget()&&f!=null&&choose(f,true);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public double priority(){return 77D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double ignored){return COST;}
    private static boolean held(Flight f,int age){
        var b=SkillAPI.getSkillsFrom(f.a);
        return f.held!=null&&b!=null&&b.getHeldSkills().size()==1&&b.getHeldSkills().stream().anyMatch(h->h==f.held)
            &&f.held.matches(f.i.getSkill(),0,f.key)&&f.held.getDuration()==age;
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        var f=draft(a,t,i,key);var b=SkillAPI.getSkillsFrom(a);
        if(PRESS.get()!=null||HOLD.get()!=null||RELEASING.get()!=null||f==null||b==null||!b.getHeldSkills().isEmpty()
            ||STARTED.containsKey(a)||STARTED.size()>=24||!slot(f)||!choose(f,true))return false;
        PRESS.set(f);
        try{
            if(!stock.getAsBoolean()||!f.pressed||!f.registered||!held(f,0)||!pair(f)||!slot(f))return false;
            STARTED.put(a,f);return true;
        }catch(Declined denied){return false;}finally{
            PRESS.remove();
            if(STARTED.get(a)!=f&&f.held!=null){
                for(var it=b.getHeldSkills().iterator();it.hasNext();)
                    if(it.next()==f.held){it.remove();i.getSkill().removeAttributeModifiers(i,a,0);break;}
            }
        }
    }
    public static boolean canActivate(ManasSkillInstance i,LivingEntity a,int m,BooleanSupplier stock){
        var f=PRESS.get();if(f==null)f=RELEASING.get();
        if(f==null||a!=f.a)return stock.getAsBoolean();
        return i==f.i&&m==0&&slot(f)&&pair(f)&&stock.getAsBoolean();
    }
    public static void pressInput(ManasSkillInstance i,LivingEntity a,int key,int m,Runnable stock){
        var f=PRESS.get();if(f==null||a!=f.a){stock.run();return;}
        if(f.pressed||i!=f.i||key!=f.key||m!=0||!slot(f)||!pair(f))throw new Declined();
        f.pressed=true;stock.run();
    }
    public static void registerInput(LivingEntity a,ManasSkill skill,int m,int key,Runnable stock){
        var f=PRESS.get();if(f==null||a!=f.a){stock.run();return;}
        var b=SkillAPI.getSkillsFrom(a);
        if(!f.pressed||f.registered||skill!=f.i.getSkill()||m!=0||key!=f.key
            ||b==null||!b.getHeldSkills().isEmpty()||!slot(f)||!pair(f))throw new Declined();
        f.registered=true;stock.run();
        var owned=b.getHeldSkills().stream().filter(h->h.matches(skill,0,key)&&h.getDuration()==0).toList();
        if(owned.size()!=1)throw new Declined();
        f.held=owned.getFirst();
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int age,BooleanSupplier stock){
        var f=STARTED.get(a);if(HOLD.get()!=null||f==null||f.t!=t||f.i!=i||f.key!=key
            ||age!=f.last+1||age>CHANT||!held(f,age)||!slot(f)||!choose(f,true))return false;
        HOLD.set(f);
        try{
            if(!stock.getAsBoolean()||!pair(f)||!slot(f)||!held(f,age))return false;
            f.last=age;return true;
        }finally{HOLD.remove();}
    }
    public static boolean chantCircle(LivingEntity a,ManasSkillInstance i,int m){
        var f=HOLD.get();return f==null||f.a!=a||f.i!=i||m!=0; // Do not persist a private ACI chant circle.
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        var f=STARTED.get(a);
        if(RELEASING.get()!=null||f==null||f.t!=t||f.i!=i||f.key!=key||f.last!=CHANT
            ||!held(f,CHANT+1)||!slot(f)||!choose(f,true))return false;
        RELEASING.set(f);try{
            stock.run();f.armed=f.releaseSeen&&f.providerSeen&&f.paid&&f.cooled&&state(f)&&pair(f)&&slot(f);return f.armed;
        }catch(Declined denied){return false;}finally{RELEASING.remove();if(!f.armed&&f.r!=null)retire(f);}
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=STARTED.get(a);
        if(f!=null&&(i==null||f.i==i)&&STARTED.remove(a,f)&&!f.armed)f.revoked=true;
    }
    public static void releaseInput(ManasSkillInstance i,LivingEntity a,int age,int key,int m,boolean provider,Runnable stock){
        var f=RELEASING.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.i!=i||key!=f.key||age!=CHANT+1||m!=0||!slot(f)||!pair(f)||!held(f,age))throw new Declined();
        if(provider){if(!f.releaseSeen||f.providerSeen)throw new Declined();f.providerSeen=true;}
        else {if(f.releaseSeen)throw new Declined();f.releaseSeen=true;}
        stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var f=RELEASING.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(!f.providerSeen||f.i!=i||m!=0||f.paid||!slot(f)||!choose(f,false))return true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-COST)<1e-6&&ep.getAura()==ap;
        return !f.paid||!pair(f)||!slot(f);
    }
    private static boolean source(Flight f,DamageSource d){
        return d!=null&&d.getEntity()==f.a&&d.getDirectEntity()==f.a&&d.is(NightmareDamageTypes.BLAST)
            &&d instanceof TensuraDamageSource s&&s.tensura$getAbilityInstance()==f.i&&s.tensura$getAbilityMode()==0
            &&s.tensura$getMagiculeCost()==COST&&s.tensura$getAuraCost()==0D;
    }
    private static boolean state(Flight f){
        var r=f.r;return r!=null&&LIVE.get(r)==f&&ScopedChainReactionAccess.casts().stream().anyMatch(x->x==r)
            &&r.aci$world()==f.w&&r.aci$actor()==f.a&&source(f,r.aci$source())&&!r.aci$mastered()
            &&r.aci$life()==LIFE&&r.aci$age()>=0&&r.aci$age()<=LIFE&&finite(r.aci$pos())&&finite(r.aci$vel())
            &&r.aci$burst().isEmpty()&&r.aci$hits().size()<=1&&r.aci$hits().entrySet().stream().allMatch(x->x.getKey().equals(f.t.getUUID())&&x.getValue()>=1&&x.getValue()<=3)
            &&r.aci$count()>=0&&r.aci$count()<=2&&r.aci$sparks().size()<=2&&r.aci$sparks().stream().allMatch(x->
                x instanceof Spark s&&f.sparks.contains(x)&&s.aci$target()==f.t&&s.aci$hops()==2&&s.aci$age()>=0&&s.aci$age()<=SPARK_TICKS
                &&finite(s.aci$aim())&&s.aci$from().equals(f.contact));
    }
    public static boolean enqueue(List<?> list,Object row,BooleanSupplier stock){
        var f=RELEASING.get();if(f==null)return stock.getAsBoolean();
        if(!f.paid||f.r!=null||list!=ScopedChainReactionAccess.casts()||!pair(f)||!slot(f)||!unique(f)
            ||!(row instanceof Row r)||r.aci$world()!=f.w||r.aci$actor()!=f.a||r.aci$mastered()||!source(f,r.aci$source())
            ||!r.aci$live()||r.aci$age()!=0||r.aci$life()!=LIFE||r.aci$count()!=0||!r.aci$hits().isEmpty()||!r.aci$sparks().isEmpty()
            ||!r.aci$pos().equals(origin(f))||!r.aci$vel().equals(f.a.getLookAngle().scale(SPEED)))throw new Declined();
        f.r=r;f.born=f.w.getGameTime();LIVE.put(r,f);
        if(!stock.getAsBoolean()||!state(f))throw new Declined();
        return true;
    }
    public static void cooldown(ManasSkillInstance i,int s,int m,Runnable stock){
        var f=RELEASING.get();if(f==null||f.i!=i){stock.run();return;}
        if(!f.paid||!state(f)||!slot(f)||!pair(f)||f.cooled||s!=CD||m!=0)throw new Declined();
        stock.run();f.cooled=i.onCoolDown(0);
    }
    private static boolean current(Flight f){
        return f.armed&&state(f)&&pair(f)&&f.a.distanceToSqr(f.t)<=48D*48D&&ScopedNuclearProtection.clear(f.t)&&f.w.getGameTime()-f.born<=LIFE+SPARK_TICKS+2L;
    }
    public static void tick(Object cast,boolean bomb,Runnable stock){
        var f=LIVE.get(cast);if(f==null){stock.run();return;}
        if(AIR.get()!=null||!current(f)||!room(f,f.t.position())){f.revoked=true;return;}
        if(bomb){
            var start=f.r.aci$pos();var end=start.add(f.r.aci$vel());
            if(!finite(end)||!loaded(f.w,new AABB(start,end).inflate(2D))){f.revoked=true;return;}
        }
        AIR.set(new Native(f,bomb));try{stock.run();}catch(Declined declined){f.revoked=true;}finally{AIR.remove();}
    }
    public static BlockHitResult clip(ServerLevel w,Supplier<BlockHitResult> stock){
        var n=AIR.get();if(n==null)return stock.get();
        if(!n.bomb||n.clipped||n.f.w!=w||!current(n.f))throw new Declined();
        n.clipped=true;return stock.get();
    }
    public static EntityHitResult collision(Level w,Entity a,Vec3 from,Vec3 to,AABB box,Supplier<EntityHitResult> stock){
        var n=AIR.get();if(n==null)return stock.get();
        if(!n.bomb||!n.clipped||n.queried||w!=n.f.w||a!=n.f.a||!current(n.f)||!loaded(n.f.w,box)
            ||!from.equals(n.f.r.aci$pos())||!finite(to))throw new Declined();
        n.queried=true;
        var result=stock.get();
        if(result!=null){
            if(result.getEntity()!=n.f.t||!finite(result.getLocation()))throw new Declined();
            n.hit=result.getLocation();
        }
        return result;
    }
    public static void impact(Object r,Vec3 point,Runnable stock){
        var f=LIVE.get(r);if(f==null){stock.run();return;}var n=AIR.get();
        if(n==null||n.f!=f||!n.bomb||!n.queried||n.fired||!current(f)||n.hit==null||!n.hit.equals(point)||!room(f,point)||!ExplosionBlasts.inside(f.t,point,3D))
            throw new Declined(); // Never convert an unrelated block/range termination into an attack on another entity.
        n.fired=true;f.contact=point;f.contactAt=f.w.getGameTime();
        stock.run();
        if(!current(f)||f.r.aci$hits().getOrDefault(f.t.getUUID(),0)!=1||f.r.aci$count()!=2)throw new Declined();
    }
    public static <T extends LivingEntity> List<T> nextRoster(ServerLevel w,AABB box,List<T> stock){
        var n=AIR.get();if(n==null)return stock;var f=n.f;
        if(w!=f.w||!current(f)||f.contact==null||!loaded(w,box))throw new Declined();
        return stock.stream().filter(e->e==f.t).limit(1).toList(); // Keep the real native pending+hit cap and last-target exclusion.
    }
    public static boolean addSpark(List<?> to,Object x,BooleanSupplier stock){
        var n=AIR.get();if(n==null)return stock.getAsBoolean();var f=n.f;
        if(!n.bomb||!n.fired||!current(f)||to!=f.r.aci$sparks()||!f.bombTried||f.sparks.size()>=2
            ||!(x instanceof Spark s)||s.aci$target()!=f.t||s.aci$age()!=0||s.aci$hops()!=2||!s.aci$from().equals(f.contact)
            ||!s.aci$aim().equals(f.t.getBoundingBox().getCenter()))throw new Declined();
        f.sparks.add(x);
        return stock.getAsBoolean();
    }
    public static void explode(Object r,Vec3 p,double radius,float damage,Runnable stock){
        var f=LIVE.get(r);if(f==null){stock.run();return;}var n=AIR.get();
        if(n==null||n.f!=f||STRIKE.get()!=null||!current(f)||!room(f,p)||f.contact==null)throw new Declined();
        if(n.bomb){
            if(!n.fired||f.bombTried||radius!=3D||damage!=60F||!p.equals(f.contact))throw new Declined();
            f.bombTried=true;
        }else{
            if(!f.bombTried||f.sparkBursts>=f.sparks.size()||radius!=1.5D||damage!=25F
                ||!p.equals(f.t.getBoundingBox().getCenter())||f.w.getGameTime()-f.contactAt>SPARK_TICKS)throw new Declined();
            f.sparkBursts++;
        }
        STRIKE.set(new Strike(f,p,damage,radius));try{stock.run();}finally{STRIKE.remove();}
    }
    public static List<LivingEntity> blast(ServerLevel w,LivingEntity a,Vec3 center,double radius,float amount,DamageSource d,
                                            double force,Supplier<List<LivingEntity>> stock){
        var s=STRIKE.get();if(s==null)return stock.get();
        if(d!=s.f.r.aci$source())return stock.get();
        if(BLAST.get()!=null||w!=s.f.w||a!=s.f.a||!center.equals(s.c)||radius!=s.radius||amount!=s.amount
            ||force!=.35D||!current(s.f)||!source(s.f,d))throw new Declined();
        BLAST.set(s);
        try{return stock.get();}finally{BLAST.remove();}
    }
    public static <T extends LivingEntity> List<T> blastRoster(ServerLevel w,AABB box,DamageSource d,List<T> stock){
        var s=BLAST.get();if(s==null||d!=s.f.r.aci$source())return stock;
        var f=s.f;
        if(w!=f.w||!current(f)||!box.equals(new AABB(s.c,s.c).inflate(s.radius+2D))||!loaded(w,box))throw new Declined();
        return stock.stream().filter(t->t==f.t).limit(1).toList();
    }
    public static boolean terrain(Object cast){
        var f=LIVE.get(cast);return f==null; // Scope only our native impact; never modify another cast or terrain.
    }
    public static boolean reset(LivingEntity t,int ticks,DamageSource d){
        var s=BLAST.get();if(s==null||d!=s.f.r.aci$source())return true;
        if(t!=s.f.t||ticks!=0||s.reset||!current(s.f))return false;
        s.reset=true;s.oldTimer=t.invulnerableTime;return true;
    }
    public static boolean hurt(LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var s=BLAST.get();if(s==null||d!=s.f.r.aci$source())return stock.getAsBoolean();var f=s.f;
        if(!s.reset||s.consumed||t!=f.t||!source(f,d)||amount!=s.amount)return false;
        s.consumed=true;boolean hit=false;
        try{
            if(!current(f))return false;
            hit=ScopedNativePegasusContactFrame.external(t,d,f.a,amount,()->BLAST.get()==s&&current(f)&&source(f,d),stock);
            if(hit&&!f.observed){f.observed=true;Combat.projectileOutcome(f.a,f.t,ID,true);}
            return hit;
        }finally{
            if(!hit&&id(f.w,t)&&t.invulnerableTime==0)t.invulnerableTime=s.oldTimer;
        }
    }
    public static void nativePush(LivingEntity t,Vec3 c,double force,DamageSource d,Runnable stock){
        var s=BLAST.get();if(s==null||d!=s.f.r.aci$source()){stock.run();return;}
        if(PUSH.get()!=null||t!=s.f.t||!c.equals(s.c)||force!=.35D||!current(s.f))return;
        PUSH.set(s);try{stock.run();}finally{PUSH.remove();}
    }
    public static boolean push(LivingEntity t,double x,double y,double z){
        var s=PUSH.get();if(s==null)return true;var f=s.f;
        if(t!=f.t||s.pushed||!current(f)||!finite(new Vec3(x,y,z)))return false;
        var v=t.getDeltaMovement().add(x,y,z);var volume=t.getBoundingBox().expandTowards(v).inflate(1e-4);
        if(!finite(v)||!loaded(f.w,volume)||!f.w.getEntities(t,volume,e->e!=f.a&&e.isAlive()&&e.canBeCollidedWith()).isEmpty())return false;
        s.pushed=true;return true;
    }
    public static boolean mark(LivingEntity t,boolean b){
        var s=PUSH.get();if(s==null)return true;
        return t==s.f.t&&b&&s.pushed&&!s.marked&&current(s.f)&&(s.marked=true);
    }
    public static boolean blocked(DamageSource d){
        var s=BLAST.get();return s!=null&&s.f.r.aci$source()==d&&!ScopedNuclearProtection.clear(s.f.t);
    }
    private static void retire(Flight f){
        f.revoked=true;if(f.r!=null){LIVE.remove(f.r,f);ScopedChainReactionAccess.casts().removeIf(x->x==f.r);}
    }
    static void sweep(ServerTickEvent.Post e){
        for(var f:List.copyOf(LIVE.values()))if(f.w.getServer()==e.getServer()&&!current(f))retire(f);
        STARTED.entrySet().removeIf(x->{var f=x.getValue();if(f.w.getServer()!=e.getServer())return false;
            var b=SkillAPI.getSkillsFrom(f.a);
            if(b!=null&&b.getHeldSkills().stream().anyMatch(h->h==f.held))return false;
            f.revoked=true;return true;});
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:LIVE.values())if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:LIVE.values())if(e.getEntity()==f.a||e.getEntity()==f.t)f.revoked=true;
        STARTED.entrySet().removeIf(x->{var f=x.getValue();if(e.getEntity()!=f.a&&e.getEntity()!=f.t)return false;f.revoked=true;return true;});
    }
    static void stop(ServerStoppedEvent e){
        for(var f:List.copyOf(LIVE.values()))if(f.w.getServer()==e.getServer())retire(f);
        STARTED.entrySet().removeIf(x->x.getValue().w.getServer()==e.getServer());
    }
}

