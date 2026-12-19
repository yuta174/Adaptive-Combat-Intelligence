package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Function;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Genuine prequalified NPC Human Soul; Patience Blue Attack only, without the Endure movement mode. */
public final class ScopedSoulPatience {
    public interface ScopedSkill {}
    public interface ScopedBlast {}
    private static final String P="com.github.hvnbael.trnightmare.";
    private static final String SKILL=P+"ability.skill.intrinsic.humansoul.PatienceSoulSkill";
    private static final String SHOT=P+"entity.humansoul.PatienceBlastEntity";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:soul_patience");
    private static final int MODE=1,TTL=80;
    private static final double MP=200, REACH=12;
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.DAMAGE,MODE,64,false,false,
        (actor,i)->REACH,(actor,i,r)->Combat.currentHostile(actor),
        (a,t,i)->t==Combat.currentHostile(a)&&candidate(a,i),t->null,true);
    private record Abi(Method config,Method moving,Method radius,Field owner,Field instance,Field mode,Field damage,Field lifetime){}
    private static final class Native {
        static final Abi ABI=bind();
        private static Abi bind(){
            try{
                if(!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()
                    ||!NightmareDiscovery.hasDigest("trnightmare",ScopedHumanSoulOwnership.PROVIDER))return null;
                Class<?> k=type(SKILL),p=type(SHOT);
                return new Abi(method(k,"cfg"),method(type(P+"util.SoulMovementTracker"),"isMoving",Entity.class),method(p,"getRadius"),
                    field(p,"owner"),field(p,"instance"),field(p,"mode"),field(p,"damage"),field(p,"lifetime"));
            }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unavailable){return null;}
        }
        private static Class<?> type(String s)throws ReflectiveOperationException{return Class.forName(s,false,ScopedSoulPatience.class.getClassLoader());}
        private static Field field(Class<?> c,String n)throws ReflectiveOperationException{
            var f=c.getDeclaredField(n);if(!f.trySetAccessible())throw new IllegalAccessException(n);return f;
        }
        private static Method method(Class<?> c,String n,Class<?>... args)throws ReflectiveOperationException{
            var m=c.getDeclaredMethod(n,args);if(!m.trySetAccessible())throw new IllegalAccessException(n);return m;
        }
    }
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final int key;boolean entered,attempted,paid;Entity body;
        Frame(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;}
    }
    private static final class Lease {
        final WeakReference<Mob> a,t;
        final WeakReference<ManasSkillInstance> i;
        final WeakReference<Entity> e;
        final ServerLevel w;final long born;
        boolean committed,revoked,struck;
        Lease(Frame f,Entity e){a=new WeakReference<>(f.a);t=new WeakReference<>(f.t);
            i=new WeakReference<>(f.i);this.e=new WeakReference<>(e);w=(ServerLevel)f.a.level();born=w.getGameTime();}
    }
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final ThreadLocal<Frame> PRESS=new ThreadLocal<>();
    private static final ThreadLocal<Lease> TICK=new ThreadLocal<>();
    private static final Map<Entity,Lease> SHOTS=new WeakHashMap<>();
    private static final Map<Mob,WeakReference<Lease>> ACTIVE=new WeakHashMap<>();
    private static final Map<Mob,Long> BACKOFF=new WeakHashMap<>();

    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.scopedSoulPatience&&Settings.verifiedDefaults&&Settings.nightmaresMagic
            &&!Settings.legacyNativeAdapters&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==2
            &&i.getSkill() instanceof ScopedSkill&&i.getSkill() instanceof TensuraSkill s
            &&SKILL.equals(s.getClass().getName())&&"soul_patience.blue_attack".equals(s.getModeId(i,MODE))&&Native.ABI!=null;
    }
    private static boolean shape(){
        try {
            var c=Native.ABI.config.invoke(null);var k=c.getClass();
            return k.getField("blastMagiculeCost").getDouble(c)==MP&&k.getField("blastDamage").getFloat(c)==200f
                &&k.getField("blastRadius").getFloat(c)==1.75f&&k.getField("blastSpeed").getDouble(c)==.45D
                &&k.getField("blastLifetimeTicks").getInt(c)==80&&k.getField("blastCooldownSeconds").getInt(c)==3;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    static boolean nativePermission(Mob a,ManasSkillInstance i){return matches(i)&&ScopedHumanSoulOwnership.genuine(a,i,ID);}
    private static boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(a==null||t==null||!nativePermission(a,i)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.isRemoved()||t.isRemoved()||a.getTarget()!=t||t.getTarget()!=a||a.distanceToSqr(t)>REACH*REACH
            ||!a.hasLineOfSight(t)||!a.canAttack(t)||t.isInvulnerable()||t.isNoAi()||t.isBaby()
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||i.isToggled()||AddonPressLanes.opponent(a,i)!=t)return false;
        // This precondition must precede any provider canInteractSkill call: invalid Human Souls may be revoked.
        return i.canInteractSkill(a);
    }
    private static boolean reserve(Mob a,ManasSkillInstance i){
        var x=TensuraStorages.getExistenceFrom(a);
        if(!(i.getSkill() instanceof TensuraSkill s)||s.getMagiculeCost(a,i,MODE)!=MP||s.getAuraCost(a,i,MODE)!=0
            ||x==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double cap=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())&&Double.isFinite(cap)&&cap>0
            &&x.getMagicule()>=MP+Math.max(1,cap*.10);
    }
    private static Lease active(Mob a){var r=ACTIVE.get(a);return r==null?null:r.get();}
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&a.distanceToSqr(t)>=9D&&t.getDeltaMovement().lengthSqr()>1.e-4
            &&live(a,t,i)&&active(a)==null&&a.level().getGameTime()>=BACKOFF.getOrDefault(a,0L)&&shape()
            &&!i.onCoolDown(MODE)&&i.canActivateSkill(a,MODE)&&reserve(a,i);
    }
    private static boolean inSlot(Mob a,ManasSkillInstance i,int key){
        var b=TensuraStorages.getAbilityFrom(a);return b!=null&&b.isAbilityInActivePreset(key,i.getSkill(),MODE);
    }
    private static boolean moving(Mob t){
        try{return Boolean.TRUE.equals(Native.ABI.moving.invoke(null,t));}
        catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        if(PRESS.get()!=null||t!=a.getTarget()||!(t instanceof Mob foe)||!candidate(a,i)||!aimed(a,foe)||!moving(foe)||!inSlot(a,i,key))return false;
        var f=new Frame(a,foe,i,key);PRESS.set(f);
        boolean ok=false;
        try{
            if(!original.getAsBoolean()||!f.entered||!f.paid||f.body==null)return false;
            var l=SHOTS.get(f.body);
            if(l==null||i.getCoolDown(MODE)!=3||!live(a,foe,i)||!inSlot(a,i,key))return false;
            l.committed=true;ok=true;return true;
        }catch(Decline veto){return false;}
        finally{if(!ok&&f.body!=null)stop(SHOTS.get(f.body));PRESS.remove();}
    }
    public static boolean enter(ManasSkillInstance i,LivingEntity a,int key,int mode){
        var f=PRESS.get();
        if(f==null||f.a!=a){
            if(a instanceof Mob m&&m.level() instanceof ServerLevel w&&w.getServer().isSameThread()){var l=active(m);if(l!=null)stop(l);}
            return true; // independently native/manual input has priority over an ACI child
        }
        if(f.entered||f.i!=i||key!=f.key||mode!=MODE||!live(f.a,f.t,i)||!inSlot(f.a,i,key))return false;
        f.entered=true;return true;
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=PRESS.get();
        if(f==null||a!=f.a)return original.getAsBoolean();
        if(f.i!=i||mode!=MODE||!f.entered||f.attempted||!live(f.a,f.t,i)||!inSlot(f.a,i,f.key)
            ||!reserve(f.a,i)||!moving(f.t)||!aimed(f.a,f.t))return true;
        f.attempted=true;BACKOFF.put(f.a,a.level().getGameTime()+120);
        var d=TensuraStorages.getExistenceFrom(a);double before=d.getMagicule(),ap=d.getAura();
        if(original.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==d&&Math.abs(before-d.getMagicule()-MP)<1.e-5&&d.getAura()==ap;
        return !f.paid||!live(f.a,f.t,i);
    }
    private static boolean matched(Entity e,Mob a,ManasSkillInstance i,Level w){
        if(!(e instanceof ScopedBlast)||!SHOT.equals(e.getClass().getName())||e.level()!=w)return false;
        try {
            var m=Native.ABI;
            return m.owner.get(e)==a&&m.instance.get(e)==i&&m.mode.getInt(e)==MODE&&m.damage.getFloat(e)==200f
                &&m.lifetime.getInt(e)==80&&m.radius.invoke(e) instanceof Float f&&f==1.75f;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private static Vec3 nativeOrigin(Mob a){
        return a.getEyePosition().add(a.getLookAngle().normalize().scale(2.25D)).add(0,-.2D,0);
    }
    private static boolean aimed(Mob a,Mob t){
        if(!(a.level() instanceof ServerLevel w))return false;
        var eye=a.getEyePosition();var from=nativeOrigin(a);var foe=t.getBoundingBox().getCenter();
        return finite(eye)&&finite(from)&&finite(foe)&&a.getLookAngle().normalize().dot(foe.subtract(eye).normalize())>.90D
            &&loaded(w,eye,foe,2D)&&w.clip(new ClipContext(eye,from,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()==HitResult.Type.MISS;
    }
    private static boolean loaded(ServerLevel w,Vec3 from,Vec3 to,double margin){
        if(!finite(from)||!finite(to)||from.distanceToSqr(to)>32D*32D||!w.getWorldBorder().isWithinBounds(new AABB(from,to).inflate(margin)))return false;
        int x0=BlockPos.containing(Math.min(from.x,to.x)-margin,0,0).getX()>>4, x1=BlockPos.containing(Math.max(from.x,to.x)+margin,0,0).getX()>>4;
        int z0=BlockPos.containing(0,0,Math.min(from.z,to.z)-margin).getZ()>>4, z1=BlockPos.containing(0,0,Math.max(from.z,to.z)+margin).getZ()>>4;
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)if(!w.hasChunkAt(new BlockPos(x<<4,w.getMinBuildHeight(),z<<4)))return false;
        return true;
    }
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    public static boolean insert(Level w,Entity e,BooleanSupplier original){
        var f=PRESS.get();
        if(f==null)return original.getAsBoolean();
        try{if(Native.ABI.owner.get(e)!=f.a)return original.getAsBoolean();}
        catch(ReflectiveOperationException|RuntimeException unavailable){throw new Decline();}
        if(!f.entered||!f.paid||f.body!=null||!matched(e,f.a,f.i,w)||!live(f.a,f.t,f.i)||!inSlot(f.a,f.i,f.key)
            ||!aimed(f.a,f.t)||e.position().distanceToSqr(nativeOrigin(f.a))>1.e-10
            ||e.getDeltaMovement().distanceToSqr(f.a.getLookAngle().normalize().scale(.45D))>1.e-10
            ||!loaded((ServerLevel)w,e.position(),e.position().add(e.getDeltaMovement().scale(4)),7))throw new Decline();
        var l=new Lease(f,e);f.body=e;SHOTS.put(e,l);ACTIVE.put(f.a,new WeakReference<>(l));
        if(!original.getAsBoolean()||e.isRemoved()||l.w.getEntity(e.getUUID())!=e||!live(f.a,f.t,f.i)){stop(l);throw new Decline();}
        return true;
    }
    private static boolean valid(Lease l,Entity e){
        if(l==null||!l.committed||l.revoked||l.struck||l.e.get()!=e||e.isRemoved()
            ||l.w.getGameTime()<l.born||l.w.getGameTime()-l.born>=TTL||l.w.getEntity(e.getUUID())!=e)return false;
        var a=l.a.get();var t=l.t.get();var i=l.i.get();
        return a!=null&&active(a)==l&&live(a,t,i)&&matched(e,a,i,l.w)
            &&loaded(l.w,e.position(),e.position().add(e.getDeltaMovement().scale(4)),7);
    }
    private static void stop(Lease l){
        if(l==null)return;l.revoked=true;
        var a=l.a.get();if(a!=null&&active(a)==l)ACTIVE.remove(a);
        // The tagged projectile is discarded at its next provider tick, not in a foreign iterator.
    }
    public static void tick(Entity e,Runnable original){
        if(e.level().isClientSide()){original.run();return;}
        var l=SHOTS.get(e);if(l==null){original.run();return;}
        if(TICK.get()!=null||!valid(l,e)){stop(l);e.discard();return;}
        TICK.set(l);
        try{original.run();}
        finally{TICK.remove();if(l.struck||e.isRemoved()){stop(l);if(!e.isRemoved())e.discard();}}
    }
    public static <T extends LivingEntity> List<T> select(Entity e,Class<T> type,AABB box,Predicate<? super T> base,
            Function<Predicate<? super T>,List<T>> stock){
        var l=SHOTS.get(e);if(l==null)return stock.apply(base);
        var t=l.t.get();
        if(t==null||TICK.get()!=l||!valid(l,e)||!type.isInstance(t)||!box.intersects(t.getBoundingBox()))return List.of();
        return stock.apply(x->x==t&&base.test(x));
    }
    public static boolean damage(Entity e,LivingEntity t,DamageSource s,float n,BooleanSupplier original){
        var l=SHOTS.get(e);if(l==null)return original.getAsBoolean();
        if(TICK.get()!=l||t!=l.t.get()||s.getEntity()!=l.a.get()||s.getDirectEntity()!=l.a.get()||n!=200f||!valid(l,e)
            ||!s.is(TensuraDamageTypes.WATER_ELEMENTAL)||!(s instanceof TensuraDamageSource ds)
            ||ds.tensura$getAbilityInstance()!=l.i.get()||ds.tensura$getAbilityMode()!=MODE)return false;
        Vec3 p=e.position(),end=t.getBoundingBox().getCenter();
        if(!loaded(l.w,p,end,1)||l.w.clip(new ClipContext(p,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,e)).getType()!=HitResult.Type.MISS)return false;
        l.struck=true;return original.getAsBoolean();
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var watched=SHOTS.get(e.getEntity());if(watched!=null){stop(watched);return;}
        for(var l:List.copyOf(SHOTS.values()))if(l.a.get()==e.getEntity()||l.t.get()==e.getEntity())stop(l);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        for(var l:List.copyOf(SHOTS.values())){
            if(e.getEntity()==l.a.get()&&e.getNewAboutToBeSetTarget()!=l.t.get()
                ||e.getEntity()==l.t.get()&&e.getNewAboutToBeSetTarget()!=l.a.get())stop(l);
        }
    }
    static void stopped(ServerStoppedEvent e){
        SHOTS.entrySet().removeIf(entry->{var l=entry.getValue();if(l.w.getServer()!=e.getServer())return false;stop(l);return true;});
        BACKOFF.keySet().removeIf(k->k.level() instanceof ServerLevel w&&w.getServer()==e.getServer());
    }
    private ScopedSoulPatience(){}
}
