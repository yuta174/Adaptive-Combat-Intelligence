package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/** Native mob auto-fire, bounded and owned by the exact released ACI cast. */
public final class NightmaresCannons {
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.maker.MakeCannon";
    private static final Set<String> ELEMENTS=Set.of("blood","crystal","gold","ice","sand","shadow","steel","wood");
    private static final ThreadLocal<Pending> PENDING=new ThreadLocal<>();
    private static final Map<LivingEntity,Armed> CASTER=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<DamageSource,Armed> IMPACT=Collections.synchronizedMap(new WeakHashMap<>());
    private static final class Availability {static final List<AciApi.Adapter> ADAPTER=adapter();}
    private record Pending(Mob caster,LivingEntity target,ManasSkillInstance skill,UUID owner,double range){}
    private record Armed(WeakReference<Mob> caster,WeakReference<LivingEntity> target,WeakReference<ManasSkillInstance> skill,
                         ResourceLocation id,UUID owner,double range,AtomicBoolean observed,AtomicBoolean cancelled){}

    static List<AciApi.Adapter> get(ManasSkillInstance skill){
        String path=skill.getSkillId().getPath(),suffix="_make_cannon";
        if(!skill.getSkillId().getNamespace().equals("trnightmare")||!path.endsWith(suffix)
            ||!ELEMENTS.contains(path.substring(0,path.length()-suffix.length()))||!NightmaresSupport.matched()
            ||!skill.getSkill().getClass().getName().equals(TYPE))return List.of();
        return Availability.ADAPTER;
    }
    static boolean delayed(AciApi.Adapter adapter){return adapter instanceof CannonAdapter;}
    static void release(Mob caster,LivingEntity target,ManasSkillInstance skill,Runnable nativeRelease){
        if(PENDING.get()!=null||!(Availability.ADAPTER.getFirst() instanceof CannonAdapter adapter))return;
        double range=adapter.range(caster,skill);
        if(range<=0||!adapter.eligible(caster,target,skill))return;
        PENDING.set(new Pending(caster,target,skill,Combat.owner(caster),range));
        try{nativeRelease.run();}finally{PENDING.remove();}
    }
    public static void start(LivingEntity caster,ManasSkillInstance instance,int mode,DamageSource source){
        var pending=PENDING.get();
        if(pending==null||pending.caster!=caster||pending.skill!=instance||mode!=0){
            var old=CASTER.remove(caster);
            if(old!=null)old.cancelled.set(true);
            return;
        }
        var armed=new Armed(new WeakReference<>(pending.caster),new WeakReference<>(pending.target),new WeakReference<>(instance),
            instance.getSkillId(),pending.owner,pending.range,new AtomicBoolean(),new AtomicBoolean());
        CASTER.put(caster,armed);
        IMPACT.put(source,armed);
    }
    public static void forget(LivingEntity caster){
        var armed=CASTER.remove(caster);
        if(armed!=null&&!active(armed,armed.target.get()))armed.cancelled.set(true);
    }

    private static boolean active(Armed armed,LivingEntity target){
        Mob caster=armed.caster.get();
        ManasSkillInstance skill=armed.skill.get();
        if(armed.cancelled.get()||caster==null||target==null||skill==null||target!=armed.target.get()
            ||caster.distanceTo(target)>armed.range
            ||!Objects.equals(armed.owner,Combat.owner(caster))||!Combat.eligibleDelayedAttack(caster,target))return false;
        var storage=SkillAPI.getSkillsFrom(caster);
        return storage!=null&&storage.getSkill(armed.id).orElse(null)==skill;
    }
    public static boolean armedValid(LivingEntity entity){
        Armed armed=CASTER.get(entity);
        if(armed==null)return true;
        var target=armed.target.get();
        return active(armed,target);
    }
    public static Vec3 direction(LivingEntity caster){
        Armed armed=CASTER.get(caster);
        LivingEntity target=armed==null?null:armed.target.get();
        if(target==null)return caster.getLookAngle();
        // The native origin is offset lower than eye height, so compensate before the native trace.
        return target.getBoundingBox().getCenter().subtract(caster.getEyePosition().add(0,-.4,0)).normalize();
    }
    public static boolean allowed(DamageSource source,LivingEntity target){
        var armed=IMPACT.get(source);
        return armed==null||active(armed,target);
    }
    public static boolean tracked(DamageSource source){return IMPACT.containsKey(source);}
    public static void observed(DamageSource source,LivingEntity target,float before,double spirit){
        var armed=IMPACT.get(source);
        if(armed==null||target!=armed.target.get()||(target.getHealth()>=before&&NightmaresLances.spiritual(target)>=spirit&&target.isAlive())
            ||!armed.observed.compareAndSet(false,true))return;
        var caster=armed.caster.get();
        if(caster!=null)Combat.projectileOutcome(caster,target,armed.id,true);
    }
    private static List<AciApi.Adapter> adapter(){
        try{
            Class<?> maker=Class.forName(NightmaresLances.MAKER);
            Method config=maker.getDeclaredMethod("cfg");
            if(!config.trySetAccessible())return List.of();
            Field section=config.getReturnType().getField("Cannon");
            Class<?> type=section.getType();
            return List.of(new CannonAdapter(config,maker.getMethod("hasCannon",LivingEntity.class),section,
                type.getField("range"),type.getField("blastRadius"),type.getField("speed"),type.getField("shots"),
                type.getField("holdTicks"),type.getField("shotIntervalTicks")));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }
    private record CannonAdapter(Method config,Method hasCannon,Field section,Field range,Field radius,Field speed,Field shots,
                                  Field hold,Field interval) implements AciApi.Adapter{
        public AciApi.Role role(){return AciApi.Role.DAMAGE;}
        public int mode(){return 0;}
        public double priority(){return 58;}
        public int castTicks(Mob actor,ManasSkillInstance skill){return ((Magic)skill.getSkill()).getCastingTime(skill,actor);}
        public double range(Mob actor,ManasSkillInstance skill){
            try{
                var cfg=section.get(config.invoke(null));
                double r=range.getDouble(cfg), radiusValue=radius.getDouble(cfg), speedValue=speed.getDouble(cfg);
                int count=shots.getInt(cfg), duration=hold.getInt(cfg), gap=interval.getInt(cfg);
                return r>=2&&r<=64&&radiusValue>0&&radiusValue<=8&&speedValue>=.25&&speedValue<=20
                    &&count>=1&&count<=8&&duration>=20&&duration<=240&&gap>=1&&gap<=40?r:0;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return 0;}
        }
        public LivingEntity select(Mob actor,ManasSkillInstance skill){
            return ObjectSelectionHelper.getTargetingEntity(actor,range(actor,skill),false,true);
        }
        public boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
            try{return Settings.nightmaresMagic&&!(boolean)hasCannon.invoke(null,actor);}
            catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
        }
    }
    private NightmaresCannons(){}
}
