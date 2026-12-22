package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.dualdragon.DualDragon;
import com.github.hvnbael.trnightmare.ability.magic.wind.skydragon.SkyDragonMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSkyDragonMagicConfig;
import dev.tensura.aci.mixin.ScopedSkyDrillQueue;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

public final class ScopedSkyDrill {
    public interface Body extends GrimoireBursts.SkyStrikeRecord {
        Vec3 aci$drillCenter();
        Map<Integer,?> aci$drillLifted();
        Map<Integer,?> aci$drillDealt();
        State aci$drillState();
        void aci$drillState(State state);
    }
    public interface Spin {LivingEntity aci$drillVictim();}
    public static final class State {
        private final Body body;
        private long moved=Long.MIN_VALUE;
        private boolean released;
        private State(Body body){this.body=body;}
    }
    private static final class Fall {
        final Body body;
        final Map<Object,Object> nativeSlice=new HashMap<>();
        boolean offered;
        Fall(Body body){this.body=body;}
    }
    private static boolean admitted;
    private static final ThreadLocal<Fall> INSTALLING=new ThreadLocal<>();
    private static final Map<LivingEntity,Fall> FALLS=new IdentityHashMap<>();
    private static final double RADIUS=10, LIFT=7;
    private static final int DURATION=40, NO_FALL=60;
    public static final String PKG="com.github.hvnbael.trnightmare.ability.magic.wind.skydragon.";
    static final String ID="sky_drill";

