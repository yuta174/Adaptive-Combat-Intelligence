package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.data.TensuraBlockTags;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Two native Void Magic releases; only Gate's self movement and an original-foe Rift admitted. */
public enum ScopedVoidRoutes implements AciApi.Adapter {
    GATE("void_gate","VoidGateMagic",1,1500,3,5),
    RIFT("void_rift","VoidRiftMagic",40,3000,8,19);
    public static final String PREFIX="com.github.hvnbael.trnightmare.ability.magic.voidmagic.";
    public static final String RIFT_BODY="com.github.hvnbael.trnightmare.entity.voidserpent.VoidRiftEntity";
    public interface InputHook {}
    public interface SkillHook {}
    public interface RiftHook {
        UUID aci$voidOwner();
        float aci$voidDamage();
        double aci$voidScatter();
        double aci$voidRadius();
        int aci$voidLife();
    }
    private final ResourceLocation id;
    private final String implementation;
    private final int ticks,cooldown;
    private final double cost,range;
    ScopedVoidRoutes(String n,String className,int ticks,double cost,int cd,double range){
        id=ResourceLocation.fromNamespaceAndPath("trnightmare",n);
        implementation=className;this.ticks=ticks;this.cost=cost;cooldown=cd;this.range=range;
    }
    private static final double NATIVE_RANGE=24D, RADIUS=1.8D*(double).9F;
    private static final int LIFE=160;
    private static final double[] LIFTS={0,1,-1,2};
    private static final ThreadLocal<Input> ACTIVE=new ThreadLocal<>();
    private static final Map<Entity,Lease> BODIES=Collections.synchronizedMap(new WeakHashMap<>());
    private static final class Pin{
        static final boolean EXACT=OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private record Plan(Vec3 start,Vec3 heading,BlockHitResult hit,Vec3 landing){}
    private static final class Input{
        final ScopedVoidRoutes r;final Mob a,t;final ManasSkillInstance i;final TickingSkill h;final int key;
        final ServerLevel w;final long tick;final Plan plan;final Vec3 riftGround;
        Entity body;boolean entered,attempted,paid,moved,revoked;
        Input(ScopedVoidRoutes r,Mob a,Mob t,ManasSkillInstance i,TickingSkill h,int key,Plan p){
            this.r=r;this.a=a;this.t=t;this.i=i;this.h=h;this.key=key;w=(ServerLevel)a.level();tick=w.getGameTime();plan=p;
            riftGround=r==RIFT?ground(w,t.position()):null;
        }
        boolean live(){
            var book=SkillAPI.getSkillsFrom(a);var slots=TensuraStorages.getAbilityFrom(a);
            return !revoked&&w.getGameTime()==tick&&r.live(a,t,i,true)&&book!=null&&h.getDuration()==r.ticks
                &&h.matches(i.getSkill(),0,key)&&book.getHeldSkills().stream().anyMatch(old->old==h)
                &&slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),0);
        }
    }
    private static final class Lease{
        final WeakReference<Mob> a,t;
        final WeakReference<ManasSkillInstance> i;
        final ServerLevel w;
        final Vec3 p;
        final long until;
        boolean ready,revoked;
        Lease(Input f,Vec3 p){a=new WeakReference<>(f.a);t=new WeakReference<>(f.t);i=new WeakReference<>(f.i);
            w=f.w;this.p=p;until=f.tick+LIFE;}
    }
    static ScopedVoidRoutes adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic||!Settings.scopedVoidRoutes||Settings.legacyNativeAdapters
            ||!Pin.EXACT||i==null||i.getModes()!=1||!(i.getSkill() instanceof InputHook)||!(i.getSkill() instanceof SkillHook))return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&i.getSkill().getClass().getName().equals(PREFIX+r.implementation))return r;
        return null;
    }
    private boolean shape(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof Magic m)||m.getMagiculeCost(a,i,0)!=cost||m.getAuraCost(a,i,0)!=0D
            ||m.getCastingTime(i,a)!=ticks)return false;
        try{
            var getter=m.getClass().getDeclaredMethod("c");
            if(!getter.trySetAccessible())return false;
            var x=getter.invoke(null);if(x==null)return false;var c=x.getClass();
            return c.getField("cooldown").getInt(x)==cooldown&&c.getField("range").getDouble(x)==NATIVE_RANGE
                &&c.getField("castTime").getInt(x)*20==(this==GATE?0:ticks)
                &&(this==GATE?c.getField("rangeMastered").getDouble(x)==40D
                    :c.getField("damage").getFloat(x)==30F&&c.getField("duration").getInt(x)*20==LIFE
                        &&c.getField("scatter").getDouble(x)==10D);
        }catch(ReflectiveOperationException|RuntimeException e){return false;}
    }
    private boolean live(Mob a,Mob t,ManasSkillInstance i,boolean fresh){
        if(adapter(i)!=this||a==null||t==null||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.getTarget()!=t||t.getTarget()!=a||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()||a.isSleeping()
            ||a.isUsingItem()||a.isShiftKeyDown()||t.isPassenger()||t.isVehicle()||t.isInvulnerable()||!t.isPickable()
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.isMastered(a)
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!shape(a,i))return false;
        if(fresh&&(!a.hasLineOfSight(t)||a.distanceToSqr(t)>range*range))return false;
        if(fresh&&this==GATE&&(!a.onGround()||a.getLastHurtByMob()!=t||a.getHealth()<=a.getMaxHealth()*.20F
            ||a.getHealth()>a.getMaxHealth()*.55F||SkillUtils.shouldCancelTeleportation(a)))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(id).orElse(null)==i;
    }
    private boolean budget(Mob a){
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())&&Double.isFinite(max)&&max>0
            &&x.getMagicule()>=cost+Math.max(1D,max*.1D);
    }
    private static boolean loaded(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)
        &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static boolean floor(ServerLevel w,LivingEntity a,Vec3 p){
        var dst=a.getDimensions(a.getPose()).makeBoundingBox(p);var feet=BlockPos.containing(p.add(0,.005,0));var soil=feet.below();
        return loaded(w,dst.inflate(.18D,1D,.18D))&&Math.abs(p.y-feet.getY())<.13D
            &&w.getFluidState(feet).isEmpty()&&w.getFluidState(soil).isEmpty()
            &&!w.getBlockState(feet).is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)
            &&!w.getBlockState(soil).is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)
            &&w.getBlockState(soil).isFaceSturdy(w,soil,Direction.UP)&&w.noCollision(a,dst)
            &&!w.containsAnyLiquid(dst)&&w.getEntitiesOfClass(LivingEntity.class,dst.inflate(.18D),v->v!=a&&v.isAlive()).isEmpty();
    }
    private static boolean retreat(ServerLevel w,Mob a,Mob t,Vec3 p){
        Vec3 delta=p.subtract(a.position());double d=delta.length();Vec3 away=a.position().subtract(t.position()).multiply(1,0,1).normalize();
        return Double.isFinite(d)&&d>=4D&&d<=24.1D&&Math.abs(delta.y)<=.13D
            &&delta.multiply(1,0,1).normalize().dot(away)>.96D&&p.distanceTo(t.position())>=a.distanceTo(t)+3D
            &&floor(w,a,p);
    }
    private static Plan gate(Mob a,Mob t){
        var w=(ServerLevel)a.level();var eye=a.getEyePosition();var facing=a.getLookAngle();
        if(!loaded(w,new AABB(eye,eye.add(facing.scale(NATIVE_RANGE))).inflate(1.5D,3D,1.5D)))return null;
        var h=w.clip(new ClipContext(eye,eye.add(facing.scale(NATIVE_RANGE)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a));
        var end=(h.getType()==HitResult.Type.MISS?eye.add(facing.scale(NATIVE_RANGE))
            :h.getLocation().subtract(facing.scale(.8D))).subtract(0D,a.getEyeHeight(),0D);
        for(int n=0;n<6;n++)for(double lift:LIFTS){
            var to=end.subtract(facing.scale(n*.8D)).add(0D,lift,0D);
            if(retreat(w,a,t,to))return new Plan(a.position(),facing,h,to);
        }
        return null;
    }
    private static Vec3 ground(ServerLevel w,Vec3 p){
        if(!loaded(w,new AABB(p.add(-1,-24,-1),p.add(1,2,1))))return null;
        var pos=BlockPos.containing(p.add(0,.5D,0)).mutable();
        for(int n=0;n<24;n++,pos.move(Direction.DOWN)){
            if(pos.getY()<w.getMinBuildHeight())return null;
            var bs=w.getBlockState(pos);
            if(!bs.getCollisionShape(w,pos).isEmpty()){
                if(!bs.isFaceSturdy(w,pos,Direction.UP)||!w.getFluidState(pos).isEmpty())return null;
                return new Vec3(p.x,(pos.getY()+1D)+.05D,p.z);
            }
        }
        return null;
    }
    private static AABB aroundRift(Vec3 p){
        return new AABB(p.x-RADIUS,p.y-.5D,p.z-RADIUS,p.x+RADIUS,p.y+2D,p.z+RADIUS);
    }
    static boolean supported(Mob a,ManasSkillInstance i){var r=adapter(i);return r!=null&&r.candidate(a,i);}
    boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!live(a,t,i,true)||!budget(a)||!i.canActivateSkill(a,0)||i.onCoolDown(0)
            ||!(i instanceof ScopedHeroHakiInput.BoundInstance stored)||stored.aci$heroCooldowns().isEmpty())return false;
        return this==GATE||riftReady(a,t);
    }
    private static boolean riftReady(Mob a,Mob t){
        if(!t.onGround())return false;
        var w=(ServerLevel)a.level();var p=ground(w,t.position());
        synchronized(BODIES){if(BODIES.values().stream().anyMatch(l->!l.revoked&&l.a.get()==a))return false;}
        return p!=null&&Math.abs(p.y-t.getY())<=.2D&&aroundRift(p).intersects(t.getBoundingBox())
            &&loaded(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(2D))
            &&loaded(w,t.getBoundingBox().inflate(12D,2D,12D));
    }
    @Override public AciApi.Role role(){return this==GATE?AciApi.Role.CONTROL:AciApi.Role.DAMAGE;}
    @Override public boolean defensive(){return this==GATE;}
    @Override public int mode(){return 0;}
    @Override public double priority(){return this==GATE?95:72;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return ticks;}
    @Override public double range(Mob a,ManasSkillInstance i){return range;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean release(ScopedVoidRoutes r,Mob a,LivingEntity original,ManasSkillInstance i,TickingSkill h,int key,Runnable stock){
        if(ACTIVE.get()!=null||!(original instanceof Mob t)||t!=a.getTarget()||h.getDuration()!=r.ticks||!r.candidate(a,i))return false;
        Plan p=null;
        if(r==GATE){
            var away=a.position().subtract(t.position()).multiply(1,0,1).normalize();if(away.lengthSqr()<.99D)return false;
            a.lookAt(Anchor.EYES,a.getEyePosition().add(away.scale(24D)));a.setYHeadRot(a.getYRot());
            p=gate(a,t);if(p==null)return false;
        }else{
            a.lookAt(Anchor.EYES,t.getEyePosition());a.setYHeadRot(a.getYRot());
        }
        var f=new Input(r,a,t,i,h,key,p);if(!f.live())return false;
        ACTIVE.set(f);
        try{
            stock.run();
            if(!f.paid||!f.entered||f.revoked||i.getCoolDown(0)!=r.cooldown)return false;
            if(r==GATE)return f.moved;
            var lease=BODIES.get(f.body);
            if(lease==null||f.body.isRemoved()||f.w.getEntity(f.body.getUUID())!=f.body)return false;
            lease.ready=true;return true;
        }catch(Decline denied){return false;}
        finally{
            ACTIVE.remove();var l=f.body==null?null:BODIES.get(f.body);
            if(l!=null&&!l.ready)retire(f.body,l);
        }
    }
    private static Input frame(Entity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    public static boolean begin(LivingEntity a,ManasSkillInstance i,int age,int k,int m){
        var f=frame(a);if(f==null)return true;
        return !f.entered&&f.i==i&&f.key==k&&m==0&&age==f.r.ticks&&f.live()&&(f.entered=true);
    }
    public static boolean charge(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.entered||f.attempted||f.i!=i||m!=0||!f.live()||!f.r.budget(f.a)
            ||(f.r==GATE?!sameGate(f):!riftReady(f.a,f.t)))return true;
        var x=TensuraStorages.getExistenceFrom(a);if(x==null)return true;
        double mp=x.getMagicule(),ap=x.getAura();f.attempted=true;
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==x&&Math.abs(mp-x.getMagicule()-f.r.cost)<1e-5&&x.getAura()==ap;
        return !f.paid||!f.live();
    }
    private static boolean sameGate(Input f){
        var plan=gate(f.a,f.t);
        return f.plan!=null&&plan!=null&&f.plan.start.equals(plan.start)&&f.plan.heading.equals(plan.heading)
            &&f.plan.landing.equals(plan.landing)&&f.plan.hit.getBlockPos().equals(plan.hit.getBlockPos())
            &&f.plan.hit.getLocation().equals(plan.hit.getLocation())&&f.plan.hit.getType()==plan.hit.getType();
    }
    public static boolean gateBox(ServerLevel w,Entity a,AABB box,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        return f.r==GATE&&f.paid&&f.live()&&w==f.w&&f.plan!=null
            &&f.a.getDimensions(f.a.getPose()).makeBoundingBox(f.plan.landing).equals(box)&&stock.getAsBoolean();
    }
    public static void gateMove(LivingEntity a,double x,double y,double z,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        var p=new Vec3(x,y,z);
        if(f.r!=GATE||!f.paid||f.moved||!f.live()||!p.equals(f.plan.landing)||!sameGate(f))throw new Decline();
        stock.run();f.moved=a.level()==f.w&&f.w.getEntity(a.getUUID())==a&&a.position().distanceToSqr(p)<1e-6D;
        if(!f.moved)throw new Decline();
    }
    public static Vec3 riftAim(LivingEntity a,double n,Supplier<Vec3> stock){
        var f=frame(a);if(f==null)return stock.get();
        if(f.r!=RIFT||!f.paid||!f.live()||n!=NATIVE_RANGE||f.riftGround==null)throw new Decline();
        var aim=stock.get();if(!f.t.position().equals(aim)||!f.live())throw new Decline();
        return aim;
    }
    public static boolean placeRift(ServerLevel w,Entity body,Vec3 pos,LivingEntity a,float n,int life,double scatter,float size,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(f.r!=RIFT||!f.paid||!f.live()||w!=f.w||f.body!=null||f.riftGround==null||!f.riftGround.equals(pos)
            ||!body.position().equals(pos)||!RIFT_BODY.equals(body.getClass().getName())||!(body instanceof RiftHook b)
            ||!a.getUUID().equals(b.aci$voidOwner())||n!=30F||life!=LIFE||scatter!=10D||size!=.9F
            ||b.aci$voidDamage()!=n||b.aci$voidLife()!=life||b.aci$voidScatter()!=scatter||b.aci$voidRadius()!=RADIUS)return false;
        var l=new Lease(f,pos);f.body=body;BODIES.put(body,l);
        if(!stock.getAsBoolean()){retire(body,l);return false;}
        return true;
    }
    private static boolean valid(Entity body,Lease l){
        var a=l.a.get();var t=l.t.get();var i=l.i.get();
        return !l.revoked&&l.ready&&body.level()==l.w&&!body.isRemoved()&&l.w.getGameTime()<l.until
            &&l.w.getEntity(body.getUUID())==body&&body.position().equals(l.p)&&body instanceof RiftHook b&&a!=null&&t!=null&&i!=null
            &&a.getUUID().equals(b.aci$voidOwner())&&b.aci$voidLife()==LIFE&&b.aci$voidRadius()==RADIUS&&b.aci$voidDamage()==30F
            &&b.aci$voidScatter()==10D&&a.distanceToSqr(t)<=32D*32D&&RIFT.live(a,t,i,false)
            &&loaded(l.w,t.getBoundingBox().inflate(12D,2D,12D));
    }
    private static void retire(Entity body,Lease l){l.revoked=true;if(!body.isRemoved())body.discard();}
    public static boolean tick(Entity body){
        var l=BODIES.get(body);if(l==null)return true;
        if(valid(body,l))return true;retire(body,l);return false;
    }
    public static List<Entity> roster(Entity body,ServerLevel w,AABB b,Predicate<? super Entity> p,Function<Predicate<? super Entity>,List<Entity>> stock){
        var l=BODIES.get(body);if(l==null)return stock.apply(p);
        var t=l.t.get();if(w!=l.w||!aroundRift(l.p).equals(b)||t==null||!valid(body,l))return List.of();
        var result=stock.apply(e->e==t&&p.test(e));return result.size()==1&&result.getFirst()==t&&valid(body,l)?result:List.of();
    }
    public static boolean effect(Entity body,LivingEntity t){var l=BODIES.get(body);return l==null||l.t.get()==t&&valid(body,l);}
    public static boolean damage(Entity body,LivingEntity t,DamageSource s,float n,BooleanSupplier stock){
        var l=BODIES.get(body);if(l==null)return stock.getAsBoolean();
        return effect(body,t)&&n==30F&&s.getEntity()==l.a.get()&&s.is(TensuraDamageTypes.SPACE_ELEMENTAL)&&stock.getAsBoolean();
    }
    public static boolean scatter(Entity body,LivingEntity t,double x,double y,double z,BooleanSupplier stock){
        var l=BODIES.get(body);if(l==null)return stock.getAsBoolean();
        var p=new Vec3(x,y,z);
        return effect(body,t)&&!SkillUtils.shouldCancelTeleportation(t)&&p.distanceToSqr(t.position())<=200D
            &&Math.abs(p.y-t.getY())<=10D&&floor(l.w,t,p)&&stock.getAsBoolean();
    }
    public static boolean noSave(Entity e){return e instanceof RiftHook&&BODIES.containsKey(e);}
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||e.getEntity().level().isClientSide())return;
        var f=ACTIVE.get();if(f!=null&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))f.revoked=true;
        synchronized(BODIES){for(var l:BODIES.values()){
            var a=l.a.get();var t=l.t.get();if(e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a)l.revoked=true;
        }}
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        synchronized(BODIES){BODIES.entrySet().removeIf(p->p.getValue().w.getServer()==e.getServer());}
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel().isClientSide())return;
        synchronized(BODIES){for(var l:BODIES.values())if(l.a.get()==e.getEntity()||l.t.get()==e.getEntity())l.revoked=true;}
    }
}
