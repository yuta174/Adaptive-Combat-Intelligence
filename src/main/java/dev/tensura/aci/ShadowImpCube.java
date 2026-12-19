package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.barrier.DarkCubeEntity;
import io.github.manasmods.tensura.entity.magic.spike.SpikeEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** One paid native Darkness Manipulation hit in the Shadow Imp's existing stock recovery. */
public final class ShadowImpCube {
    static final ResourceLocation ID=ResourceLocation.parse("mysticism:darkness_manipulation");
    private static final ResourceLocation IMP=ResourceLocation.parse("mysticism:shadow_imp");
    private static final String ROOT="io.github.Memoires.mysticism.";
    private static final String ENTITY=ROOT+"entity.monster.ShadowImpEntity";
    private static final String TYPE=ROOT+"ability.skill.extra.DarknessManipulationSkill";
    private static final String BALL=ROOT+"entity.projectile.ShadowBallProjectile";
    private static final String SPIKE=ROOT+"entity.magic.spike.DarknessSpikeEntity";
    private static final String MARK="aci_mysticism_scoped_imp_cube_v1";
    private static final int FIRST=20,NATIVE_LIFE=300,LEASE_TICKS=23,COOLDOWN=4,SPACING=240;
    private static final double RANGE=15,COST=800,SIZE=5,DAMAGE=10;
    private static final ThreadLocal<Frame> INPUT=new ThreadLocal<>();
    private static final WeakHashMap<DarkCubeEntity,Use> USES=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> SPENT=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> TRIED=new WeakHashMap<>();
    private record Native(Method animation,Field cooldown,Field cfg,Field range,Field damage,Field size,Field life,Field recast){}
    private static final class Exact {
        static final Native BIND=load();
        static Native load(){
            try{
                if(!NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3"))return null;
                var loader=ShadowImpCube.class.getClassLoader();
                var a=Class.forName(ENTITY,false,loader);var s=Class.forName(TYPE,false,loader);
                var cfg=s.getField("CONFIG");var c=cfg.getType();
                return new Native(a.getMethod("getMiscAnimation"),a.getField("attackCooldown"),cfg,c.getField("range"),
                    c.getField("cubeDamage"),c.getField("cubeRadius"),c.getField("cubeDuration"),c.getField("cooldown"));
            }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return null;}
        }
    }
    private static final class Reject extends RuntimeException{Reject(){super(null,null,false,false);}}
    private static final class Frame{
        final Mob a,t; final SkillStorage book; final ManasSkillInstance i;final int key;
        boolean storing,entered,debited,aimed; DarkCubeEntity body;
        Frame(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,int key){this.a=a;this.t=t;book=b;this.i=i;this.key=key;}
    }
    private static final class Use{
        final WeakReference<Mob> a,t;final WeakReference<ManasSkillInstance> i;final Vec3 pos;final long deadline;
        boolean spent;
        Use(Frame f,Vec3 p,long now){a=new WeakReference<>(f.a);t=new WeakReference<>(f.t);i=new WeakReference<>(f.i);pos=p;deadline=now+LEASE_TICKS;}
    }
    private ShadowImpCube(){}
    private static boolean exact(Mob a){
        return IMP.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()))&&ENTITY.equals(a.getClass().getName())&&Exact.BIND!=null;
    }
    private static boolean tuned(){
        var n=Exact.BIND;
        try{
            Object c=n.cfg.get(null);
            return c!=null&&n.range.getDouble(c)==RANGE&&n.damage.getFloat(c)==DAMAGE&&n.size.getFloat(c)==SIZE
                &&n.life.getInt(c)==NATIVE_LIFE&&n.recast.getInt(c)==COOLDOWN;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
    private static int rest(Mob a,Mob b){
        var n=Exact.BIND;
        if(n==null)return -1;
        try{
            int cd=n.cooldown.getInt(a);
            if(!Integer.valueOf(0).equals(n.animation.invoke(a)))return -1;
            if(!a.level().getEntities(a,new AABB(a.position(),b.position()).inflate(8),e->{
                if(!(e instanceof TensuraProjectile q)||q.getOwner()!=a||!e.isAlive())return false;
                var name=e.getClass().getName();
                return name.equals(BALL)||name.equals(SPIKE)&&(!(q instanceof SpikeEntity s)
                    ||s.getAge()<s.getExtendingTick()||s.getContactDamage()>0||s.getAoeDamage()>0);
            }).isEmpty())return -1;
            return cd;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return -1;}
    }
    private static boolean live(Mob a,ServerLevel l){
        return a.level()==l&&l.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()&&!a.isNoAi()&&!a.isBaby()
            &&!a.isPassenger()&&!a.isVehicle()&&!a.isSleeping()&&!a.isUsingItem()&&!Combat.operatorDisabled(a)
            &&!Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString())
            &&NativeOwnership.confirmedUnowned(a)&&!StockCastOwnership.blocksAci(a)&&!SerpentLance.summoned(a);
    }
    private static boolean common(Mob a,Mob t,ManasSkillInstance i){
        if(!Settings.enabled||!Settings.impCube||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!exact(a)
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||a.getTarget()!=t||t.onGround()||a.isShiftKeyDown()||!a.hasLineOfSight(t)||a.distanceToSqr(t)<18.0625||a.distanceToSqr(t)>144
            ||!VerifiedLanes.fieldOpponent(a,t)||!BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace().equals("minecraft")
            ||!live(a,l)||!live(t,l)||t.isInvulnerable()||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()
            ||!DirectVoiceCannon.loaded(l,a.getEyePosition(),t.getEyePosition())
            ||!DirectVoiceCannon.clear(l,a,a.getEyePosition(),t.getEyePosition())
            ||l.players().stream().anyMatch(p->p.distanceToSqr(a)<256||p.distanceToSqr(t)<256)
            ||i==null||!ID.equals(i.getSkillId())||!TYPE.equals(i.getSkill().getClass().getName())
            ||i.getModes()!=1||i.isTemporarySkill()||i.shouldRemove()||!i.isToggled()||i.getMastery()<0||!Double.isFinite(i.getMastery())
            ||i.isMastered(a)||!i.canInteractSkill(a))return false;
        var book=SkillAPI.getSkillsFrom(a);var ex=TensuraStorages.getExistenceFrom(a);
        return book!=null&&book.getSkill(ID).orElse(null)==i&&ex!=null&&ex.getHarvestTick()<=0&&ex.getHarvestGiftTick()<=0
            &&tuned()&&((TensuraSkill)i.getSkill()).getAuraCost(a,i,0)==0&&((TensuraSkill)i.getSkill()).getMagiculeCost(a,i,0)==COST;
    }
    private static boolean ready(Frame f){
        if(!common(f.a,f.t,f.i)||f.i.onCoolDown(0)||!f.i.canActivateSkill(f.a,0)||!f.book.getHeldSkills().isEmpty()
            ||rest(f.a,f.t)<FIRST||f.i.getMastery()+4>=f.i.getMaxMastery())return false;
        var x=TensuraStorages.getExistenceFrom(f.a);double mp=x.getMagicule();
        return Double.isFinite(mp)&&mp>=COST+200;
    }
    static void tick(EntityTickEvent.Post e){
        if(!Settings.impCube||!(e.getEntity() instanceof Mob a)||!exact(a)||!(a.getTarget() instanceof Mob t)
            ||INPUT.get()!=null||Combat.progressionBusy(a))return;
        long now=a.level().getGameTime();
        if(now-TRIED.getOrDefault(a,-1000L)<4||now-SPENT.getOrDefault(a,-1000L)<SPACING)return;
        var book=SkillAPI.getSkillsFrom(a); var i=book==null?null:book.getSkill(ID).orElse(null);
        if(!common(a,t,i)||i.onCoolDown(0)||rest(a,t)<FIRST)return;
        var slot=NativeSlot.choose(a,i,0,true);
        if(slot==null||!slot.temporary())return;
        var f=new Frame(a,t,book,i,slot.index());
        if(!ready(f))return;
        float yaw=a.getYRot(),pitch=a.getXRot(),head=a.getYHeadRot();
        a.lookAt(EntityAnchorArgument.Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        float castYaw=a.getYRot(),castPitch=a.getXRot(),castHead=a.getYHeadRot();
        INPUT.set(f);TRIED.put(a,now);
        try{
            if(nativeRay(a)!=t)return;
            slot.perform(a,i,0,()->ready(f)&&book.startHoldSkill(i,slot.index(),0));
        }finally{
            INPUT.remove();
            if(f.debited)SPENT.put(a,now);
            if(a.getYRot()==castYaw&&a.getXRot()==castPitch&&a.getYHeadRot()==castHead){
                a.setYRot(yaw);a.setXRot(pitch);a.setYHeadRot(head);
            }
            var it=book.getHeldSkills().iterator();
            while(it.hasNext())if(it.next().matches(i.getSkill(),0,slot.index())){
                it.remove();i.getSkill().removeAttributeModifiers(i,a,0);
            }
        }
    }
    private static LivingEntity nativeRay(Mob a){return ObjectSelectionHelper.getTargetingEntity(a,RANGE,false,true);}
    public static boolean scoped(LivingEntity a){var f=INPUT.get();return f!=null&&f.a==a;}
    public static boolean store(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier call){
        var f=INPUT.get();
        if(f==null||f.a!=a||f.i!=i||f.key!=key||mode!=0||f.storing)return false;
        f.storing=true;
        try{return call.getAsBoolean()&&f.entered&&f.debited&&f.body!=null;}
        catch(Reject expected){if(f.body!=null)f.body.discard();return false;}
    }
    public static void press(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable orig){
        var f=INPUT.get();
        if(f==null||f.a!=a||f.i!=i||f.key!=key||mode!=0||!f.storing||f.entered||!ready(f)||nativeRay(f.a)!=f.t)throw new Reject();
        f.entered=true;orig.run();
    }
    public static boolean bill(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier orig){
        var f=INPUT.get();
        if(f==null||f.a!=a)return orig.getAsBoolean();
        if(!f.entered||f.debited||f.i!=i||mode!=0||!ready(f)||nativeRay(f.a)!=f.t)throw new Reject();
        var x=TensuraStorages.getExistenceFrom(a);double initial=x.getMagicule();
        boolean out=orig.getAsBoolean();double used=initial-x.getMagicule();
        if(!out&&Math.abs(used-COST)<.001)f.debited=true;
        else if(used>0)throw new Reject();
        return out||!f.debited;
    }
    public static LivingEntity aiming(LivingEntity a,double reach,boolean pickAllies,boolean see, Supplier<LivingEntity> orig){
        var f=INPUT.get();
        if(f==null||f.a!=a)return orig.get();
        if(!f.debited||f.aimed||reach!=RANGE||pickAllies||!see||!common(f.a,f.t,f.i))throw new Reject();
        var selected=orig.get();
        if(selected!=f.t)throw new Reject();
        f.aimed=true;
        return selected;
    }
    public static boolean spawn(Level l,Entity e,LivingEntity a,ManasSkillInstance i,BooleanSupplier orig){
        var f=INPUT.get();
        if(f==null||f.a!=a)return orig.getAsBoolean();
        if(!f.aimed||!f.debited||f.body!=null||f.i!=i||!common(f.a,f.t,i)
            ||!(e instanceof DarkCubeEntity q)||q.getOwner()!=a||l!=a.level()||q.isTrueDarkness()
            ||q.getMode()!=0||q.getSize()!=SIZE||q.getDamage()!=DAMAGE||q.getLife()!=NATIVE_LIFE||q.getAge()!=0
            ||q.getTickEachHit()!=FIRST||q.isFollowOwner()||!q.canWalkThrough()||q.blockBuilding()
            ||q.getSkill()==null||q.getSkill().getSkill()!=i.getSkill()||!q.position().equals(f.t.position()))throw new Reject();
        q.getPersistentData().putBoolean(MARK,true);
        USES.put(q,new Use(f,q.position(),l.getGameTime()));
        f.body=q;
        if(!orig.getAsBoolean())throw new Reject();
        return true;
    }
    public static boolean marked(Entity e){return e instanceof DarkCubeEntity&&e.level() instanceof ServerLevel&&e.getPersistentData().getBoolean(MARK);}
    public static boolean valid(DarkCubeEntity q){
        if(!marked(q))return true;
        var u=USES.get(q);
        if(u==null||u.spent||q.level().getGameTime()>=u.deadline||q.isTrueDarkness()||q.isFollowOwner()
            ||q.getMode()!=0||q.getSize()!=SIZE||q.getTickEachHit()!=FIRST||!q.position().equals(u.pos))return false;
        var a=u.a.get();var t=u.t.get();var i=u.i.get();
        return a!=null&&t!=null&&i!=null&&q.getOwner()==a&&common(a,t,i)&&rest(a,t)>=0
            &&t.position().distanceToSqr(u.pos)<=SIZE*SIZE&&q.getSkill()!=null&&q.getSkill().getSkill()==i.getSkill();
    }
    public static boolean target(DarkCubeEntity q,Entity e){
        if(!marked(q))return true;
        var u=USES.get(q);
        return u!=null&&e==u.t.get()&&q.getAge()==FIRST&&valid(q);
    }
    public static void apply(DarkCubeEntity q,LivingEntity e,Runnable nativeApply){
        if(!marked(q)){nativeApply.run();return;}
        if(!target(q,e))return;
        var u=USES.get(q);
        try{nativeApply.run();}
        finally{u.spent=true;q.discard();}
    }
    static void join(EntityJoinLevelEvent e){if(e.loadedFromDisk()&&marked(e.getEntity()))e.setCanceled(true);}
}