    static boolean config(){
        var q=NightmareSkyDragonMagicConfig.get().SkyDrill;
        return q!=null&&q.castTicks==40&&q.magiculeCost==78000&&q.cooldown==60&&q.range==32
            &&q.radius==RADIUS&&q.liftHeight==LIFT&&q.durationTicks==DURATION&&q.pulseTicks==5
            &&q.totalDamage==750f&&q.noFallTicks==NO_FALL;
    }
    static boolean quiet(Mob a) {
        return !SkyDragonMagic.forced(a)&&Arrays.stream(DualDragon.Mode.values()).noneMatch(m->DualDragon.isActive(a,m));
    }
    private static boolean loaded(ServerLevel w,AABB b) {
        return b.minY>w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean position(Vec3 p) {return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean dry(LivingEntity t) {return !t.isInLiquid()&&!t.isInWaterOrBubble()&&!t.isInLava()&&!t.isPassenger()&&!t.isVehicle();}
    private static boolean nativeFloor(ServerLevel w,Vec3 p) {
        if(!position(p)||!loaded(w,new AABB(p,p).inflate(1,2,1)))return false;
        var step=BlockPos.containing(p.x,p.y-.01,p.z);
        var block=w.getBlockState(step);
        return Math.abs(step.getY()+1-p.y)<.005&&(block.is(Blocks.STONE)||block.is(Blocks.DIRT)
            ||block.is(Blocks.GRASS_BLOCK)||block.is(Blocks.DEEPSLATE)||block.is(Blocks.COBBLESTONE));
    }
    private static boolean quietFootprint(ServerLevel w,LivingEntity t,Vec3 p,double lift){
        var area=new AABB(p.x-3,p.y+.001,p.z-3,p.x+3,p.y+lift+2.25,p.z+3);
        if(!nativeFloor(w,p)||!loaded(w,area)||!w.getEntities(t,area,e->e instanceof LivingEntity&&e.isAlive()).isEmpty())return false;
        for(var x:BlockPos.betweenClosed(BlockPos.containing(area.minX,area.minY,area.minZ),
                                         BlockPos.containing(area.maxX,area.maxY,area.maxZ))){
            if(!w.getBlockState(x).isAir())return false;
        }
        return true;
    }
    private static boolean free(Body mine,ServerLevel w,LivingEntity a,Vec3 p){
        for(Object raw:ScopedSkyDrillQueue.aci$drills()){
            if(!(raw instanceof Body b))return false;
            if(b==mine||b.aci$skyWorld()!=w)continue;
            if(b.aci$skyStriker().caster()==a||!position(b.aci$drillCenter())
                ||b.aci$drillCenter().distanceToSqr(p)<24*24)return false;
        }
        return true;
    }
    static boolean opportunity(ServerLevel w,Mob a,Mob t){
        var p=t.position();
        var ray=new AABB(a.getEyePosition(),t.getEyePosition()).inflate(2);
        if(!config()||!quiet(a)||!a.onGround()||!t.onGround()||!dry(a)||!dry(t)
            ||a.distanceToSqr(t)<36||Math.abs(a.getY()-t.getY())>1.25||!loaded(w,ray)
            ||!loaded(w,new AABB(p,p).inflate(12,16,12))||!DragonSlayerKit.carriable(t)
            ||(FALLS.containsKey(t)||FALLS.size()>=32)||!free(null,w,a,p))return false;
        return nativeFloor(w,p);
    }
    static boolean aim(Mob a,Mob t){
        if(!(a.level() instanceof ServerLevel w))return false;
        var eye=a.getEyePosition();var direction=a.getLookAngle().normalize();
        return position(direction)&&direction.lengthSqr()>.99&&loaded(w,new AABB(eye,eye.add(direction.scale(32))).inflate(2))
            &&DragonSlayerKit.lookTarget(a,32)==t;
    }
    static boolean airReady(ServerLevel w,LivingEntity t){return quietFootprint(w,t,t.position(),LIFT);}
    static boolean exactBody(Body b,GrimoireBursts.Frame f,DragonSlayerKit.Striker s,ServerLevel w){
        var p=b.aci$drillCenter();
        return w==f.world&&b.aci$skyWorld()==w&&b.aci$skyStriker()==s&&b.aci$skyStart()==f.born
            &&b.aci$skyStrike()==null&&b.aci$drillState()==null&&b.aci$drillDealt().isEmpty()&&b.aci$drillLifted().isEmpty()
            &&position(p)&&p.distanceToSqr(f.foe.position())<.0001
            &&opportunity(w,f.actor,f.foe)&&airReady(w,f.foe);
    }
    static void mark(Body b){b.aci$drillState(new State(b));admitted=true;}
    static boolean released(Body b){return b.aci$drillState()!=null&&b.aci$drillState().released;}
    static boolean physical(Body b,GrimoireBursts.Frame f){
        var p=b.aci$drillCenter();
        var t=f.foe;
        return b.aci$drillState()!=null&&b.aci$drillState().body==b&&position(p)&&dry(t)&&quiet(f.actor)
            &&loaded(f.world,new AABB(p,p).inflate(12,16,12))&&p.distanceToSqr(t.position())<=11*11
            &&horizontal(p,t.position())<=4*4&&t.getY()>=p.y-.5&&t.getY()<=p.y+10
            &&b.aci$drillDealt().keySet().stream().allMatch(i->i==t.getId())
            &&(b.aci$drillLifted().isEmpty()||spin(b,t))
            &&free(b,f.world,f.actor,p);
    }
    private static double horizontal(Vec3 a,Vec3 b){double x=a.x-b.x,z=a.z-b.z;return x*x+z*z;}
    private static long age(Body b){return b.aci$skyWorld().getGameTime()-b.aci$skyStart();}
    private static boolean spin(Body b,LivingEntity t){
        return b.aci$drillLifted().size()==1&&b.aci$drillLifted().get(t.getId()) instanceof Spin s&&s.aci$drillVictim()==t;
    }
    private static Body marked(Object r){return r instanceof Body b&&b.aci$skyStrike()!=null?b:null;}
    public static void prune(MinecraftServer server){
        if(!server.isSameThread())return;
        ScopedSkyDrillQueue.aci$drills().removeIf(r->{
            var b=marked(r);
            if(b==null||b.aci$skyWorld().getServer()!=server)return false;
            if(age(b)>=0&&age(b)<=DURATION&&GrimoireBursts.drillLive(b))return false;
            revokeFall(b);return true; // Never ask native removal to fling under revoked authority.
        });
    }
    public static <T extends Entity> List<T> targets(Object r,ServerLevel w,Class<T> type,Supplier<List<T>> stock) {
        var b=marked(r);if(b==null)return stock.get();
        var f=b.aci$skyStrike();
        return w==f.world&&type==LivingEntity.class&&age(b)<DURATION&&GrimoireBursts.drillLive(b)
            ?stock.get().stream().filter(t->t==f.foe).toList():List.of();
    }
    public static boolean pulse(Object r,DragonSlayerKit.Striker c,LivingEntity t,float raw,BooleanSupplier stock){
        var b=marked(r);if(b==null)return stock.getAsBoolean();
        return raw==93.75f&&age(b)>=0&&age(b)<DURATION&&age(b)%5==0&&spin(b,t)&&wrote(b,t,false)
            &&GrimoireBursts.drillPulse(b,c,t,stock);
    }
    private static boolean stage(Body b,LivingEntity t,boolean terminal){
        var f=b.aci$skyStrike();
        return t==f.foe&&spin(b,t)&&GrimoireBursts.drillLive(b)&&DragonSlayerKit.carriable(t)
            &&(terminal?age(b)==DURATION:age(b)>=0&&age(b)<DURATION)&&!b.aci$drillState().released;
    }
    private static boolean wrote(Body b,LivingEntity t,boolean terminal){
        return stage(b,t,terminal)&&b.aci$drillState().moved==b.aci$skyWorld().getGameTime();
    }
    public static boolean mayMark(Object r,LivingEntity t,boolean terminal){
        var b=marked(r);return b==null||wrote(b,t,terminal);
    }
    public static void move(Object r,LivingEntity t,Vec3 v,boolean terminal,Runnable stock){
        var b=marked(r);if(b==null){stock.run();return;}
        var state=b.aci$drillState();
        if(!stage(b,t,terminal)||state.moved==b.aci$skyWorld().getGameTime()||!FALLS.containsKey(t)&&FALLS.size()>=32||!position(v)
            ||(terminal?v.y!=-.2||v.horizontalDistanceSqr()>.0900001:v.lengthSqr()>4.000001))return;
        var w=b.aci$skyWorld();
        var box=t.getBoundingBox().expandTowards(v).deflate(.0005);
        if(!loaded(w,box)||!w.noCollision(t,box)
            ||!w.getEntities(t,box.inflate(.15),e->e instanceof LivingEntity&&e.isAlive()).isEmpty())return;
        for(var p:BlockPos.betweenClosed(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ)))
            if(!w.getBlockState(p).isAir())return;
        stock.run();
        if(t.getDeltaMovement().equals(v)&&stage(b,t,terminal))state.moved=w.getGameTime();
    }
    public static void endMotion(Object r){
        var b=marked(r);
        if(b==null)return;
        if(age(b)==DURATION&&GrimoireBursts.drillLive(b))b.aci$drillState().released=true;
        else revokeFall(b);
    }

    // The native noFall helper's exact Map.merge runs with a per-owner map for ACI writes.
    // Stock global NO_FALL stays untouched. The native fallProtected query reads the max
    // only for this exact server/world/entity/cast: foreign merges are neither shadowed nor undone.
    public static void noFall(Object r,LivingEntity t,int ticks,boolean terminal,Runnable stock){
        var b=marked(r);if(b==null){stock.run();return;}
        if(ticks!=NO_FALL||!wrote(b,t,terminal)||INSTALLING.get()!=null)return;
        var fall=FALLS.get(t);
        if(fall==null)fall=new Fall(b);
        if(fall.body!=b)return;
        fall.offered=false;INSTALLING.set(fall);
        try{
            stock.run();
            if(fall.offered&&Long.valueOf(b.aci$skyWorld().getGameTime()+NO_FALL).equals(fall.nativeSlice.get(t.getUUID())))
                FALLS.put(t,fall);
        }finally{INSTALLING.remove();}
    }
    public static Object mergeFall(Map<?,?> map,Object key,Object value,Object fn,
                                 BiFunction<Map<?,?>,Object,Object> stock,LivingEntity t,int ticks){
        var fall=INSTALLING.get();
        if(fall==null||fall.body.aci$skyStrike().foe!=t)return stock.apply(map,fn);
        var b=fall.body;
        if(fall.offered||ticks!=NO_FALL||!t.getUUID().equals(key)||!Long.valueOf(b.aci$skyWorld().getGameTime()+NO_FALL).equals(value)
            ||!GrimoireBursts.drillLive(b)) return null;
        fall.offered=true;
        return stock.apply(fall.nativeSlice,fn);
    }
    public static boolean nativeFallReset(LivingEntity target,float distance){
        var f=INSTALLING.get();
        return f==null||f.body.aci$skyStrike().foe!=target
            ||f.offered&&distance==0f&&GrimoireBursts.drillLive(f.body);
    }
    private static boolean fallLive(LivingEntity t,Fall fall){
        var b=fall.body;var w=b.aci$skyWorld();var until=fall.nativeSlice.get(t.getUUID());
        return w.getServer().isSameThread()&&until instanceof Long time&&time>=w.getGameTime()&&b.aci$skyStrike().foe==t
            &&t.level()==w&&dry(t)&&position(b.aci$drillCenter())
            &&horizontal(b.aci$drillCenter(),t.position())<=36
            &&t.getY()>=b.aci$drillCenter().y-3&&t.getY()<=b.aci$drillCenter().y+10
            &&GrimoireBursts.drillFallAuthority(b);
    }
    public static Object fallRead(LivingEntity t,Object key,Supplier<Object> stock){
        Object nativeValue=stock.get();
        var fall=FALLS.get(t);
        if(fall==null||!t.getUUID().equals(key))return nativeValue;
        if(!fallLive(t,fall)){FALLS.remove(t,fall);return nativeValue;}
        // The pinned event is the sole reader. Native fallProtected checks, but does not
        // consume, its deadline; retain the legitimate scoped grace until native expiry.
        long our=(Long)fall.nativeSlice.get(key);
        return nativeValue instanceof Long old&&old>=our?nativeValue:Long.valueOf(our);
    }
    private static void revokeFall(Body b){FALLS.entrySet().removeIf(e->e.getValue().body==b);}
    static void changed(Entity e,Entity next,boolean left) {
        FALLS.entrySet().removeIf(x->{var f=x.getValue().body.aci$skyStrike();
            return e.level()==f.world&&(e==f.actor&&(left||next!=f.foe)||e==f.foe&&(left||next!=f.actor));});
    }
    static void tick(MinecraftServer server){FALLS.entrySet().removeIf(x->x.getValue().body.aci$skyWorld().getServer()==server&&!fallLive(x.getKey(),x.getValue()));}
    static void stopped(MinecraftServer server){
        FALLS.entrySet().removeIf(x->x.getValue().body.aci$skyWorld().getServer()==server);
        if(admitted)ScopedSkyDrillQueue.aci$drills().removeIf(r->{var b=marked(r);return b!=null&&b.aci$skyWorld().getServer()==server;});
    }
    private ScopedSkyDrill(){}
}
