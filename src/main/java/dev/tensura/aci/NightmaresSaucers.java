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
import java.util.concurrent.atomic.AtomicBoolean;

public final class NightmaresSaucers {
    private static final String SUFFIX="_make_saucer";
    private static final Set<String> ELEMENTS=Set.of("blood","crystal","gold","ice","sand","shadow","steel","wood");
    private static final ThreadLocal<Pending> PENDING=new ThreadLocal<>();
    private static final Map<DamageSource,Impact> IMPACTS=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Mob,Long> NEXT=Collections.synchronizedMap(new WeakHashMap<>());
    private record Pending(Mob caster,LivingEntity target,ManasSkillInstance skill,UUID owner,Flight flight){}
    private record Impact(WeakReference<Mob> caster,WeakReference<LivingEntity> target,ResourceLocation skill,
                          WeakReference<ManasSkillInstance> instance,UUID owner,double range, AtomicBoolean credited){}
    private record Flight(double range,int outbound){}
    private static final class Availability { static final List<AciApi.Adapter> ADAPTER=adapter(); }

    static List<AciApi.Adapter> get(ManasSkillInstance skill){
        var id=skill.getSkillId();
        var path=id.getPath();
        if(!id.getNamespace().equals("trnightmare")||!path.endsWith(SUFFIX)
            ||!ELEMENTS.contains(path.substring(0,path.length()-SUFFIX.length()))||!NightmaresSupport.matched()
            ||!skill.getSkill().getClass().getName().equals(NightmaresGeysers.TYPE))return List.of();
        try{
            var kind=skill.getSkill().getClass().getMethod("kind").invoke(skill.getSkill());
            return kind instanceof Enum<?> value&&value.name().equals("SAUCER")?Availability.ADAPTER:List.of();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }

    static boolean delayed(AciApi.Adapter adapter){return adapter instanceof SaucerAdapter;}

    static void release(Mob caster,LivingEntity target,ManasSkillInstance skill,Runnable nativeRelease){
        if(PENDING.get()!=null||!(Availability.ADAPTER.getFirst() instanceof SaucerAdapter adapter))return;
        var flight=adapter.flight();
        if(flight==null)return;
        PENDING.set(new Pending(caster,target,skill,Combat.owner(caster),flight));
        try{nativeRelease.run();}finally{PENDING.remove();}
    }

    public static void observeStart(LivingEntity caster,DamageSource source){
        var cast=PENDING.get();
        if(cast==null||caster!=cast.caster)return;
        IMPACTS.put(source,new Impact(new WeakReference<>(cast.caster),new WeakReference<>(cast.target),
            cast.skill.getSkillId(),new WeakReference<>(cast.skill),cast.owner,cast.flight.range,new AtomicBoolean()));
        NEXT.put(cast.caster,caster.level().getGameTime()+2L*cast.flight.outbound+2);
    }

    public static boolean tracked(DamageSource source){return IMPACTS.containsKey(source);}

    public static boolean allowed(DamageSource source,LivingEntity target){
        var impact=IMPACTS.get(source);
        if(impact==null)return true;
        Mob caster=impact.caster.get();
        if(target!=impact.target.get()||caster==null||!Objects.equals(impact.owner,Combat.owner(caster))
            ||!Combat.eligibleDelayedAttack(caster,target)||caster.distanceToSqr(target)>impact.range*impact.range
            ||!caster.hasLineOfSight(target))return false;
        var instance=impact.instance.get();
        var storage=SkillAPI.getSkillsFrom(caster);
        return instance!=null&&storage!=null&&storage.getSkill(impact.skill).orElse(null)==instance;
    }

    public static void outcome(DamageSource source,LivingEntity target,float health,double spirit){
        var impact=IMPACTS.get(source);
        if(impact==null||target!=impact.target.get())return;
        if(target.getHealth()>=health&&NightmaresLances.spiritual(target)>=spirit&&target.isAlive())return;
        Mob caster=impact.caster.get();
        if(caster!=null&&impact.credited.compareAndSet(false,true))Combat.projectileOutcome(caster,target,impact.skill,true);
    }

    private static List<AciApi.Adapter> adapter(){
        try{
            Method config=Class.forName(NightmaresLances.MAKER).getDeclaredMethod("cfg");
            if(!config.trySetAccessible())return List.of();
            Field section=config.getReturnType().getField("Saucer");
            Class<?> type=section.getType();
            return List.of(new SaucerAdapter(config,section,type.getField("range"),type.getField("radius"),type.getField("speed")));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }

    private record SaucerAdapter(Method config,Field section,Field length,Field radius,Field speed) implements AciApi.Adapter {
        public AciApi.Role role(){return AciApi.Role.DAMAGE;}
        public int mode(){return 0;}
        public double priority(){return 64;}
        public int castTicks(Mob actor,ManasSkillInstance skill){return ((Magic)skill.getSkill()).getCastingTime(skill,actor);}
        Flight flight(){
            try{
                Object cfg=section.get(config.invoke(null));
                double len=length.getDouble(cfg), spread=radius.getDouble(cfg), velocity=speed.getDouble(cfg);
                if(!(len>0&&len<=64&&spread>=0&&spread<=4&&Double.isFinite(velocity)&&velocity>0))return null;
                int outbound=Math.max(2,(int)Math.ceil(len/Math.max(.1,velocity)));
                return outbound<=80?new Flight(len,outbound):null;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
        }
        public double range(Mob actor,ManasSkillInstance skill){var f=flight();return f==null?0:f.range;}
        public LivingEntity select(Mob actor,ManasSkillInstance skill){
            var enemy=actor.getTarget();
            return enemy!=null&&actor.hasLineOfSight(enemy)?enemy:null;
        }
        public boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
            return Settings.nightmaresMagic&&actor.level().getGameTime()>=NEXT.getOrDefault(actor,Long.MIN_VALUE);
        }
    }
    private NightmaresSaucers(){}
}
