package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

/** One synchronous native control cast, with a guarded lifetime for its resulting restraint. */
public final class NightmaresWoodBind {
    private static final String PKG="com.github.hvnbael.trnightmare.ability.magic.earth.wood.";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:wood_bind");
    private static final int GRACE=100;
    private static final ThreadLocal<Pending> PENDING=new ThreadLocal<>();
    private static final Map<LivingEntity,Track> TRACKED=new WeakHashMap<>();
    private static final Map<LivingEntity,Long> NEXT=new WeakHashMap<>();

    private record Limits(double range,int duration) {}
    private record Pending(Mob caster,LivingEntity target,ManasSkillInstance skill,UUID owner,Limits limits,Adapter adapter) {}
    private record Track(WeakReference<Mob> caster,WeakReference<ManasSkillInstance> skill,WeakReference<Object> bind,
                         UUID owner,long started,long until,double range) {}
    private static final class Native { static final List<AciApi.Adapter> ADAPTER=resolve(); }

    static List<AciApi.Adapter> get(ManasSkillInstance skill) {
        return ID.equals(skill.getSkillId())&&NightmaresSupport.matched()
            &&skill.getSkill().getClass().getName().equals(PKG+"WoodBindMagic")?Native.ADAPTER:List.of();
    }

    static boolean trackedControl(AciApi.Adapter adapter) { return adapter instanceof Adapter; }

    static void release(Mob actor,LivingEntity target,ManasSkillInstance skill,Runnable nativeRelease) {
        var adapters=get(skill);
        if(PENDING.get()!=null||adapters.isEmpty()||!(adapters.getFirst() instanceof Adapter adapter))return;
        var limits=adapter.limits();
        if(limits==null||!adapter.eligible(actor,target,skill))return;
        PENDING.set(new Pending(actor,target,skill,Combat.owner(actor),limits,adapter));
        try{nativeRelease.run();}finally{PENDING.remove();}
    }

    /** The second native target lookup must not bind anyone other than the guarded target. */
    public static boolean accept(LivingEntity caster,LivingEntity target,int duration) {
        var pending=PENDING.get();
        if(pending==null||pending.caster!=caster)return true;
        return target==pending.target&&duration>0&&duration<=pending.limits.duration
            &&Objects.equals(pending.owner,Combat.owner(pending.caster))
            &&pending.adapter.eligible(pending.caster,target,pending.skill);
    }

    public static void started(LivingEntity caster,LivingEntity target,int requested,int actual,Object nativeBind) {
        if(!(target.level() instanceof ServerLevel level)||!level.getServer().isSameThread()||nativeBind==null)return;
        var pending=PENDING.get();
        if(pending==null||pending.caster!=caster){
            // Any valid external update may extend or change fire-break behavior. Stop managing it.
            if(requested>0)TRACKED.remove(target);
            return;
        }
        if(actual<=0||pending.target!=target)return;
        long now=level.getGameTime();
        TRACKED.put(target,new Track(new WeakReference<>(pending.caster),new WeakReference<>(pending.skill),
            new WeakReference<>(nativeBind),pending.owner,now,now+actual,pending.limits.range));
        NEXT.put(target,now+actual+GRACE);
    }

    /** False uses the native removal path, which also removes the native movement modifiers. */
    public static boolean active(LivingEntity target,Object nativeBind) {
        var track=TRACKED.get(target);
        if(track==null)return true;
        boolean same=track.bind.get()==nativeBind;
        if(!same){TRACKED.remove(target);return true;}
        var caster=track.caster.get();
        var skill=track.skill.get();
        boolean live=caster!=null&&skill!=null&&target.level().getGameTime()<track.until
            &&valid(caster,target,track.range)&&Combat.stillTargets(caster,target)
            &&Objects.equals(track.owner,Combat.owner(caster))
            &&(!NightmaresOgres.matches(caster)||NightmaresOgres.ownsSkillLane(ID));
        if(live){
            var storage=SkillAPI.getSkillsFrom(caster);
            live=storage!=null&&storage.getSkill(ID).orElse(null)==skill;
        }
        if(!live)TRACKED.remove(target);
        return live;
    }

    private static boolean valid(Mob caster,LivingEntity target,double range) {
        if(!(target instanceof Mob mob)||!(mob instanceof Enemy)||!Combat.ordinaryMovementMob(mob)
                ||mob.getType().is(TensuraEntityTags.NO_FORCED_MOVE))return false;
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        return id!=null&&id.getNamespace().equals("minecraft")&&Combat.eligibleDelayedAttack(caster,target)
            &&caster.distanceToSqr(target)<=range*range;
    }

    private static List<AciApi.Adapter> resolve() {
        try {
            var wood=Class.forName(PKG+"WoodMagic");
            var bind=Class.forName(PKG+"WoodBinds");
            var cfg=Class.forName(PKG+"WoodBindMagic").getDeclaredMethod("cfg");
            if(!cfg.trySetAccessible())return List.of();
            var config=cfg.getReturnType();
            return List.of(new Adapter(cfg,config.getField("aimRange"),config.getField("bindTicks"),
                config.getField("groundBindTicks"),wood.getMethod("aimTarget",LivingEntity.class,double.class),
                wood.getMethod("immovable",LivingEntity.class),bind.getMethod("bound",LivingEntity.class)));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return List.of();}
    }

    private record Adapter(Method config,Field distance,Field standard,Field grounded,Method aim,
                           Method immovable,Method bound) implements AciApi.Adapter {
        Limits limits() {
            try {
                var c=config.invoke(null); double range=distance.getDouble(c);
                int basic=standard.getInt(c), earth=grounded.getInt(c), max=Math.max(basic,earth);
                return Double.isFinite(range)&&range>0&&range<=32&&basic>0&&earth>0&&max<=100
                    ?new Limits(range,max):null;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
        }
        public AciApi.Role role(){return AciApi.Role.CONTROL;}
        public int mode(){return 0;}
        public double priority(){return 65;}
        public double range(Mob a,ManasSkillInstance i){var limits=limits();return limits==null?0:limits.range;}
        public int castTicks(Mob a,ManasSkillInstance i){return ((Magic)i.getSkill()).getCastingTime(i,a);}
        public LivingEntity select(Mob a,ManasSkillInstance i){
            try{return (LivingEntity)aim.invoke(null,a,range(a,i));}
            catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
        }
        public boolean eligible(Mob a,LivingEntity target,ManasSkillInstance i){
            var limits=limits();
            if(limits==null||!valid(a,target,limits.range)||target.level().getGameTime()<NEXT.getOrDefault(target,Long.MIN_VALUE))return false;
            try{return Boolean.FALSE.equals(immovable.invoke(null,target))&&Boolean.FALSE.equals(bound.invoke(null,target));}
            catch(ReflectiveOperationException|RuntimeException|LinkageError e){return false;}
        }
        public Boolean observedControl(LivingEntity target){
            var track=TRACKED.get(target);
            return track!=null&&track.started==target.level().getGameTime();
        }
    }

    private NightmaresWoodBind(){}
}
