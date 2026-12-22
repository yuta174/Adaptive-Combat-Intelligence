package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Qualified private source scope for XZS's short native Heat Blade controller, mode five only. */
public final class XzsHeatBlade {
    public interface SkillHook {}
    public interface BladeHook {}
    public static final String P="com.maxime.infernoskills.";
    public static final String TYPE=P+"skill.FlameSerpentSkill";
    public static final String FX=P+"server.UniqueAttacks$BladeServer";
    private static final String SHA="2b1953c83fcacdd9da0b468d766b08d577e56d840fd37bce823cb88895bbe6ea";
    private static final ResourceLocation ID=ResourceLocation.parse("tensuraxzs:flame_serpent");
    private static final int MODE=5, RANGE=9, LIFE=14;
    static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.DAMAGE,MODE,64,false,false,
        (a,i)->RANGE,(a,i,r)->Combat.currentHostile(a),(a,t,i)->a.getTarget()==t&&candidate(a,i),t->null,true);
    private record Abi(Field user,Field world,Field instance,Field mode,Field kind,Field age,
                       Field origin,Field dir,Method find){}
    private static final class Provider {
        static final Abi ABI=resolve();
        private static Abi resolve(){
            try{
                if(!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()||!StockCastOwnership.pinnedPair()
                    ||!NightmareDiscovery.hasDigest("tensuraxzs",SHA))return null;
                var base=type(P+"server.ServerFx");var blade=type(FX);var list=type(P+"server.FxManager");
                var find=list.getDeclaredMethod("find",LivingEntity.class,byte.class);
                if(!find.trySetAccessible())return null;
                return new Abi(field(base,"user"),field(base,"level"),field(base,"instance"),field(base,"mode"),
                    field(base,"kind"),field(base,"age"),field(blade,"origin"),field(blade,"dir"),find);
            }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError absent){return null;}
        }
        private static Class<?> type(String name)throws ReflectiveOperationException{return Class.forName(name,false,XzsHeatBlade.class.getClassLoader());}
        private static Field field(Class<?> c,String name)throws ReflectiveOperationException{
            for(var x=c;x!=null;x=x.getSuperclass()){
                try{var f=x.getDeclaredField(name);if(f.trySetAccessible())return f;throw new IllegalAccessException(name);}
                catch(NoSuchFieldException inherited){/* Search only this exact pinned hierarchy. */}
            }
            throw new NoSuchFieldException(name);
        }
    }
    private static final class Launch {
        final Mob a,t;final ManasSkillInstance i;final int slot;final double cost;
        boolean entered,tried,paid,revoked;Object body;
        Launch(Mob a,Mob t,ManasSkillInstance i,int slot,double cost){this.a=a;this.t=t;this.i=i;this.slot=slot;this.cost=cost;}
    }
    private static final class Lease {
        final WeakReference<Mob> a,t;final WeakReference<ManasSkillInstance> i;
        final ServerLevel w;final long born;final Vec3 origin,direction;
        boolean committed,revoked,hit,push;
        Lease(Launch q,Vec3 origin,Vec3 direction){
            a=new WeakReference<>(q.a);t=new WeakReference<>(q.t);i=new WeakReference<>(q.i);
            w=(ServerLevel)q.a.level();born=w.getGameTime();this.origin=origin;this.direction=direction;
        }
    }
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private static final ThreadLocal<Launch> START=new ThreadLocal<>();
    private static final ThreadLocal<Lease> RUNNING=new ThreadLocal<>();
    private static final Map<Object,Lease> BODY=new WeakHashMap<>();
    private static final Map<Mob,WeakReference<Lease>> OWN=new WeakHashMap<>();
    private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.xzsHeatBlade&&!Settings.legacyNativeAdapters
            &&i!=null&&i.getModes()==9&&ID.equals(i.getSkillId())&&i.getSkill() instanceof SkillHook&&i.getSkill() instanceof TensuraSkill s
            &&TYPE.equals(s.getClass().getName())&&"heat_blade".equals(s.getModeId(i,MODE))&&Provider.ABI!=null;
    }
    private static boolean loaded(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)
        &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(a==null||t==null||!matches(i)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()
            ||a.getTarget()!=t||t.getTarget()!=a||a.distanceToSqr(t)>RANGE*RANGE||!a.hasLineOfSight(t)||!a.canAttack(t)||!t.canAttack(a)
            ||a.isBaby()||a.isNoAi()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||a.isInLiquid()||t.isBaby()||t.isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||t.getType().is(io.github.manasmods.tensura.data.TensuraEntityTags.NO_FORCED_MOVE)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.shouldRemove()
            ||!i.canInteractSkill(a)||AddonPressLanes.opponent(a,i)!=t||!XzsSovereignRays.clearWardState(w,a))return false;
        var storage=SkillAPI.getSkillsFrom(a);
        return storage!=null&&storage.getSkill(ID).orElse(null)==i;
    }
    private static Lease pending(Mob a){var x=OWN.get(a);return x==null?null:x.get();}
    private static boolean vacant(Mob a){
        if(pending(a)!=null)return false;
        try{return Provider.ABI.find.invoke(null,a,(byte)3)==null;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError absent){return false;}
    }
    private static double cost(Mob a,ManasSkillInstance i){
        var s=(TensuraSkill)i.getSkill();double mp=s.getMagiculeCost(a,i,MODE);
        return s.getAuraCost(a,i,MODE)==0&&Double.isFinite(mp)&&mp>=1_399.999D&&mp<=2_000D?mp:Double.NaN;
    }
    private static boolean reserve(Mob a,double cost){
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return ep!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&Double.isFinite(cost)&&ep.getMagicule()>=cost+Math.max(1D,max*.1D);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&a.distanceToSqr(t)>=4D&&live(a,t,i)&&vacant(a)
            &&a.level().getGameTime()>=RETRY.getOrDefault(a,0L)&&!i.onCoolDown(MODE)&&i.canActivateSkill(a,MODE)&&reserve(a,cost(a,i));
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getTarget()!=t||!candidate(a,i))return false;
        var w=(ServerLevel)a.level();if(!loaded(w,new AABB(a.position(),t.position()).inflate(15,6,15)))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return true;
    }
    private static boolean launchOK(Launch b){
        var slot=TensuraStorages.getAbilityFrom(b.a);
        return !b.revoked&&slot!=null&&slot.isAbilityInActivePreset(b.slot,b.i.getSkill(),MODE)
            &&Combat.authorizesDirectPress(b.a,b.t,b.i,MODE)&&live(b.a,b.t,b.i);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        if(START.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var b=new Launch(a,foe,i,key,cost(a,i));if(!launchOK(b))return false;
        START.set(b);boolean ok=false;
        try{
            boolean nativeResult=original.getAsBoolean();var scope=b.body==null?null:BODY.get(b.body);
            ok=nativeResult&&b.entered&&b.paid&&scope!=null&&launchOK(b);
            if(ok)scope.committed=true;
            return ok;
        }catch(Decline stop){return false;}finally{
            if(!ok&&b.body!=null)revoke(BODY.get(b.body));
            START.remove();
        }
    }
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int slot,int mode){
        var b=START.get();
        if(b==null||b.a!=a)return !(mode==MODE&&a instanceof Mob m&&pending(m)!=null);
        if(b.entered||slot!=b.slot||mode!=MODE||i!=b.i||!launchOK(b)||!vacant(b.a))return false;
        b.entered=true;return true;
    }
    public static boolean payment(LivingEntity a,double amount,BooleanSupplier original){
        var b=START.get();if(b==null||b.a!=a)return original.getAsBoolean();
        if(!b.entered||b.tried||amount!=b.cost||!launchOK(b)||!vacant(b.a)||!reserve(b.a,amount))return false;
        b.tried=true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        if(!original.getAsBoolean())return false;
        b.paid=ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-ep.getMagicule()-amount)<=1e-5&&ap==ep.getAura();
        if(b.paid)RETRY.put(b.a,b.a.level().getGameTime()+60);
        return b.paid&&launchOK(b);
    }
    private static boolean exact(Object o,Mob a,ManasSkillInstance i,ServerLevel w)throws ReflectiveOperationException{
        var z=Provider.ABI;
        return o instanceof BladeHook&&FX.equals(o.getClass().getName())&&z.user.get(o)==a&&z.world.get(o)==w&&z.instance.get(o)==i
            &&z.mode.getInt(o)==MODE&&z.kind.getByte(o)==3;
    }
    public static boolean enqueue(Object o,BooleanSupplier original){
        var b=START.get();if(b==null)return original.getAsBoolean();
        var z=Provider.ABI;
        try{
            if(z.user.get(o)!=b.a)return original.getAsBoolean();
            var w=(ServerLevel)b.a.level();
            if(!b.entered||!b.paid||b.body!=null||!launchOK(b)||!vacant(b.a)||!exact(o,b.a,b.i,w)||z.age.getInt(o)!=0||!b.i.onCoolDown(MODE)
                ||!(z.origin.get(o) instanceof Vec3 origin)||!(z.dir.get(o) instanceof Vec3 dir)
                ||!origin.equals(b.a.getEyePosition().add(0,-.5,0))||!Double.isFinite(dir.lengthSqr())||Math.abs(dir.lengthSqr()-1D)>1e-7
                ||!loaded(w,new AABB(origin,origin.add(dir.scale(11))).inflate(7)))throw new Decline();
            var l=new Lease(b,origin,dir);b.body=o;BODY.put(o,l);OWN.put(b.a,new WeakReference<>(l));
            if(!original.getAsBoolean()){revoke(l);throw new Decline();}
            return true;
        }catch(ReflectiveOperationException|LinkageError denied){throw new Decline();}
    }
    private static void revoke(Lease l){if(l!=null){l.revoked=true;var a=l.a.get();if(a!=null&&pending(a)==l)OWN.remove(a);}}
    private static boolean valid(Lease l){
        var a=l.a.get();var t=l.t.get();var i=l.i.get();long age=l.w.getGameTime()-l.born;
        return l.committed&&!l.revoked&&age>=0&&age<LIFE&&a!=null&&t!=null&&pending(a)==l&&live(a,t,i)
            &&loaded(l.w,new AABB(l.origin,l.origin.add(l.direction.scale(11))).inflate(7));
    }
    public static boolean tick(Object o,BooleanSupplier original){
        var l=BODY.get(o);if(l==null)return original.getAsBoolean();
        try{
            if(RUNNING.get()!=null||!valid(l)||!exact(o,l.a.get(),l.i.get(),l.w)){revoke(l);return true;}
            RUNNING.set(l);
            try{boolean done=original.getAsBoolean();if(done)revoke(l);return done;}
            finally{RUNNING.remove();}
        }catch(ReflectiveOperationException|LinkageError invalid){revoke(l);return true;}
    }
    public static List<LivingEntity> select(Object fx,AABB area,java.util.function.Supplier<List<LivingEntity>> original){
        var l=BODY.get(fx);if(l==null)return original.get();
        var t=l.t.get();
        if(t==null||RUNNING.get()!=l||!valid(l)||!loaded(l.w,area)||!area.intersects(t.getBoundingBox()))return List.of();
        return original.get().stream().filter(e->e==t).toList();
    }
    public static boolean contact(Object fx,LivingEntity target,float n,int seconds){
        var l=BODY.get(fx);if(l==null)return true;
        if(l.hit||n!=30F||seconds!=5||!allowed(fx,target)||!clear(l,target))return false;
        l.hit=true;return true;
    }
    private static boolean clear(Lease l,LivingEntity t){
        var p=t.getBoundingBox().getCenter();
        return l.w.clip(new ClipContext(l.origin,p,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,t)).getType()==HitResult.Type.MISS;
    }
    public static boolean allowed(Object fx,Entity target){
        var l=BODY.get(fx);
        return l==null||RUNNING.get()==l&&target==l.t.get()&&valid(l);
    }
    public static boolean damage(Object fx,LivingEntity t,DamageSource d,float n){
        var l=BODY.get(fx);return l==null||l.hit&&n==30F&&d.getEntity()==l.a.get()&&allowed(fx,t);
    }
    public static boolean shove(Object fx,LivingEntity t,double x,double y,double z){
        var l=BODY.get(fx);if(l==null)return true;
        if(!l.hit||l.push||!allowed(fx,t)||Math.abs(x-l.direction.x*.9D)>1e-6||Math.abs(z-l.direction.z*.9D)>1e-6
            ||y!=.3D||!loaded(l.w,t.getBoundingBox().expandTowards(x*3,y*3,z*3).inflate(1D)))return false;
        l.push=true;return true;
    }
    public static boolean shoveMark(Object fx,LivingEntity t){var l=BODY.get(fx);return l==null||l.push&&allowed(fx,t);}
    public static boolean terrain(Object fx){return !BODY.containsKey(fx);}
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var b=START.get();if(b!=null&&changed(e,b.a,b.t))b.revoked=true;
        for(var l:BODY.values())if(changed(e,l.a.get(),l.t.get()))l.revoked=true;
    }
    private static boolean changed(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e,Mob a,Mob t){
        return e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a;
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var entity=e.getEntity();var b=START.get();if(b!=null&&(entity==b.a||entity==b.t))b.revoked=true;
        for(var l:BODY.values())if(entity==l.a.get()||entity==l.t.get())l.revoked=true;
    }
    private XzsHeatBlade(){}
}
