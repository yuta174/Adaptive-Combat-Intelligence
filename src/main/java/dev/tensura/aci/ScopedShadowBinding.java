package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.earth.wood.WoodMagic;
import com.github.hvnbael.trnightmare.ability.magic.shadow.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareShadowMagicConfig;
import dev.tensura.aci.mixin.ScopedShadowBindingAccess;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Original target held by the addon’s real Shadow Bind record and original transient modifiers. */
public enum ScopedShadowBinding implements AciApi.Adapter {
    INPUT;
    public static final String SHADOW="com.github.hvnbael.trnightmare.ability.magic.shadow.",
        TYPE=SHADOW+"ShadowBindMagic",ENGINE=SHADOW+"ShadowMagic",CHANTER=SHADOW+"ChantedShadowMagic";
    static final ResourceLocation ID=ResourceLocation.parse("trnightmare:shadow_bind");
    private static final double COST=12000D,NATIVE_RANGE=24D,OPPORTUNITY=18D;
    private static final int SPAN=60,COOLDOWN=18,CHANT=20;
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Denied extends RuntimeException {Denied(){super(null,null,false,false);}}
    public interface Hook {}
    public interface Root {
        ServerLevel aci$level();LivingEntity aci$target();Vec3 aci$anchor();long aci$until();boolean aci$pinned();long aci$seed();boolean aci$broken();
    }
    private static final class Bind {
        final GoblinEntity a;final Zombie t;final ManasSkillInstance i;final ServerLevel w;final int k;final long start;
        TickingSkill held;int age=-1;long placed,seed;Vec3 anchor;ShadowMagic.Hit hit;Root row;
        AttributeModifier move,jump;
        boolean entered,paid,nav,accepted,revoked,observed;
        Bind(GoblinEntity a,Zombie t,ManasSkillInstance i,int k){this.a=a;this.t=t;this.i=i;this.k=k;w=(ServerLevel)a.level();start=w.getGameTime();}
    }
    private record Plan(Vec3 next,Vec3 velocity) {}
    private record Hold(Bind f,Plan p) {}
    private static final Map<Mob,Bind> CASTS=new IdentityHashMap<>();
    private static final Map<LivingEntity,Bind> ROOTS=new IdentityHashMap<>();
    private static final ThreadLocal<Bind> RELEASE=new ThreadLocal<>(),CLEAN=new ThreadLocal<>();
    private static final ThreadLocal<Hold> HOLD=new ThreadLocal<>();
    private static Map<UUID,Object> rows(){return ScopedShadowBindingAccess.aci$binds();}
    static ScopedShadowBinding adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.experimentalShadowBinding
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof ShadowBindMagic&&i.getSkill() instanceof Hook&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean profile(){
        var root=NightmareShadowMagicConfig.get();var c=root==null?null:root.ShadowBind;
        return c!=null&&c.castTicks==CHANT&&c.magiculeCost==COST&&c.cooldown==COOLDOWN&&c.range==NATIVE_RANGE
            &&c.durationTicks==SPAN&&c.bossDurationTicks==20&&c.immovableSlow==.6D&&c.breakOnLight;
    }
    private static boolean exact(ServerLevel w,LivingEntity x){
        return x.isAlive()&&!x.isRemoved()&&x.level()==w&&w.getEntity(x.getUUID())==x&&w.getEntity(x.getId())==x;
    }
    private static boolean finite(Vec3 x){return x!=null&&Double.isFinite(x.x)&&Double.isFinite(x.y)&&Double.isFinite(x.z);}
    private static boolean same(Vec3 a,Vec3 b){return finite(a)&&finite(b)&&a.distanceToSqr(b)<1e-10;}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean pair(Bind f){
        var a=f.a;var t=f.t;var w=f.w;var b=SkillAPI.getSkillsFrom(a);
        return !f.revoked&&adapter(f.i)!=null&&profile()&&w.getServer().isSameThread()&&a.getClass()==GoblinEntity.class
            &&t.getClass()==Zombie.class&&t.getType()==EntityType.ZOMBIE&&!WoodMagic.isBoss(t)&&!WoodMagic.immovable(t)
            &&exact(w,a)&&exact(w,t)&&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)
            &&!a.isNoAi()&&!a.isBaby()&&!t.isNoAi()&&!t.isBaby()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!a.isSleeping()&&!t.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()
            &&!t.isInvulnerable()&&t.isPickable()&&!t.isFallFlying()&&!ShadowMagic.melded(a)&&!ShadowMagic.melded(t)
            &&!t.isInWall()&&!t.onClimbable()
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)&&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&w.players().stream().noneMatch(p->p.distanceToSqr(a)<4096D||p.distanceToSqr(t)<4096D)
            &&a.distanceToSqr(t)<=OPPORTUNITY*OPPORTUNITY&&b!=null&&b.getSkill(ID).orElse(null)==f.i
            &&!f.i.isTemporarySkill()&&!f.i.isSubInstance()&&!f.i.shouldRemove()&&!f.i.isToggled()&&f.i.canInteractSkill(a);
    }
    private static AttributeInstance attr(Bind f,Holder<Attribute> h){return f.t.getAttribute(h);}
    private static AttributeModifier get(Bind f,Holder<Attribute> h){var m=attr(f,h);return m==null?null:m.getModifier(ShadowMagic.BIND_ROOT);}
    private static boolean zero(Bind f,Holder<Attribute> h,AttributeModifier m){
        var a=attr(f,h);return m!=null&&a!=null&&a.getModifier(ShadowMagic.BIND_ROOT)==m
            &&m.amount()==-1D&&m.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL&&a.getValue()==0D;
    }
    private static boolean free(Bind f){
        var a=attr(f,Attributes.MOVEMENT_SPEED);var j=attr(f,Attributes.JUMP_STRENGTH);
        return ROOTS.size()<32&&rows().get(f.t.getUUID())==null&&!ROOTS.containsKey(f.t)&&a!=null&&j!=null
            &&a.getValue()>0D&&j.getValue()>0D&&get(f,Attributes.MOVEMENT_SPEED)==null&&get(f,Attributes.JUMP_STRENGTH)==null;
    }
    private static boolean funds(Bind f){
        if(!(f.i.getSkill() instanceof ShadowBindMagic s))return false;
        var x=TensuraStorages.getExistenceFrom(f.a);double max=EnergyHelper.getMaxMagicule(f.a);
        return x!=null&&!f.a.hasInfiniteMaterials()&&Double.isFinite(max)&&max>0D&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=COST+Math.max(1D,max*.1D)&&!f.i.isMastered(f.a)&&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0)
            &&!s.isCastingBlocked(f.i,f.a)&&s.getCastingTime(f.i,f.a)==CHANT&&s.getMagiculeCost(f.a,f.i,0)==COST&&s.getAuraCost(f.a,f.i,0)==0D;
    }
    private static boolean slot(Bind f){
        var b=TensuraStorages.getAbilityFrom(f.a);return b!=null&&b.isAbilityInActivePreset(f.k,f.i.getSkill(),0);
    }
    private static boolean site(Bind f){
        var a=f.a;var t=f.t;var w=f.w;var box=t.getBoundingBox();
        var floor=BlockPos.containing(t.getX(),t.getY()-.15D,t.getZ());
        var e=a.getEyePosition();var sight=e.add(a.getLookAngle().scale(NATIVE_RANGE));
        return pair(f)&&t.onGround()&&Math.abs(a.getY()-t.getY())<1D&&a.distanceToSqr(t)>4D&&a.hasLineOfSight(t)
            &&loaded(w,box.inflate(2D))&&loaded(w,new AABB(e,sight).inflate(1.7D))
            &&w.noCollision(t,box)&&!w.getBlockState(floor).getCollisionShape(w,floor).isEmpty()
            &&w.getFluidState(t.blockPosition()).isEmpty()&&WoodMagic.aimTarget(a,NATIVE_RANGE)==t;
    }
    private static boolean aim(Bind f){
        f.a.lookAt(Anchor.EYES,f.t.getBoundingBox().getCenter());f.a.setYHeadRot(f.a.getYRot());
        return site(f);
    }
    private static Bind draft(Mob a,LivingEntity t,ManasSkillInstance i,int k){
        if(!(a instanceof GoblinEntity g)||!(t instanceof Zombie z)||!(a.level() instanceof ServerLevel))return null;
        var old=CASTS.get(a);
        return old==null?new Bind(g,z,i,k):old.i==i&&old.t==t?old:null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){var f=draft(a,a.getTarget(),i,-1);return f!=null&&pair(f)&&free(f)&&funds(f);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){var f=draft(a,t,i,-1);return f!=null&&pair(f)&&free(f)&&funds(f)&&aim(f);}
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    public double range(Mob a,ManasSkillInstance i){return OPPORTUNITY;}
    public double priority(){return 75D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean held(Bind f,TickingSkill h,int age){
        var b=SkillAPI.getSkillsFrom(f.a);
        return h!=null&&f.held==h&&h.getDuration()==age&&b!=null&&b.getHeldSkills().size()==1
            &&b.getHeldSkills().getFirst()==h&&h.matches(f.i.getSkill(),0,f.k);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int k,BooleanSupplier stock){
        var f=draft(a,t,i,k);var b=SkillAPI.getSkillsFrom(a);
        if(f==null||b==null||!b.getHeldSkills().isEmpty()||CASTS.containsKey(a)||CASTS.size()>=16
            ||!free(f)||!funds(f)||!aim(f)||!slot(f)||!stock.getAsBoolean()||b.getHeldSkills().size()!=1)return false;
        f.held=b.getHeldSkills().getFirst();if(!held(f,f.held,0))return false;
        CASTS.put(a,f);return true;
    }
    static boolean windup(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill h,int k,BooleanSupplier stock){
        var f=CASTS.get(a);int n=h.getDuration();
        if(f==null||f.k!=k||f.t!=t||f.i!=i||n!=f.age+1||n>CHANT||f.w.getGameTime()-f.start>CHANT+2||!held(f,h,n)
            ||!slot(f)||!pair(f)||!free(f)||!funds(f)||!aim(f))return false;
        f.age=n;return stock.getAsBoolean();
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int k,Runnable stock){
        var f=CASTS.get(a);
        if(f==null||f.k!=k||f.t!=t||f.i!=i||f.age!=CHANT||!held(f,f.held,CHANT+1)||!slot(f)||!pair(f)||!free(f)
            ||!funds(f)||!aim(f)||RELEASE.get()!=null)return false;
        f.placed=f.w.getGameTime();RELEASE.set(f);
        try{
            stock.run();
            return f.accepted=f.entered&&f.paid&&f.nav&&nativeRow(f)&&i.getCoolDown(0)==COOLDOWN&&holds(f);
        }catch(Denied refused){return false;}
        finally{
            RELEASE.remove();
            if(f.row==null&&ROOTS.get(f.t)==f){unbind(f.t,()->{remove(f,Attributes.MOVEMENT_SPEED);remove(f,Attributes.JUMP_STRENGTH);});ROOTS.remove(f.t,f);}
            if(f.row!=null&&!f.accepted)f.revoked=true;
        }
    }
    static void finish(Mob a,ManasSkillInstance i){var f=CASTS.get(a);if(f!=null&&f.i==i){CASTS.remove(a,f);if(f.row==null)f.revoked=true;}}
    public static void nativeRelease(LivingEntity a,ManasSkillInstance i,int age,int k,int m,Runnable stock){
        var f=RELEASE.get();
        if(f==null||f.a!=a||f.i!=i){
            if(a instanceof Mob u){var own=CASTS.get(u);if(own!=null&&own.i==i)return;}
            stock.run();return;
        }
        if(age!=CHANT+1||k!=f.k||m!=0||f.entered||!slot(f)||!free(f)||!funds(f)||!site(f))throw new Denied();
        f.entered=true;stock.run();
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var f=RELEASE.get();if(f==null||f.a!=a||f.i!=i)return stock.getAsBoolean();
        if(!f.entered||f.paid||m!=0||!slot(f)||!site(f)||!free(f)||!funds(f))return true;
        var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=x==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-x.getMagicule()-COST)<1e-7&&x.getAura()==ap;
        return !f.paid||!site(f)||!free(f);
    }
    public static boolean nativeBind(ServerLevel w,ShadowMagic.Hit hit,LivingEntity t,long seed,BooleanSupplier stock){
        var f=RELEASE.get();if(f==null||hit.caster()!=f.a)return stock.getAsBoolean();
        if(w!=f.w||t!=f.t||f.hit!=null||!f.paid||!slot(f)||!site(f)||!free(f)||hit.magic()!=f.i.getSkill()
            ||hit.instance()!=f.i||hit.mode()!=0||hit.scale()!=1F)throw new Denied();
        f.hit=hit;f.seed=seed;f.anchor=t.position();ROOTS.put(t,f);
        return stock.getAsBoolean()&&nativeRow(f)&&holds(f);
    }
    public static void modifier(LivingEntity x,Holder<Attribute> kind,ResourceLocation id,double n,Runnable stock){
        var f=RELEASE.get();if(f==null||f.hit==null||x!=f.t){stock.run();return;}
        if(!pair(f)||!slot(f)||n!=-1D||!ShadowMagic.BIND_ROOT.equals(id)||get(f,kind)!=null
            ||!(kind.equals(Attributes.MOVEMENT_SPEED)||kind.equals(Attributes.JUMP_STRENGTH)))throw new Denied();
        stock.run();
        var actual=get(f,kind);
        if(kind.equals(Attributes.MOVEMENT_SPEED))f.move=actual;else f.jump=actual;
        if(!zero(f,kind,actual))throw new Denied();
    }
    public static Object admit(Map<?,?> map,Object id,Object row,Supplier<Object> stock){
        var f=RELEASE.get();
        if(f==null||f.hit==null||!f.t.getUUID().equals(id))return stock.get();
        if(!(row instanceof Root b)||b.aci$target()!=f.t||map!=rows()||map.containsKey(id)||f.row!=null||!pair(f)||!slot(f)
            ||!holds(f)||b.aci$level()!=f.w||!b.aci$pinned()||b.aci$until()!=f.placed+SPAN||b.aci$seed()!=f.seed
            ||!same(b.aci$anchor(),f.anchor)||b.aci$broken())throw new Denied();
        var before=stock.get();if(before!=null||map.get(id)!=b)throw new Denied();f.row=b;return before;
    }
    private static boolean holds(Bind f){return zero(f,Attributes.MOVEMENT_SPEED,f.move)&&zero(f,Attributes.JUMP_STRENGTH,f.jump);}
    private static boolean nativeRow(Bind f){
        return f.row!=null&&rows().get(f.t.getUUID())==f.row&&f.row.aci$target()==f.t&&f.row.aci$level()==f.w
            &&f.row.aci$until()==f.placed+SPAN&&same(f.row.aci$anchor(),f.anchor)&&f.row.aci$pinned();
    }
    private static boolean live(Bind f){return (f.accepted||RELEASE.get()==f)&&ROOTS.get(f.t)==f&&pair(f)&&nativeRow(f)&&holds(f)&&f.w.getGameTime()<f.row.aci$until();}
    private static Bind owner(Object row){
        if(!(row instanceof Root b))return null;var f=ROOTS.get(b.aci$target());return f!=null&&f.row==row?f:null;
    }
    public static void navigation(PathNavigation path,Runnable stock){
        var f=RELEASE.get();if(f==null||f.hit==null){stock.run();return;}
        if(path!=f.t.getNavigation()||!live(f))throw new Denied();
        stock.run();f.nav=path.isDone();
    }
    private static Plan plan(Bind f){
        if(!live(f))return null;
        var t=f.t;var w=f.w;var at=t.position();var v=t.getDeltaMovement();
        if(!finite(at)||!finite(v)||v.lengthSqr()>16D||Math.abs(at.y-f.anchor.y)>1.1D)return null;
        double x=f.anchor.x-at.x,z=f.anchor.z-at.z;
        Vec3 next=x*x+z*z>.36D?new Vec3(f.anchor.x,at.y,f.anchor.z):null;
        if(next!=null&&(x*x+z*z>9D||!safeMove(f,next.subtract(at))))return null;
        var spring=next==null?new Vec3(x*.3D,Math.min(v.y,0D),z*.3D):new Vec3(0D,Math.min(v.y,0D),0D);
        if(!loaded(w,t.getBoundingBox().move(spring))||next==null&&spring.horizontalDistanceSqr()>1e-10
            &&!safeMove(f,spring.multiply(1D,0D,1D)))return null;
        return new Plan(next,spring);
    }
    private static boolean safeMove(Bind f,Vec3 delta){
        var t=f.t;var w=f.w;var a=t.getBoundingBox();var b=a.minmax(a.move(delta));
        if(!loaded(w,b.inflate(.125D))||!w.getEntities(t,b,e->e.isAlive()&&!e.isSpectator()&&e.isPickable()).isEmpty())return false;
        int samples=Math.max(1,(int)Math.ceil(delta.length()*5D));
        for(int n=1;n<=samples;n++){
            var step=a.move(delta.scale((double)n/samples));var pos=BlockPos.containing(step.getCenter());
            if(!w.noCollision(t,step)||!w.getFluidState(pos).isEmpty())return false;
        }
        return true;
    }
    public static long expiry(Object row,long until){var f=owner(row);return f==null||plan(f)!=null?until:Long.MIN_VALUE;}
    public static void hold(Object row,Runnable stock){
        var f=owner(row);if(f==null){stock.run();return;}var plan=plan(f);
        if(plan==null||HOLD.get()!=null){f.revoked=true;return;}
        HOLD.set(new Hold(f,plan));
        try{stock.run();if(!f.observed&&holds(f)&&f.t.getNavigation().isDone()){f.observed=true;Combat.directControlOutcome(f.a,f.t,f.i,true);}}
        catch(Denied no){f.revoked=true;}finally{HOLD.remove();}
    }
    public static void teleport(LivingEntity x,Vec3 to,float yaw,float pitch,Runnable stock){
        var h=HOLD.get();if(h==null){stock.run();return;}
        if(x!=h.f.t||!live(h.f)||!same(to,h.p.next)||!Float.isFinite(yaw)||!Float.isFinite(pitch)||!safeMove(h.f,to.subtract(x.position())))
            throw new Denied();
        stock.run();if(!same(x.position(),to))throw new Denied();
    }
    public static void velocity(LivingEntity x,double a,double b,double c,Runnable stock){
        var h=HOLD.get();if(h==null){stock.run();return;}
        if(x!=h.f.t||!live(h.f)||!same(new Vec3(a,b,c),h.p.velocity)||h.p.next!=null&&!same(x.position(),h.p.next))throw new Denied();
        stock.run();
    }
    public static boolean bound(LivingEntity e,BooleanSupplier original){
        var f=ROOTS.get(e);return f==null||rows().get(e.getUUID())!=f.row?original.getAsBoolean():live(f)&&original.getAsBoolean();
    }
    public static void unbind(LivingEntity e,Runnable stock){
        var f=ROOTS.get(e);if(f==null){stock.run();return;}var before=CLEAN.get();CLEAN.set(f);
        try{stock.run();}
        finally{
            if(before==null)CLEAN.remove();else CLEAN.set(before);
            if(f.row==null||rows().get(e.getUUID())!=f.row)ROOTS.remove(e,f);
        }
    }
    private static void remove(Bind f,Holder<Attribute> kind){
        if(owns(f,kind)){var a=attr(f,kind);if(a!=null)a.removeModifier(ShadowMagic.BIND_ROOT);}
    }
    private static boolean owns(Bind f,Holder<Attribute> kind){
        var m=kind.equals(Attributes.MOVEMENT_SPEED)?f.move:kind.equals(Attributes.JUMP_STRENGTH)?f.jump:null;
        return m!=null&&get(f,kind)==m;
    }
    public static void cleanup(LivingEntity e,Holder<Attribute> kind,ResourceLocation id,Runnable stock){
        var f=CLEAN.get();if(f==null||f.t!=e){stock.run();return;}
        if(ShadowMagic.BIND_ROOT.equals(id)&&owns(f,kind))stock.run();
    }
    public static void clear(Runnable stock){try{stock.run();}finally{ROOTS.clear();CASTS.clear();}}
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:CASTS.values())if(e.getEntity()==f.a||e.getEntity()==f.t)f.revoked=true;
        for(var f:ROOTS.values())if(e.getEntity()==f.a||e.getEntity()==f.t)f.revoked=true;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:CASTS.values())if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
        for(var f:ROOTS.values())if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
    }
    static void stop(ServerStoppedEvent e){
        CASTS.values().removeIf(f->f.w.getServer()==e.getServer());
        ROOTS.values().removeIf(f->f.w.getServer()==e.getServer());
    }
}
