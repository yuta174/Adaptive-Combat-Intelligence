package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.earth.steel.SteelMagic;
import com.github.hvnbael.trnightmare.ability.magic.shadow.ShadowMagic;
import com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareShadowDragonMagicConfig;
import com.github.hvnbael.trnightmare.entity.shadow.ShadowCloneEntity;
import dev.tensura.aci.mixin.ScopedShadowSacredGriefNativeState;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;

/** Unverified, private .250: actual four native puppets, native queue, original foe and complete merge only. */
public final class ScopedShadowSacredGrief {
    public static final double RAY=24D;
    private static final int CLONES=4, FIRST=12, STEP=8, MERGE=48, FINALE=56, LIFETIME=84;
    private static final double RING=2.6;
    private static final float PART=100F, FINAL=320F;
    private static final ThreadLocal<Lease> START=new ThreadLocal<>();
    private static final ThreadLocal<Spawn> PUPPET=new ThreadLocal<>();
    private static final ThreadLocal<Action> ACTION=new ThreadLocal<>();
    private static final ThreadLocal<Lease> MERGING=new ThreadLocal<>();
    private static final ThreadLocal<Action> HIT=new ThreadLocal<>();
    public interface Body {
        Lease aci$scope(); void aci$scope(Lease scope);
        ServerLevel aci$world(); ShadowDragonMagic.Cast aci$cast(); LivingEntity aci$foe();
        List<ShadowCloneEntity> aci$puppets(); long aci$start(); float aci$part(); float aci$final(); long aci$seed();
        int aci$struck(); boolean aci$merged();
    }
    public interface Puppet {
        Lease aci$grief(); void aci$grief(Lease scope);
        ShadowMagic.Hit aci$hit(); int aci$lifetime(); boolean aci$dissolved();
    }
    public static final class Lease {
        private final GrimoireBursts.Frame frame;
        private final ShadowDragonMagic.Cast cast;
        private final Vec3 start;
        private final List<Vec3> ring;
        private final long seed;
        private final List<ShadowCloneEntity> created=new ArrayList<>(CLONES);
        private Body body;
        private boolean admitted, merged, finalized, declined;
        private int completed;
        private Lease(GrimoireBursts.Frame f,ShadowDragonMagic.Cast c,List<Vec3> p,long seed){
            frame=f;cast=c;ring=p;start=f.foe.position();this.seed=seed;
        }
    }
    private static final class Spawn {
        private final Lease lease; private final ShadowMagic.Hit hit; private final Vec3 point;
        private ShadowCloneEntity entity; private boolean inserted;
        private Spawn(Lease l,ShadowMagic.Hit h,Vec3 p){lease=l;hit=h;point=p;}
    }
    private static final class Action {
        private final Lease l; private final ShadowCloneEntity clone; private final Vec3 to;
        private final float raw;
        private boolean moved, swung, invoked, pairEntered;
        private DamageSource element, magic;
        private Action(Lease l,ShadowCloneEntity c,Vec3 to,float raw){this.l=l;clone=c;this.to=to;this.raw=raw;}
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private ScopedShadowSacredGrief(){}

