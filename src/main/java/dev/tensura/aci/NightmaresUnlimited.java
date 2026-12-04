package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class NightmaresUnlimited {
    private static final String SUFFIX="_make_unlimited";
    private static final Set<String> ELEMENTS=Set.of("blood","crystal","gold","ice","sand","shadow","steel","wood");
    private static final int MAX_FORMS_PER_LEVEL=12;
    private static final ThreadLocal<Pending> PENDING=new ThreadLocal<>();
    private static final Map<Object,Guard> RECORDS=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<DamageSource,Guard> STRIKES=Collections.synchronizedMap(new WeakHashMap<>());
    // A returned dimension bucket is only touched from that dimension's server thread.
    private static final Map<ServerLevel,Map<Mob,Guard>> ACTIVE=Collections.synchronizedMap(new WeakHashMap<>());
    private record Limits(double range,int duration){}
    private record Pending(Mob mob,LivingEntity foe,ManasSkillInstance skill,UUID owner,Limits limits){}
    private record Guard(WeakReference<ServerLevel> level,WeakReference<Mob> mob,WeakReference<LivingEntity> foe,WeakReference<ManasSkillInstance> instance,
                         ResourceLocation skill,UUID owner,long until,double range,AtomicBoolean observed){}
    private static final class Availability {static final List<AciApi.Adapter> ADAPTER=find();}

    static List<AciApi.Adapter> get(ManasSkillInstance skill){
        var id=skill.getSkillId();var path=id.getPath();
        if(!id.getNamespace().equals("trnightmare")||!path.endsWith(SUFFIX)
            ||!ELEMENTS.contains(path.substring(0,path.length()-SUFFIX.length()))||!NightmaresSupport.matched()
            ||!skill.getSkill().getClass().getName().equals(NightmaresGeysers.TYPE))return List.of();
        try{
            var kind=skill.getSkill().getClass().getMethod("kind").invoke(skill.getSkill());
            return kind instanceof Enum<?> v&&v.name().equals("UNLIMITED")?Availability.ADAPTER:List.of();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }

    static boolean delayed(AciApi.Adapter adapter){return adapter instanceof UnlimitedAdapter;}

    static void release(Mob actor,LivingEntity target,ManasSkillInstance skill,Runnable nativeRelease){
        if(PENDING.get()!=null||Availability.ADAPTER.isEmpty()||!(Availability.ADAPTER.getFirst() instanceof UnlimitedAdapter adapter))return;
        var limits=adapter.limits();
        if(limits==null||!adapter.eligible(actor,target,skill))return;
        PENDING.set(new Pending(actor,target,skill,Combat.owner(actor),limits));
        try{nativeRelease.run();}finally{PENDING.remove();}
    }

    private static Map<Mob,Guard> bucket(Mob caster,boolean create){
        if(!(caster.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return null;
        return create?ACTIVE.computeIfAbsent(level,k->new WeakHashMap<>()):ACTIVE.get(level);
    }

    public static void started(LivingEntity caster,DamageSource source,Object record){
        if(!(caster instanceof Mob actor))return;
        var p=PENDING.get();
        if(p==null||p.mob!=actor){
            var current=bucket(actor,false);
            if(current!=null)current.remove(actor);
            return;
        }
        var bucket=bucket(actor,true);
        if(bucket==null)return;
        var guard=new Guard(new WeakReference<>((ServerLevel)caster.level()),new WeakReference<>(actor),new WeakReference<>(p.foe),new WeakReference<>(p.skill),
            p.skill.getSkillId(),p.owner,actor.level().getGameTime()+p.limits.duration,p.limits.range,new AtomicBoolean());
        RECORDS.put(record,guard);STRIKES.put(source,guard);bucket.put(actor,guard);
    }

    private static Guard byCaster(LivingEntity caster){
        if(!(caster instanceof Mob mob))return null;var bucket=bucket(mob,false);
        return bucket==null?null:bucket.get(mob);
    }

    private static boolean valid(Mob caster,LivingEntity target,double range){
        // MakerForms.foes first gates the native recipient by threat/engagement, beyond its enemy predicate.
        return Combat.eligibleDelayedAttack(caster,target)&&caster.distanceToSqr(target)<=range*range
            &&(target instanceof Enemy||target instanceof Mob mob&&mob.getTarget()==caster
                ||caster.getLastHurtMob()==target||caster.getLastHurtByMob()==target);
    }

    private static boolean current(Guard g){
        var caster=g.mob.get();var foe=g.foe.get();
        if(caster==null||foe==null||caster.level()!=g.level.get()||caster.level().getGameTime()>=g.until||byCaster(caster)!=g
            ||!valid(caster,foe,g.range)||!Objects.equals(g.owner,Combat.owner(caster)))return false;
        var instance=g.instance.get();var storage=SkillAPI.getSkillsFrom(caster);
        return instance!=null&&storage!=null&&storage.getSkill(g.skill).orElse(null)==instance;
    }

    private static void forget(Guard guard){
        var mob=guard.mob.get();
        var level=guard.level.get();
        if(mob!=null&&level!=null&&level.getServer().isSameThread()){
            var bucket=ACTIVE.get(level);
            if(bucket!=null&&bucket.get(mob)==guard)bucket.remove(mob);
        }
    }

    public static boolean active(Object record){
        var g=RECORDS.get(record);
        if(g==null||current(g))return true;
        forget(g);
        return false;
    }

    public static boolean restricts(LivingEntity caster){return byCaster(caster)!=null;}

    public static LivingEntity candidate(LivingEntity caster,double range){
        var g=byCaster(caster);
        if(g==null||!current(g)||!(range>0&&range<=32))return null;
        var foe=g.foe.get();
        return foe!=null&&caster.distanceToSqr(foe)<=range*range?foe:null;
    }

    public static boolean tracked(DamageSource source){return STRIKES.containsKey(source);}

    public static boolean allows(DamageSource source,LivingEntity target){
        var g=STRIKES.get(source);
        return g==null||target==g.foe.get()&&current(g);
    }

    public static void outcome(DamageSource source,LivingEntity foe,float hp,double spirit){
        var g=STRIKES.get(source);
        if(g==null||foe!=g.foe.get()||(foe.getHealth()>=hp&&NightmaresLances.spiritual(foe)>=spirit&&foe.isAlive()))return;
        var caster=g.mob.get();
        if(caster!=null&&g.observed.compareAndSet(false,true))Combat.projectileOutcome(caster,foe,g.skill,true);
    }

    private static List<AciApi.Adapter> find(){
        try{
            var forms=Class.forName(NightmaresGeysers.FORMS);
            var cfg=forms.getDeclaredMethod("cfg");
            if(!cfg.trySetAccessible())return List.of();
            var section=cfg.getReturnType().getField("Unlimited");var a=section.getType();
            var busy=forms.getMethod("hasUnlimited",LivingEntity.class);
            return List.of(new UnlimitedAdapter(cfg,busy,section,a.getField("range"),a.getField("durationTicks"),
                a.getField("shotIntervalTicks"),a.getField("heavyEvery"),a.getField("heavyMultiplier")));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }

    private record UnlimitedAdapter(Method cfg,Method busy,Field section,Field range,Field duration,Field interval,Field heavyEvery,
                                    Field heavyMultiplier) implements AciApi.Adapter{
        public AciApi.Role role(){return AciApi.Role.DAMAGE;}
        public int mode(){return 0;}
        public double priority(){return 72;}
        public int castTicks(Mob e,ManasSkillInstance skill){return ((Magic)skill.getSkill()).getCastingTime(skill,e);}
        Limits limits(){
            try{
                var fields=section.get(cfg.invoke(null));int ticks=duration.getInt(fields),gap=interval.getInt(fields),heavy=heavyEvery.getInt(fields);
                double r=range.getDouble(fields);float multi=heavyMultiplier.getFloat(fields);
                return r>0&&r<=32&&ticks>0&&ticks<=120&&gap>=4&&gap<=40&&heavy>=2&&multi>=1&&multi<=4
                    &&(ticks+gap-1)/gap<=30?new Limits(r,ticks):null;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
        }
        public double range(Mob e,ManasSkillInstance skill){var l=limits();return l==null?0:l.range;}
        public LivingEntity select(Mob e,ManasSkillInstance skill){return e.getTarget();}
        public boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
            var lim=limits();if(lim==null||!valid(actor,target,lim.range))return false;
            var active=bucket(actor,false);
            if(active!=null&&active.size()>=MAX_FORMS_PER_LEVEL)return false;
            try{return !Boolean.TRUE.equals(busy.invoke(null,actor));}
            catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
        }
    }
    private NightmaresUnlimited(){}
}
