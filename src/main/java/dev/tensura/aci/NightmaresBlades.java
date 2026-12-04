package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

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

public final class NightmaresBlades {
    private static final String SUFFIX="_make_twin_blades";
    private static final double ENGAGE_DISTANCE_SQR=36.0;
    private static final Set<String> ELEMENTS=Set.of("blood","crystal","gold","ice","sand","shadow","steel","wood");
    private static final ThreadLocal<Pending> PENDING=new ThreadLocal<>();
    private static final Map<Object,Tag> NATIVE_BUFFS=Collections.synchronizedMap(new WeakHashMap<>());
    private record Pending(Mob actor,ManasSkillInstance skill,UUID owner){}
    private record Tag(WeakReference<Mob> actor,WeakReference<ManasSkillInstance> skill,ResourceLocation id,UUID owner){}
    private static final class Availability { static final List<AciApi.Adapter> ADAPTER=create(); }

    static List<AciApi.Adapter> get(ManasSkillInstance skill){
        var id=skill.getSkillId();
        var path=id.getPath();
        if(!id.getNamespace().equals("trnightmare")||!path.endsWith(SUFFIX)
            ||!ELEMENTS.contains(path.substring(0,path.length()-SUFFIX.length()))||!NightmaresSupport.matched()
            ||!skill.getSkill().getClass().getName().equals(NightmaresGeysers.TYPE))return List.of();
        try{
            var kind=skill.getSkill().getClass().getMethod("kind").invoke(skill.getSkill());
            return kind instanceof Enum<?> value&&value.name().equals("TWIN_BLADES")?Availability.ADAPTER:List.of();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }

    static boolean trackedBuff(AciApi.Adapter adapter){return adapter instanceof BladeAdapter;}
    static void release(Mob actor,ManasSkillInstance skill,Runnable nativeRelease){
        if(PENDING.get()!=null||Availability.ADAPTER.isEmpty())return;
        PENDING.set(new Pending(actor,skill,Combat.owner(actor)));
        try{nativeRelease.run();}finally{PENDING.remove();}
    }

    public static void observeStart(LivingEntity actor,Object nativeState){
        var p=PENDING.get();
        if(p!=null&&p.actor==actor)
            NATIVE_BUFFS.put(nativeState,new Tag(new WeakReference<>(p.actor),new WeakReference<>(p.skill),p.skill.getSkillId(),p.owner));
    }

    public static boolean allowBonus(Object nativeState,LivingEntity victim,DamageSource cause){
        var tag=NATIVE_BUFFS.get(nativeState);
        if(tag==null)return true;
        var actor=tag.actor.get();
        if(actor==null||cause.getEntity()!=actor||!Objects.equals(tag.owner,Combat.owner(actor))
            ||!Combat.eligibleDelayedAttack(actor,victim))return false;
        var skill=tag.skill.get();
        var storage=SkillAPI.getSkillsFrom(actor);
        return skill!=null&&storage!=null&&storage.getSkill(tag.id).orElse(null)==skill;
    }

    private static List<AciApi.Adapter> create(){
        try{
            var type=Class.forName(NightmaresGeysers.FORMS);
            Method active=type.getMethod("hasBlades",LivingEntity.class);
            Method config=type.getDeclaredMethod("cfg");
            if(!config.trySetAccessible())return List.of();
            Field section=config.getReturnType().getField("TwinBlades");
            return List.of(new BladeAdapter(active,config,section,section.getType().getField("durationTicks")));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }

    private record BladeAdapter(Method active,Method config,Field section,Field duration) implements AciApi.Adapter {
        public AciApi.Role role(){return AciApi.Role.BUFF;}
        public int mode(){return 0;}
        public double priority(){return 64;}
        public double range(Mob actor,ManasSkillInstance skill){return 1;}
        public int castTicks(Mob actor,ManasSkillInstance skill){return ((Magic)skill.getSkill()).getCastingTime(skill,actor);}
        public LivingEntity select(Mob actor,ManasSkillInstance skill){return null;}
        public boolean selfOnly(){return true;}
        public boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
            if(!Settings.nightmaresMagic||target!=actor)return false;
            LivingEntity foe=actor.getTarget();
            if(foe==null||actor.distanceToSqr(foe)>ENGAGE_DISTANCE_SQR||!Combat.eligibleDelayedAttack(actor,foe))return false;
            try{
                int ticks=duration.getInt(section.get(config.invoke(null)));
                return ticks>0&&ticks<=1200&&!Boolean.TRUE.equals(active.invoke(null,actor));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
        }
    }
    private NightmaresBlades(){}
}
