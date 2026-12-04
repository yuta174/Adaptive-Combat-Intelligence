package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.data.TensuraEntityTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

public final class NightmaresPrisons {
    private static final String SUFFIX="_make_prison";
    private static final Set<String> ELEMENTS=Set.of("blood","crystal","gold","ice","sand","shadow","steel","wood");
    private static final long GRACE=100;
    private static final ThreadLocal<Pending> PENDING=new ThreadLocal<>();
    private static final Map<Object,Tag> TRACKED=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<LivingEntity,Long> NEXT=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<LivingEntity,Tag> RECENT=Collections.synchronizedMap(new WeakHashMap<>());
    private record Pending(Mob caster,LivingEntity target,ManasSkillInstance skill,UUID owner,Limits limits){}
    private record Limits(double range,int duration){}
    private record Tag(WeakReference<Mob> caster,WeakReference<LivingEntity> target,WeakReference<ManasSkillInstance> instance,
                       ResourceLocation skill,UUID owner,long started,long until,double range){}
    private static final class Availability { static final List<AciApi.Adapter> ADAPTER=find(); }

    static List<AciApi.Adapter> get(ManasSkillInstance skill){
        var id=skill.getSkillId();
        var path=id.getPath();
        if(!id.getNamespace().equals("trnightmare")||!path.endsWith(SUFFIX)
            ||!ELEMENTS.contains(path.substring(0,path.length()-SUFFIX.length()))||!NightmaresSupport.matched()
            ||!skill.getSkill().getClass().getName().equals(NightmaresGeysers.TYPE))return List.of();
        try{
            var kind=skill.getSkill().getClass().getMethod("kind").invoke(skill.getSkill());
            return kind instanceof Enum<?> value&&value.name().equals("PRISON")?Availability.ADAPTER:List.of();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }

    static boolean trackedControl(AciApi.Adapter adapter){return adapter instanceof PrisonAdapter;}
    static void release(Mob caster,LivingEntity target,ManasSkillInstance skill,Runnable nativeRelease){
        if(PENDING.get()!=null||Availability.ADAPTER.isEmpty()||!(Availability.ADAPTER.getFirst() instanceof PrisonAdapter adapter))return;
        var limits=adapter.limits();
        if(limits==null||!adapter.eligible(caster,target,skill))return;
        PENDING.set(new Pending(caster,target,skill,Combat.owner(caster),limits));
        try{nativeRelease.run();}finally{PENDING.remove();}
    }

    public static LivingEntity aim(LivingEntity caster,LivingEntity nativeTarget){
        var cast=PENDING.get();
        if(cast==null||cast.caster!=caster)return nativeTarget;
        return nativeTarget==cast.target&&valid(cast.caster,nativeTarget,cast.limits.range)?nativeTarget:null;
    }

    public static void started(LivingEntity caster,Object record){
        var cast=PENDING.get();
        if(cast==null||cast.caster!=caster)return;
        long now=caster.level().getGameTime(), until=now+cast.limits.duration;
        var tag=new Tag(new WeakReference<>(cast.caster),new WeakReference<>(cast.target),new WeakReference<>(cast.skill),
            cast.skill.getSkillId(),cast.owner,now,until,cast.limits.range);
        TRACKED.put(record,tag);RECENT.put(cast.target,tag);NEXT.put(cast.target,until+GRACE);
    }

    public static boolean active(Object nativeRecord){
        var tag=TRACKED.get(nativeRecord);
        if(tag==null)return true;
        var caster=tag.caster.get();var target=tag.target.get();
        if(caster==null||target==null||caster.level().getGameTime()>=tag.until||!valid(caster,target,tag.range)
            ||!Objects.equals(tag.owner,Combat.owner(caster)))return false;
        var instance=tag.instance.get(); var storage=SkillAPI.getSkillsFrom(caster);
        return instance!=null&&storage!=null&&storage.getSkill(tag.skill).orElse(null)==instance;
    }

    private static boolean ordinary(LivingEntity target){
        return target instanceof Mob mob&&BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals("minecraft")
            &&!mob.getType().is(TensuraEntityTags.NO_FORCED_MOVE)&&Combat.ordinaryMovementMob(mob);
    }

    private static boolean valid(Mob caster,LivingEntity target,double range){
        return ordinary(target)&&Combat.eligibleDelayedAttack(caster,target)&&caster.distanceToSqr(target)<=range*range;
    }

    private static List<AciApi.Adapter> find(){
        try{
            Class<?> forms=Class.forName(NightmaresGeysers.FORMS);
            Method config=forms.getDeclaredMethod("cfg"),aim=forms.getDeclaredMethod("aimed",ServerLevel.class,LivingEntity.class,double.class);
            Method prisoned=forms.getMethod("prisoned",LivingEntity.class);
            if(!config.trySetAccessible()||!aim.trySetAccessible())return List.of();
            Field section=config.getReturnType().getField("Prison");
            var fields=section.getType();
            return List.of(new PrisonAdapter(config,aim,prisoned,section,fields.getField("range"),fields.getField("durationTicks"),fields.getField("pulseTicks")));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }

    private record PrisonAdapter(Method config,Method aim,Method prisoned,Field section,Field distance,Field duration,
                                 Field pulse) implements AciApi.Adapter {
        public AciApi.Role role(){return AciApi.Role.CONTROL;}
        public int mode(){return 0;}
        public double priority(){return 65;}
        public int castTicks(Mob e,ManasSkillInstance skill){return ((Magic)skill.getSkill()).getCastingTime(skill,e);}
        Limits limits(){
            try{
                var s=section.get(config.invoke(null));double range=distance.getDouble(s);
                int ticks=duration.getInt(s), spacing=pulse.getInt(s);
                return range>0&&range<=32&&ticks>0&&ticks<=120&&spacing>=10&&spacing<=120?new Limits(range,ticks):null;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
        }
        public double range(Mob caster,ManasSkillInstance skill){var limits=limits();return limits==null?0:limits.range;}
        public LivingEntity select(Mob caster,ManasSkillInstance skill){
            try{return caster.level() instanceof ServerLevel l?(LivingEntity)aim.invoke(null,l,caster,range(caster,skill)):null;}
            catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
        }
        public boolean eligible(Mob caster,LivingEntity target,ManasSkillInstance skill){
            var limits=limits();
            if(limits==null||!valid(caster,target,limits.range)||target.level().getGameTime()<NEXT.getOrDefault(target,Long.MIN_VALUE))return false;
            try{return !Boolean.TRUE.equals(prisoned.invoke(null,target));}
            catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
        }
        public Boolean observedControl(LivingEntity target){
            var tag=RECENT.get(target);
            return tag!=null&&tag.started==target.level().getGameTime();
        }
    }
    private NightmaresPrisons(){}
}