    static boolean config(){
        var q=NightmareShadowDragonMagicConfig.get().SacredGrief;
        return q!=null&&q.castTicks==40&&q.magiculeCost==75000D&&q.cooldown==60&&q.range==RAY&&q.clones==CLONES
            &&q.ringRadius==RING&&q.firstStrikeTicks==FIRST&&q.strikeIntervalTicks==STEP
            &&q.cloneDamage==PART&&q.masteredCloneDamage==150F&&q.finalDamage==FINAL&&q.masteredFinalDamage==480F
            &&q.finalKnockback==1.5D;
    }
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean dry(LivingEntity e){return !e.isPassenger()&&!e.isVehicle()&&!e.isInLiquid()&&!e.isInWaterOrBubble()&&!e.isInLava();}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static AABB cloneBox(Vec3 p){return new AABB(p.x-.31,p.y+.002,p.z-.31,p.x+.31,p.y+1.81,p.z+.31);}
    private static boolean clear(ServerLevel w,AABB b,Entity e){return clear(w,b,e,null);}
    private static boolean clear(ServerLevel w,AABB b,Entity e,Lease own){
        return loaded(w,b)&&!w.getBlockCollisions(e,b).iterator().hasNext()&&!w.containsAnyLiquid(b)
            &&w.getEntities(e,b,v->v instanceof LivingEntity living&&living.isAlive()&&!living.isSpectator()
                &&!(own!=null&&v instanceof ShadowCloneEntity peer&&exactPuppet(own,peer)&&own.created.contains(peer))).isEmpty();
    }
    private static boolean footing(ServerLevel w,Vec3 p,Entity ignore){return footing(w,p,ignore,null);}
    private static boolean footing(ServerLevel w,Vec3 p,Entity ignore,Lease own){
        if(!finite(p)||!loaded(w,new AABB(p,p).inflate(1,4.01,1)))return false;
        var floor=BlockPos.containing(p.add(0,-.005,0));
        return Math.abs(p.y-(floor.getY()+1D))<.002&&w.getBlockState(floor).isFaceSturdy(w,floor,Direction.UP)
            &&w.getFluidState(floor).isEmpty()&&clear(w,cloneBox(p),ignore,own);
    }
    private static boolean quiet(Mob a,Mob t){
        return dry(a)&&dry(t)&&!StockCastOwnership.blocksAci(t)&&!NativeOrigins.changing(t)&&Combat.ordinaryMovementMob(a)
            &&ShadowDragonMagic.enemy(a,t);
    }
    private static boolean vacant(ServerLevel w,Mob a,Mob t,Body mine){
        var queue=ScopedShadowSacredGriefNativeState.Queue.aci$griefs();
        if(mine==null&&queue.size()>=32)return false;
        for(Object r:queue){
            if(!(r instanceof Body b))return false;
            if(b!=mine&&(b.aci$cast().caster()==a||b.aci$world()==w&&b.aci$scope()!=null&&b.aci$foe()==t))return false;
        }
        return true;
    }
    private static Map<UUID,List<ShadowCloneEntity>> active(){return ScopedShadowSacredGriefNativeState.Active.aci$clones();}
    private static List<Vec3> ring(ServerLevel w,Mob a,Mob t){
        var center=t.position();var eye=a.getEyePosition();var heading=a.getLookAngle().normalize();
        if(!quiet(a,t)||!a.onGround()||!t.onGround()||!finite(center)||!finite(eye)||!finite(heading)
            ||a.distanceToSqr(t)<36||!loaded(w,new AABB(eye,eye.add(heading.scale(RAY))).inflate(2))
            ||!loaded(w,new AABB(center,center).inflate(8,6,8)))return List.of();
        Vec3 raw=a.position().subtract(center);var flat=new Vec3(raw.x,0,raw.z);
        if(flat.lengthSqr()<1.e-6)return List.of(); flat=flat.normalize();
        double angle=Math.atan2(flat.z,flat.x)+Math.PI/CLONES,radius=RING+(double)t.getBbWidth()*.5;
        var points=new ArrayList<Vec3>(CLONES);
        for(int i=0;i<CLONES;i++){
            double q=angle+(double)(6.2831855F*i/CLONES);
            var spot=SteelMagic.ground(w,center.add(Math.cos(q)*radius,0,Math.sin(q)*radius),2,4);
            if(!footing(w,spot,null)||Math.abs(spot.y-center.y)>.51||points.stream().anyMatch(p->p.distanceToSqr(spot)<1D))return List.of();
            points.add(spot);
        }
        return points;
    }
    static boolean opportunity(ServerLevel w,Mob a,Mob t){
        return active().get(a.getUUID())==null&&vacant(w,a,t,null)&&ring(w,a,t).size()==CLONES;
    }
    static boolean start(GrimoireBursts.Frame f,ShadowDragonMagic.Cast c,long seed,BooleanSupplier stock){
        if(START.get()!=null||!opportunity(f.world,f.actor,f.foe))return false;
        var points=ring(f.world,f.actor,f.foe);
        if(points.size()!=CLONES)return false;
        var l=new Lease(f,c,points,seed);
        boolean accepted=false;START.set(l);
        try{
            accepted=stock.getAsBoolean()&&l.admitted&&l.body==f.darkGrief&&fourLive(l);
            return accepted;
        }catch(Declined rejected){return false;}
        finally{
            START.remove();
            if(!accepted)abortLaunch(l);
        }
    }
    public static boolean ownsStart(ShadowDragonMagic.Cast c){
        var l=START.get();return l!=null&&l.cast==c;
    }
    private static boolean creating(Lease l){
        var f=l.frame;
        return START.get()==l&&!l.declined&&!l.admitted&&GrimoireBursts.darkGriefLaunching(f)
            &&quiet(f.actor,f.foe)&&f.foe.position().equals(l.start)&&vacant(f.world,f.actor,f.foe,null);
    }
    public static ShadowCloneEntity spawn(ShadowMagic.Hit h,Vec3 p,float y,int ticks,ShadowDragonMagic.Cast c,Supplier<ShadowCloneEntity> stock){
        var l=START.get();if(l==null||l.cast!=c)return stock.get();
        var f=l.frame;int k=l.created.size();
        if(!creating(l)||PUPPET.get()!=null||k>=CLONES||h.caster()!=f.actor||h.magic()!=f.skill.getSkill()||h.instance()!=f.skill
            ||h.scale()!=1F||h.mode()!=0||ticks!=LIFETIME||!Float.isFinite(y)||!finite(p)
            ||p.distanceToSqr(l.ring.get(k))>1.e-8||!footing(f.world,p,null))throw new Declined();
        var s=new Spawn(l,h,p);PUPPET.set(s);
        try{
            var e=stock.get();
            if(e==null||s.entity!=e||!s.inserted||!puppetAlive(l,e))throw new Declined();
            return e;
        }finally{PUPPET.remove();}
    }
    private static boolean exactPuppet(Lease l,ShadowCloneEntity c){
        return c instanceof Puppet p&&p.aci$grief()==l&&c.getClass()==ShadowCloneEntity.class
            &&c.level()==l.frame.world&&l.frame.actor.getUUID().equals(c.getOwnerUUID());
    }
    private static boolean puppetAlive(Lease l,ShadowCloneEntity e){
        var w=l.frame.world;var list=active().get(l.frame.actor.getUUID());
        return exactPuppet(l,e)&&e.isAlive()&&!e.isRemoved()&&!((Puppet)e).aci$dissolved()
            &&w.getEntity(e.getUUID())==e&&list!=null&&list.stream().anyMatch(c->c==e)
            &&e.isNoAi()&&e.isNoGravity()&&e.isInvulnerable()&&!e.shouldBeSaved()&&e.getTarget()==null&&dry(e)
            &&finite(e.position())&&e.position().distanceToSqr(l.start)<=64&&loaded(w,e.getBoundingBox());
    }
    public static boolean activeAdd(List<?> receiver,Object raw,ShadowMagic.Hit h,BooleanSupplier stock){
        var s=PUPPET.get();if(s==null||s.hit!=h)return stock.getAsBoolean();
        if(!(raw instanceof ShadowCloneEntity c))throw new Declined();
        var l=s.lease;var f=l.frame;
        if(!creating(l)||s.entity!=null||c.getClass()!=ShadowCloneEntity.class||!(c instanceof Puppet p)||p.aci$grief()!=null
            ||p.aci$hit()!=h||p.aci$lifetime()!=LIFETIME||c.level()!=f.world||!f.actor.getUUID().equals(c.getOwnerUUID())
            ||!c.isNoAi()||!c.isNoGravity()||!c.isInvulnerable()||c.shouldBeSaved()||c.getTarget()!=null
            ||!c.position().equals(s.point)||receiver!=active().get(f.actor.getUUID())
            ||receiver.size()!=l.created.size())throw new Declined();
        for(var prior:l.created)if(!puppetAlive(l,prior)||!receiver.contains(prior))throw new Declined();
        p.aci$grief(l);s.entity=c;l.created.add(c); // Record BEFORE stock list insertion or any join listener.
        if(!stock.getAsBoolean()||!receiver.contains(c))throw new Declined();
        return true;
    }
    public static boolean insert(ServerLevel w,Entity raw,ShadowMagic.Hit h,BooleanSupplier stock){
        var s=PUPPET.get();if(s==null||s.hit!=h)return stock.getAsBoolean();
        var l=s.lease;
        if(!creating(l)||s.inserted||raw!=s.entity||!(raw instanceof ShadowCloneEntity c)||!exactPuppet(l,c)
            ||w!=l.frame.world||w.getEntity(c.getUUID())!=null||!c.position().equals(s.point)
            ||!footing(w,s.point,null))throw new Declined();
        // Pinned provider discards this result and returns the object. Stop here before phantom FX/queue.
        if(!stock.getAsBoolean()||!puppetAlive(l,c)||!creating(l)||!c.position().equals(s.point))throw new Declined();
        s.inserted=true;return true;
    }
    private static boolean fourLive(Lease l){
        var list=active().get(l.frame.actor.getUUID());
        return l.created.size()==CLONES&&list!=null&&list.size()==CLONES&&l.created.stream().allMatch(e->puppetAlive(l,e));
    }
    public static boolean queue(List<?> receiver,Object raw,ServerLevel w,ShadowDragonMagic.Cast c,BooleanSupplier stock){
        var l=START.get();if(l==null||l.cast!=c)return stock.getAsBoolean();
        var f=l.frame;
        if(!creating(l)||!fourLive(l)||!(raw instanceof Body b)||w!=f.world||receiver!=ScopedShadowSacredGriefNativeState.Queue.aci$griefs()
            ||b.aci$scope()!=null||b.aci$world()!=w||b.aci$cast()!=c||b.aci$foe()!=f.foe||b.aci$part()!=PART||b.aci$final()!=FINAL
            ||b.aci$start()!=f.born||b.aci$seed()!=l.seed||b.aci$struck()!=0||b.aci$merged()
            ||b.aci$puppets().size()!=CLONES)throw new Declined();
        for(int i=0;i<CLONES;i++)if(b.aci$puppets().get(i)!=l.created.get(i))throw new Declined();
        l.body=b;b.aci$scope(l);
        if(!stock.getAsBoolean()||!receiver.contains(b))throw new Declined();
        l.admitted=true;f.darkGrief=b;return true;
    }
    private static void cleanup(Lease l){
        var w=l.frame.world;
        for(var e:l.created){
            if(!(e instanceof Puppet p)||p.aci$grief()!=l||!l.frame.actor.getUUID().equals(e.getOwnerUUID()))continue;
            if(exactPuppet(l,e)&&w.getEntity(e.getUUID())==e&&!e.isRemoved())e.discard();
            // A failed native insertion may have no level callback. Remove only the exact staged entity
            // from its own ACTIVE list; leave all stock clones alone, even if one appeared reentrantly.
            var key=l.frame.actor.getUUID();var list=active().get(key);
            if(list!=null){
                list.removeIf(x->x==e);
                if(list.isEmpty())active().remove(key,list);
            }
        }
    }
    private static void abortLaunch(Lease l){
        l.declined=true;
        if(l.body!=null)ScopedShadowSacredGriefNativeState.Queue.aci$griefs().removeIf(r->r==l.body);
        cleanup(l);
        if(l.frame.darkGrief==l.body)l.frame.darkGrief=null;
    }
    private static Lease marked(Object a){return a instanceof Body b?b.aci$scope():null;}
    private static long age(Lease l){return l.frame.world.getGameTime()-l.body.aci$start();}
    private static boolean live(Lease l){
        var f=l.frame;var t=f.foe;var b=l.body;var w=f.world;
        return !l.declined&&l.admitted&&!l.finalized&&b!=null&&b.aci$scope()==l&&age(l)>=0&&age(l)<=FINALE
            &&GrimoireBursts.darkGriefInFlight(f,b)&&quiet(f.actor,t)&&finite(t.position())
            &&t.position().distanceToSqr(l.start)<=16D&&loaded(w,new AABB(t.position(),t.position()).inflate(8,6,8))
            &&vacant(w,f.actor,t,b)
            &&(l.merged?b.aci$merged()&&nativeGone(l):fourLive(l));
    }
    private static boolean nativeGone(Lease l){
        var w=l.frame.world;var list=active().get(l.frame.actor.getUUID());
        return l.created.size()==CLONES&&l.created.stream().allMatch(c->exactPuppet(l,c)&&c.isRemoved()
            &&((Puppet)c).aci$dissolved()&&w.getEntity(c.getUUID())!=c&&(list==null||list.stream().noneMatch(x->x==c)));
    }
    public static void prune(MinecraftServer server){
        if(!server.isSameThread())return;
        // Remove before discard callbacks. Once revoked, no other remaining puppet or finale may hit.
        var queue=ScopedShadowSacredGriefNativeState.Queue.aci$griefs();
        var removed=new ArrayList<Lease>();
        queue.removeIf(r->{var l=marked(r);if(l==null||l.frame.world.getServer()!=server||live(l))return false;
            l.declined=true;removed.add(l);return true;});
        removed.forEach(ScopedShadowSacredGrief::cleanup);
    }
    static void stopped(MinecraftServer server){
        var gone=new ArrayList<Lease>();
        ScopedShadowSacredGriefNativeState.Queue.aci$griefs().removeIf(r->{var l=marked(r);
            if(l==null||l.frame.world.getServer()!=server)return false;
            l.declined=true;gone.add(l);return true;});
        gone.forEach(ScopedShadowSacredGrief::cleanup);
    }
    private static Vec3 strikePoint(Lease l,ShadowCloneEntity clone){
        var t=l.frame.foe.position();var delta=clone.position().subtract(t);
        var p=t.subtract(delta.x,0,delta.z);
        if(!finite(p)||p.distanceToSqr(t)>25||!loaded(l.frame.world,new AABB(p,p).inflate(1,4.01,1)))return null;
        var out=SteelMagic.ground(l.frame.world,p,2,4);
        return footing(l.frame.world,out,clone,l)&&Math.abs(out.y-t.y)<.51?out:null;
    }
    public static void strike(Object raw,int i,Runnable stock){
        var l=marked(raw);if(l==null){stock.run();return;}
        if(ACTION.get()!=null||!live(l)||l.merged||i<0||i>=CLONES||i!=l.completed||l.body.aci$struck()!=i||age(l)!=FIRST+STEP*i){
            l.declined=true;return;
        }
        var clone=l.created.get(i);var p=strikePoint(l,clone);
        if(p==null||!puppetAlive(l,clone)){l.declined=true;return;}
        var a=new Action(l,clone,p,PART);ACTION.set(a);
        try{stock.run();}
        finally{
            ACTION.remove();
            if(a.invoked&&a.pairEntered&&a.moved&&a.swung&&!l.declined)l.completed++;
            else l.declined=true;
        }
    }
    public static boolean phaseClone(Object raw,ShadowCloneEntity e){
        var l=marked(raw);if(l==null)return true;
        var a=ACTION.get();return a!=null&&a.l==l&&e==a.clone&&live(l)&&a.moved&&puppetAlive(l,e);
    }
    public static void move(Object raw,ShadowCloneEntity e,double x,double y,double z,Runnable stock){
        var l=marked(raw);if(l==null){stock.run();return;}
        var a=ACTION.get();var p=new Vec3(x,y,z);
        if(a==null||a.l!=l||a.clone!=e||a.moved||!live(l)||!puppetAlive(l,e)
            ||!a.to.equals(p)||!footing(l.frame.world,p,e,l)){l.declined=true;return;}
        stock.run();
        if(e.position().equals(p)&&live(l))a.moved=true;
        else l.declined=true;
    }
    public static void swing(Object raw,ShadowCloneEntity e,Runnable stock){
        var l=marked(raw);if(l==null){stock.run();return;}
        if(!phaseClone(raw,e)){l.declined=true;return;}
        stock.run();
        if(phaseClone(raw,e))ACTION.get().swung=true;
    }
    public static void merge(Object raw,Runnable stock){
        var l=marked(raw);if(l==null){stock.run();return;}
        if(ACTION.get()!=null||!live(l)||l.merged||l.completed!=CLONES||l.body.aci$struck()!=CLONES||age(l)!=MERGE){
            l.declined=true;return;
        }
        MERGING.set(l);
        try{stock.run();}finally{MERGING.remove();}
        if(nativeGone(l))l.merged=true;
        else l.declined=true;
    }
    public static boolean mergePuppet(Object raw,ShadowCloneEntity e){
        var l=marked(raw);
        return l==null||MERGING.get()==l&&age(l)==MERGE&&l.completed==CLONES&&l.created.contains(e)
            &&GrimoireBursts.darkGriefInFlight(l.frame,l.body)&&puppetAlive(l,e);
    }
    static boolean running(Body body){var l=marked(body);return l!=null&&live(l);}
    public static void finale(Object raw,Runnable stock){
        var l=marked(raw);if(l==null){stock.run();return;}
        if(ACTION.get()!=null||!live(l)||!l.merged||l.completed!=CLONES||age(l)!=FINALE){l.declined=true;return;}
        var a=new Action(l,null,null,FINAL);ACTION.set(a);
        try{stock.run();}
        finally{ACTION.remove();l.finalized=true;}
    }
    private static boolean offense(Action a,Entity victim){
        return a!=null&&ACTION.get()==a&&victim==a.l.frame.foe&&live(a.l)
            &&(a.clone==null?a.l.merged&&age(a.l)==FINALE:a.moved&&a.swung&&puppetAlive(a.l,a.clone));
    }
    public static boolean hit(Object raw,ShadowDragonMagic.Cast c,LivingEntity t,float part,boolean reset,BooleanSupplier stock){
        var l=marked(raw);if(l==null)return stock.getAsBoolean();
        var a=ACTION.get();
        if(a==null||a.l!=l||c!=l.cast||a.raw!=part||!reset||a.invoked||HIT.get()!=null||!offense(a,t))return false;
        a.invoked=true;HIT.set(a);
        try{return stock.getAsBoolean();}finally{HIT.remove();}
    }
    public static boolean nativeReset(ShadowDragonMagic.Cast c,LivingEntity t,int ticks){
        var a=HIT.get();
        return a==null||a.l.cast!=c||ticks==0&&offense(a,t);
    }
    public static boolean push(Object raw,LivingEntity t,Vec3 v,double force){
        var l=marked(raw);if(l==null)return true;
        var a=ACTION.get();
        if(a==null||a.l!=l||a.clone!=null||!a.pairEntered||!offense(a,t)
            ||force!=1.5D||!finite(v)||v.horizontalDistanceSqr()>1.00001||Math.abs(v.y)>1.e-6)return false;
        return clear(l.frame.world,t.getBoundingBox().expandTowards(v.scale(1.5)).expandTowards(0,.3,0).deflate(.002),t);
    }
    private static boolean source(Action a,DamageSource d){
        var f=a.l.frame;
        return d!=null&&d.getEntity()==f.actor&&d.getDirectEntity()==f.actor&&d instanceof TensuraDamageSource s
            &&s.tensura$getAbilityInstance()==f.skill&&s.tensura$getAbilityMode()==0;
    }
    public static boolean pair(Entity t,DamageSource el,float ep,DamageSource mg,float mp,BooleanSupplier stock){
        var a=HIT.get();if(a==null||!source(a,el)&&!source(a,mg))return stock.getAsBoolean();
        if(a.pairEntered||!offense(a,t)||!source(a,el)||!source(a,mg)||!el.is(TensuraDamageTypes.DARKNESS_ELEMENTAL)
            ||!mg.is(TensuraDamageTypes.MAGIC_GENERIC)||ep!=a.raw*.3F||mp!=a.raw-ep)return false;
        a.element=el;a.magic=mg;a.pairEntered=true;
        try{return stock.getAsBoolean();}finally{a.element=null;a.magic=null;}
    }
    public static boolean damageWrite(Entity t,DamageSource d){
        var a=HIT.get();return a==null||d!=a.element&&d!=a.magic||offense(a,t);
    }
    public static boolean iframe(Entity t,int time,DamageSource el,DamageSource mg){
        var a=HIT.get();
        return a==null||a.element==null||a.element!=el||a.magic!=mg||(time==0||time==20)&&offense(a,t);
    }
}
