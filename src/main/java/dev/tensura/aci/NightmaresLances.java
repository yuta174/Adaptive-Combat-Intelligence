package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** Scope the native delayed Make Lance volley to the AI's original target. */
public final class NightmaresLances {
    public static final String MAKER="com.github.hvnbael.trnightmare.ability.magic.maker.MakerMagic";
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.maker.MakeLance";
    private static final Set<String> ELEMENTS=Set.of("blood","crystal","gold","ice","sand","shadow","steel","wood");
    private static final WeakHashMap<DamageSource,Volley> SOURCES=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NO_OVERLAP=new WeakHashMap<>();
    private static final class Volley{
        final WeakReference<Mob> caster;
        final WeakReference<LivingEntity> target;
        final UUID owner;
        final ResourceLocation skill;
        final Vec3 direction;
        boolean observedDamage;
        Volley(Pending cast){
            caster=new WeakReference<>(cast.caster);
            target=new WeakReference<>(cast.target);
            owner=Combat.owner(cast.caster);
            skill=cast.skill;
            direction=cast.caster.getLookAngle();
        }
    }
    private record Pending(Mob caster, LivingEntity target, ResourceLocation skill){}
    private static Pending pending;

    public interface SourceAccess { DamageSource aci$source(); }
    public interface ImpactAccess extends SourceAccess { LivingEntity aci$target(); }

    private static final class Availability { static final List<AciApi.Adapter> ADAPTER=adapter(); }
    static List<AciApi.Adapter> get(ManasSkillInstance skill){
        String path=skill.getSkillId().getPath(), suffix="_make_lance";
        if(!skill.getSkillId().getNamespace().equals("trnightmare")||!path.endsWith(suffix)
            || !ELEMENTS.contains(path.substring(0,path.length()-suffix.length()))||!NightmaresSupport.matched()
            || !skill.getSkill().getClass().getName().equals(TYPE))return List.of();
        return Availability.ADAPTER;
    }
    static boolean delayed(AciApi.Adapter adapter){return adapter instanceof LanceAdapter;}
    static void release(Mob caster,LivingEntity target,ManasSkillInstance skill,AciApi.Adapter adapter,Runnable nativeRelease){
        if(!delayed(adapter)){nativeRelease.run();return;}
        if(pending!=null)return;
        pending=new Pending(caster,target,skill.getSkillId());
        try{nativeRelease.run();}finally{pending=null;}
    }

    // Called from the native startVolley before its first shot is queued.
    public static void observeStart(LivingEntity caster,DamageSource source){
        Pending token=pending;
        if(token==null||token.caster!=caster)return;
        SOURCES.put(source,new Volley(token));
        // Vanilla native cooldown may be very short. Do not stack multiple native volleys per actor.
        if(caster.level() instanceof ServerLevel level){
            int bounded=Availability.ADAPTER.getFirst() instanceof LanceAdapter a?a.overlapTicks():60;
            NO_OVERLAP.put(token.caster,level.getGameTime()+bounded);
        }
    }

    public static Vec3 direction(LivingEntity caster,SourceAccess nativeVolley){
        Volley volley=SOURCES.get(nativeVolley.aci$source());
        return volley==null?caster.getLookAngle():volley.direction;
    }

    public static LivingEntity impactTarget(ImpactAccess shot){
        LivingEntity target=shot.aci$target();
        Volley volley=SOURCES.get(shot.aci$source());
        if(volley==null)return target;
        return allowed(volley,target)?target:null;
    }

    private static boolean allowed(Volley volley,LivingEntity target){
        Mob actor=volley.caster.get();
        return target!=null && target==volley.target.get() && actor!=null
            && Objects.equals(volley.owner,Combat.owner(actor)) && Combat.eligibleDelayedAttack(actor,target);
    }

    public static boolean tracked(DamageSource source){return SOURCES.containsKey(source);}

    public static void outcome(DamageSource source,LivingEntity target,float healthBefore,double spiritBefore){
        Volley volley=SOURCES.get(source);
        if(volley==null||volley.observedDamage||target!=volley.target.get())return;
        if(target.getHealth()>=healthBefore&&spiritual(target)>=spiritBefore&&target.isAlive())return;
        // Record one real success, not failures caused by this same volley’s native invulnerability frames.
        volley.observedDamage=true;
        Mob actor=volley.caster.get();
        if(actor!=null)Combat.projectileOutcome(actor,target,volley.skill,true);
    }

    public static double spiritual(LivingEntity target){
        var existence=io.github.manasmods.tensura.storage.TensuraStorages.getExistenceFrom(target);
        return existence==null?0:existence.getSpiritualHealth();
    }

    private static List<AciApi.Adapter> adapter(){
        try{
            Class<?> maker=Class.forName(MAKER);
            Method config=maker.getDeclaredMethod("cfg");
            if(!config.trySetAccessible())return List.of();
            Field section=config.getReturnType().getField("Lance");
            Class<?> type=section.getType();
            return List.of(new LanceAdapter(config,section,type.getField("range"),type.getField("speed"),
                type.getField("lances"),type.getField("intervalTicks"),type.getField("fanDegrees")));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError error){return List.of();}
    }

    private record LanceAdapter(Method config,Field section,Field range,Field speed,Field shots,Field interval,Field fan) implements AciApi.Adapter{
        public AciApi.Role role(){return AciApi.Role.DAMAGE;}
        public int mode(){return 0;}
        public double priority(){return 65;}
        public int castTicks(Mob actor,ManasSkillInstance skill){return ((Magic)skill.getSkill()).getCastingTime(skill,actor);}
        public double range(Mob actor,ManasSkillInstance skill){
            try{
                Object cfg=section.get(config.invoke(null));
                double len=range.getDouble(cfg), pace=speed.getDouble(cfg), angle=fan.getDouble(cfg);
                int count=shots.getInt(cfg), delay=interval.getInt(cfg);
                return len>0&&len<=48&&Double.isFinite(pace)&&pace>=.1
                    &&count>=1&&count<=8&&delay>=0&&delay<=20&&Double.isFinite(angle)&&Math.abs(angle)<=30?len:0;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError error){return 0;}
        }
        int overlapTicks(){
            try{
                Object cfg=section.get(config.invoke(null));
                return Math.max(40,(shots.getInt(cfg)-1)*Math.max(0,interval.getInt(cfg))
                    +(int)Math.ceil(range.getDouble(cfg)/Math.max(.1,speed.getDouble(cfg)))+2);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError error){return 60;}
        }
        public LivingEntity select(Mob actor,ManasSkillInstance skill){
            return ObjectSelectionHelper.getTargetingEntity(actor,range(actor,skill),false,true);
        }
        public boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
            return Settings.nightmaresMagic && actor.level().getGameTime()>=NO_OVERLAP.getOrDefault(actor,Long.MIN_VALUE);
        }
    }
    private NightmaresLances(){}
}
