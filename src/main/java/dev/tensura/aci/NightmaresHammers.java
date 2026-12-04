package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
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

public final class NightmaresHammers {
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.maker.MakeHammer";
    private static final Set<String> ELEMENTS=Set.of("blood","crystal","gold","ice","sand","shadow","steel","wood");
    private static final ThreadLocal<Pending> PENDING=new ThreadLocal<>();
    private static final Map<DamageSource,Impact> IMPACTS=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Mob,Long> NEXT=Collections.synchronizedMap(new WeakHashMap<>());
    private record Pending(Mob caster,LivingEntity target,ResourceLocation skill,UUID owner,int delay){}
    private record Impact(WeakReference<Mob> caster,WeakReference<LivingEntity> target,ResourceLocation skill,UUID owner){}
    private static final class Availability {static final List<AciApi.Adapter> ADAPTER=adapter();}

    static List<AciApi.Adapter> get(ManasSkillInstance skill){
        String path=skill.getSkillId().getPath(),suffix="_make_hammer";
        if(!skill.getSkillId().getNamespace().equals("trnightmare")||!path.endsWith(suffix)
            ||!ELEMENTS.contains(path.substring(0,path.length()-suffix.length()))||!NightmaresSupport.matched()
            ||!skill.getSkill().getClass().getName().equals(TYPE))return List.of();
        return Availability.ADAPTER;
    }

    static boolean delayed(AciApi.Adapter adapter){return adapter instanceof HammerAdapter;}

    static void release(Mob caster,LivingEntity target,ManasSkillInstance skill,Runnable nativeRelease){
        if(PENDING.get()!=null||!(Availability.ADAPTER.getFirst() instanceof HammerAdapter adapter))return;
        int delay=adapter.fallTicks();
        if(delay<1)return;
        PENDING.set(new Pending(caster,target,skill.getSkillId(),Combat.owner(caster),delay));
        try{nativeRelease.run();}finally{PENDING.remove();}
    }

    public static Vec3 anchor(LivingEntity caster){
        Pending cast=PENDING.get();
        return cast!=null&&cast.caster==caster?cast.target.position():null;
    }

    public static void observeStart(LivingEntity caster,DamageSource source){
        Pending cast=PENDING.get();
        if(cast==null||caster!=cast.caster)return;
        IMPACTS.put(source,new Impact(new WeakReference<>(cast.caster),new WeakReference<>(cast.target),cast.skill,cast.owner));
        NEXT.put(cast.caster,caster.level().getGameTime()+cast.delay+2);
    }

    public static boolean allowed(DamageSource source,LivingEntity target){
        Impact impact=IMPACTS.get(source);
        if(impact==null)return true;
        Mob caster=impact.caster.get();
        return target==impact.target.get()&&caster!=null&&Objects.equals(impact.owner,Combat.owner(caster))
            &&Combat.eligibleDelayedAttack(caster,target);
    }

    public static boolean tracked(DamageSource source){return IMPACTS.containsKey(source);}

    public static void outcome(DamageSource source,LivingEntity target,float healthBefore,double spiritBefore){
        Impact impact=IMPACTS.get(source);
        if(impact==null||target!=impact.target.get())return;
        if(target.getHealth()>=healthBefore&&NightmaresLances.spiritual(target)>=spiritBefore&&target.isAlive())return;
        Mob caster=impact.caster.get();
        if(caster!=null)Combat.projectileOutcome(caster,target,impact.skill,true);
    }

    private static List<AciApi.Adapter> adapter(){
        try{
            Method config=Class.forName(NightmaresLances.MAKER).getDeclaredMethod("cfg");
            if(!config.trySetAccessible())return List.of();
            Field section=config.getReturnType().getField("Hammer");
            Class<?> type=section.getType();
            return List.of(new HammerAdapter(config,section,type.getField("aimRange"),type.getField("radius"),type.getField("fallTicks")));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }

    private record HammerAdapter(Method config,Field section,Field range,Field radius,Field fall) implements AciApi.Adapter{
        public AciApi.Role role(){return AciApi.Role.DAMAGE;}
        public int mode(){return 0;}
        public double priority(){return 64;}
        public int castTicks(Mob actor,ManasSkillInstance skill){return ((Magic)skill.getSkill()).getCastingTime(skill,actor);}
        int fallTicks(){
            try{
                int ticks=fall.getInt(section.get(config.invoke(null)));
                return ticks>=1&&ticks<=100?ticks:0;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return 0;}
        }
        public double range(Mob actor,ManasSkillInstance skill){
            try{
                Object cfg=section.get(config.invoke(null));
                double len=range.getDouble(cfg), area=radius.getDouble(cfg);
                return len>0&&len<=64&&area>=0&&area<=12&&fallTicks()>0?len:0;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return 0;}
        }
        public LivingEntity select(Mob actor,ManasSkillInstance skill){
            return ObjectSelectionHelper.getTargetingEntity(actor,range(actor,skill),false,true);
        }
        public boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
            return Settings.nightmaresMagic&&actor.level().getGameTime()>=NEXT.getOrDefault(actor,Long.MIN_VALUE);
        }
    }
    private NightmaresHammers(){}
}
