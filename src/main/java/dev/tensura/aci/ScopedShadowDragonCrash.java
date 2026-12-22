package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareShadowDragonMagicConfig;
import dev.tensura.aci.mixin.ScopedShadowDragonCrashQueue;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;

/** Exact native Crash queue: owned caster moves; only the originally aimed NPC may take the native split hit. */
public final class ScopedShadowDragonCrash {
    public static final int LEAP=14;
    public static final double RAY=20;
    private static final int LIMIT=32;
    private static final IdentityHashMap<Mob,Lease> FALLS=new IdentityHashMap<>();
    private static final ThreadLocal<Lease> LAND=new ThreadLocal<>();
    private static final ThreadLocal<Pair> HIT=new ThreadLocal<>();
    public interface Body {
        Lease aci$scope(); void aci$scope(Lease scope);
        ServerLevel aci$world(); ShadowDragonMagic.Cast aci$cast(); LivingEntity aci$foe();
        Vec3 aci$from(); Vec3 aci$end(); long aci$start(); float aci$damage(); float aci$splash();
    }
    public static final class Lease {
        private final GrimoireBursts.Frame frame;
        private final Body body;
        private final Vec3 originalFoe;
        private final Map<UUID,Long> nativeFall=new HashMap<>();
        private long moved=Long.MIN_VALUE;
        private boolean started, landing, stopped, landed, struck;
        private Vec3 impact;
        private Lease(GrimoireBursts.Frame frame,Body body){
            this.frame=frame;this.body=body;this.originalFoe=body.aci$end();
        }
    }
    private static final class Pair {
        final Lease lease; DamageSource element,magic;
        Pair(Lease l){lease=l;}
    }
    private ScopedShadowDragonCrash(){}

    static boolean config(){
        var q=NightmareShadowDragonMagicConfig.get().ShadowDragonCrash;
        return q!=null&&q.castTicks==10&&q.magiculeCost==15000D&&q.cooldown==12&&q.range==RAY
            &&q.leapTicks==LEAP&&q.leapHeight==4&&q.damage==230f&&q.masteredDamage==345f
            &&q.splashRadius==3&&q.splashDamage==80f&&q.masteredSplashDamage==120f&&q.knockback==1;
    }
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean dry(LivingEntity e){
        return !e.isPassenger()&&!e.isVehicle()&&!e.isInLiquid()&&!e.isInWaterOrBubble()&&!e.isInLava();
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean clear(ServerLevel w,Mob a,Mob t,AABB bounds){
        return loaded(w,bounds)&&!w.getBlockCollisions(a,bounds).iterator().hasNext()
            &&w.getEntities(a,bounds,e->e instanceof LivingEntity l&&l!=t&&l.isAlive()&&!l.isSpectator()).isEmpty()
            &&!w.containsAnyLiquid(bounds);
    }
    private static boolean floor(ServerLevel w,Vec3 p){
        var at=BlockPos.containing(p.add(0,-.01,0));
        return Math.abs(at.getY()+1-p.y)<.01&&w.getBlockState(at).isFaceSturdy(w,at,Direction.UP)
            &&w.getFluidState(at).isEmpty();
    }
    private static long age(Body b){return b.aci$world().getGameTime()-b.aci$start();}
    private static Lease marked(Object raw){return raw instanceof Body b?b.aci$scope():null;}
    private static boolean vacant(Body mine,ServerLevel w,Mob a,Mob t){
        for(var raw:ScopedShadowDragonCrashQueue.aci$crashes()){
            if(!(raw instanceof Body b))return false;
            if(b==mine)continue;
            if(b.aci$cast().caster()==a||b.aci$world()==w&&b.aci$foe()==t&&b.aci$scope()!=null)return false;
        }
        return true;
    }
    static boolean opportunity(ServerLevel w,Mob a,Mob t){
        var p=a.position();var q=t.position();var ray=a.getLookAngle().normalize();var eye=a.getEyePosition();
        if(!a.onGround()||!t.onGround()||!dry(a)||!dry(t)||a.isNoAi()||StockCastOwnership.blocksAci(t)
            ||NativeOrigins.changing(t)||!Combat.ordinaryMovementMob(a)||!ShadowDragonMagic.enemy(a,t)
            ||!finite(p)||!finite(q)||!finite(ray)||!finite(eye)||Math.abs(p.y-q.y)>.25
            ||a.distanceToSqr(t)<25D||a.distanceToSqr(t)>196D
            ||FALLS.containsKey(a)||FALLS.size()>=LIMIT||!vacant(null,w,a,t)||ShadowDragonMagic.noFall(a)
            ||!loaded(w,new AABB(eye,eye.add(ray.scale(RAY))).inflate(1.5))
            ||!loaded(w,new AABB(p,q).inflate(5,7,5))||!floor(w,p)||!floor(w,q))return false;
        // Check the whole open corridor before charging; then check each actual native motion again.
        var corridor=a.getBoundingBox().expandTowards(q.subtract(p)).expandTowards(0,4,0).deflate(.003);
        return clear(w,a,t,corridor);
    }
    private static boolean active(Lease l){
        var f=l.frame;var b=l.body;var end=b.aci$end();var start=b.aci$from();
        var w=f.world;var p=f.actor.position();var q=f.foe.position();
        return age(b)>=0&&age(b)<=LEAP&&l.started&&!l.landed&&b.aci$scope()==l&&b.aci$world()==w
            &&b.aci$foe()==f.foe&&GrimoireBursts.darkCrashInFlight(f,b)
            &&dry(f.actor)&&dry(f.foe)&&!StockCastOwnership.blocksAci(f.foe)&&!NativeOrigins.changing(f.foe)
            &&Combat.ordinaryMovementMob(f.actor)&&ShadowDragonMagic.enemy(f.actor,f.foe)
            &&finite(p)&&finite(q)&&finite(end)&&finite(start)&&q.distanceToSqr(l.originalFoe)<=16
            &&p.distanceToSqr(start)<=400&&Math.abs(p.y-start.y)<=6&&loaded(w,new AABB(p,q).inflate(5,6,5))
            &&vacant(b,w,f.actor,f.foe);
    }
    static boolean attach(GrimoireBursts.Frame f,Body b,ShadowDragonMagic.Cast c,BooleanSupplier stock){
        if(b.aci$scope()!=null||f.darkCrash!=null||b.aci$world()!=f.world||b.aci$cast()!=c||b.aci$foe()!=f.foe
            ||b.aci$start()!=f.born||!f.actor.position().equals(b.aci$from())||!f.foe.position().equals(b.aci$end())
            ||b.aci$damage()!=230f||b.aci$splash()!=80f)return false;
        var l=new Lease(f,b);b.aci$scope(l);
        if(!stock.getAsBoolean()){
            b.aci$scope(null);return false;
        }
        f.darkCrash=b;
        return true;
    }
    static boolean started(Body b){return b!=null&&b.aci$scope()!=null&&b.aci$scope().started;}
    static boolean busy(Mob a){
        var l=FALLS.get(a);return l!=null&&active(l);
    }
    public static void prune(MinecraftServer s){
        if(!s.isSameThread())return;
        ScopedShadowDragonCrashQueue.aci$crashes().removeIf(raw->{
            var l=marked(raw);
            if(l==null||l.body.aci$world().getServer()!=s||active(l))return false;
            FALLS.remove(l.frame.actor,l);
            return true;
        });
    }
    static void tick(MinecraftServer s){
        FALLS.entrySet().removeIf(e->e.getValue().body.aci$world().getServer()==s&&!fallLive(e.getValue(),e.getKey()));
    }
    static void stopped(MinecraftServer s){
        FALLS.entrySet().removeIf(e->e.getValue().body.aci$world().getServer()==s);
        ScopedShadowDragonCrashQueue.aci$crashes().removeIf(raw->{var l=marked(raw);return l!=null&&l.body.aci$world().getServer()==s;});
    }
    private static boolean fallLive(Lease l,LivingEntity a){
        var f=l.frame;var t=l.nativeFall.get(a.getUUID());var w=f.world;
        if(!w.getServer().isSameThread()||f.actor!=a||a.level()!=w||w.getEntity(a.getUUID())!=a||!a.isAlive()
            ||!dry(a)||t==null||t<w.getGameTime()||!GrimoireBursts.darkCrashFallEnabled(f)
            ||!finite(a.position())||!loaded(w,a.getBoundingBox()))return false;
        if(!l.landed)return (age(l.body)<=1||l.landing||l.moved!=Long.MIN_VALUE)&&active(l);
        // A landed Crash has no effects left, only the native 30t caster grace.
        return l.impact!=null&&Math.abs(a.getY()-l.impact.y)<=6&&a.position().distanceToSqr(l.impact)<=64;
    }
    public static boolean ownFall(LivingEntity a){
        var l=FALLS.get(a);return l!=null&&fallLive(l,a);
    }
    public static Object fallWrite(Body body,Object key,Object deadline,boolean terminal,
                                   Function<Map<?,?>,Object> put){
        var l=body.aci$scope();var f=l.frame;var a=f.actor;
        long expected=terminal?f.world.getGameTime()+30L:f.born+LEAP+40L;
        if(!a.getUUID().equals(key)||!Long.valueOf(expected).equals(deadline))return null;
        if(terminal?LAND.get()!=l||!l.landing||!l.stopped||l.impact==null||!active(l)
            :l.started||FALLS.containsKey(a)||FALLS.size()>=LIMIT)return null;
        var old=put.apply(l.nativeFall);
        if(Long.valueOf(expected).equals(l.nativeFall.get(key))){
            l.started=true;
            if(terminal)l.landed=true;
            FALLS.put(a,l);
        }
        return old;
    }
    public static boolean updateEnd(Object raw,Vec3 p){
        var l=marked(raw);if(l==null)return true;
        return active(l)&&l.frame.foe.position().equals(p)&&p.distanceToSqr(l.originalFoe)<=16;
    }
    private static boolean motionTime(Lease l){
        long n=age(l.body);var a=l.frame.actor;
        return n+1<LEAP&&(n<LEAP/2||a.position().distanceTo(l.body.aci$end())>=1.3+(double)l.frame.foe.getBbWidth()*.5);
    }
    public static void move(Object raw,LivingEntity who,Vec3 vector,boolean terminal,Runnable stock){
        var l=marked(raw);if(l==null){stock.run();return;}
        var f=l.frame;
        if(who!=f.actor||!active(l)||!finite(vector))return;
        if(terminal){
            if(LAND.get()!=l||!l.landing||l.stopped||!vector.equals(Vec3.ZERO))return;
            stock.run();
            if(who.getDeltaMovement().equals(vector)&&active(l))l.stopped=true;
            return;
        }
        long now=f.world.getGameTime();
        if(!motionTime(l)||l.moved==now||!l.body.aci$end().equals(f.foe.position())||vector.lengthSqr()>9.000001)return;
        double step=Math.min(1D,(age(l.body)+1D)/LEAP);
        var aim=l.body.aci$from().lerp(l.body.aci$end(),step).add(0,4D*4D*step*(1D-step),0);
        var expected=aim.subtract(who.position());
        if(expected.length()>3D)expected=expected.normalize().scale(3D);
        if(vector.distanceToSqr(expected)>1.e-10||!clear(f.world,f.actor,f.foe,who.getBoundingBox().expandTowards(vector).deflate(.002))){
            f.revoked=true;return;
        }
        stock.run();
        if(who.getDeltaMovement().equals(vector)&&active(l))l.moved=now;
        else f.revoked=true;
    }
    public static boolean mark(Object raw,LivingEntity a,boolean terminal){
        var l=marked(raw);return l==null||a==l.frame.actor&&active(l)
            &&(terminal?LAND.get()==l&&l.stopped:l.moved==l.frame.world.getGameTime());
    }
    public static void land(Object raw,Runnable stock){
        var l=marked(raw);if(l==null){stock.run();return;}
        var f=l.frame;var a=f.actor;var end=l.body.aci$end();
        if(LAND.get()!=null||!active(l)||motionTime(l)||!end.equals(f.foe.position())
            ||l.moved==Long.MIN_VALUE||f.world.getGameTime()-l.moved>1
            ||a.position().distanceToSqr(l.body.aci$from())<.25||!floor(f.world,end)){
            FALLS.remove(a,l);return;
        }
        var p=a.position();
        var center=p.distanceTo(end)<=4D?end:p;
        if(!loaded(f.world,new AABB(center,center).inflate(5,5,5))){FALLS.remove(a,l);return;}
        l.impact=center;l.landing=true;LAND.set(l);
        try{stock.run();}
        finally{
            LAND.remove();l.landing=false;
            if(!l.landed)FALLS.remove(a,l);
        }
    }
    public static boolean direct(Object raw,ShadowDragonMagic.Cast c,LivingEntity victim,float amount,boolean reset,BooleanSupplier stock){
        var l=marked(raw);if(l==null)return stock.getAsBoolean();
        var f=l.frame;
        if(LAND.get()!=l||!l.landed||!l.stopped||!l.landing||l.struck||HIT.get()!=null
            ||c!=l.body.aci$cast()||victim!=f.foe||amount!=230f||reset||!GrimoireBursts.darkCrashInFlight(f,l.body)
            ||l.impact==null||victim.position().distanceTo(l.impact)>4D+(double)victim.getBbWidth()*.5)return false;
        l.struck=true;HIT.set(new Pair(l));
        try{return stock.getAsBoolean();}finally{HIT.remove();}
    }
    private static boolean source(Lease l,DamageSource d){
        return d!=null&&d.getEntity()==l.frame.actor&&d.getDirectEntity()==l.frame.actor&&d instanceof TensuraDamageSource t
            &&t.tensura$getAbilityInstance()==l.frame.skill&&t.tensura$getAbilityMode()==0;
    }
    private static boolean damageAuthority(Lease l,Entity target){
        return LAND.get()==l&&l.landed&&l.landing&&l.struck&&target==l.frame.foe
            &&l.impact!=null&&target.position().distanceTo(l.impact)<=4D+(double)target.getBbWidth()*.5
            &&GrimoireBursts.darkCrashInFlight(l.frame,l.body)&&dry(l.frame.actor)&&dry(l.frame.foe);
    }
    public static boolean damagePair(Entity t,DamageSource element,float ed,DamageSource magic,float md,BooleanSupplier stock){
        var h=HIT.get();if(h==null)return stock.getAsBoolean();
        if(!source(h.lease,element)&&!source(h.lease,magic))return stock.getAsBoolean();
        if(!damageAuthority(h.lease,t)||h.element!=null||!source(h.lease,element)||!source(h.lease,magic)
            ||!element.is(TensuraDamageTypes.DARKNESS_ELEMENTAL)||!magic.is(TensuraDamageTypes.MAGIC_GENERIC)
            ||ed!=230F*.3F||md!=230F-ed)return false;
        h.element=element;h.magic=magic;
        try{return stock.getAsBoolean();}finally{h.element=null;h.magic=null;}
    }
    public static boolean damageWrite(Entity t,DamageSource d){
        var h=HIT.get();return h==null||d!=h.element&&d!=h.magic||damageAuthority(h.lease,t);
    }
    public static boolean iframe(Entity t,int ticks,DamageSource first,DamageSource second){
        var h=HIT.get();return h==null||h.element==null||first!=h.element||second!=h.magic
            ||(ticks==0||ticks==20)&&damageAuthority(h.lease,t);
    }
}
