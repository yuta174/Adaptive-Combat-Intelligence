package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.projectile.Projectile;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

public final class NightmaresRamparts {
    private static final String SUFFIX="_make_rampart";
    private static final Set<String> ELEMENTS=Set.of("blood","crystal","gold","ice","sand","shadow","steel","wood");
    private static final ThreadLocal<Pending> PENDING=new ThreadLocal<>();
    private static final Map<Object,Guard> GUARDS=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Mob,Guard> LATEST=Collections.synchronizedMap(new WeakHashMap<>());
    private record Pending(Mob caster,LivingEntity foe,ManasSkillInstance skill,UUID owner,int duration){}
    private record Guard(WeakReference<Mob> caster,WeakReference<LivingEntity> foe,WeakReference<ManasSkillInstance> slot,
                         ResourceLocation id,UUID owner,long until){}
    private static final class Availability {static final List<AciApi.Adapter> ADAPTER=find();}

    static List<AciApi.Adapter> get(ManasSkillInstance skill){
        var id=skill.getSkillId();
        var path=id.getPath();
        if(!id.getNamespace().equals("trnightmare")||!path.endsWith(SUFFIX)
            ||!ELEMENTS.contains(path.substring(0,path.length()-SUFFIX.length()))||!NightmaresSupport.matched()
            ||!skill.getSkill().getClass().getName().equals(NightmaresGeysers.TYPE))return List.of();
        try{
            var kind=skill.getSkill().getClass().getMethod("kind").invoke(skill.getSkill());
            return kind instanceof Enum<?> v&&v.name().equals("RAMPART")?Availability.ADAPTER:List.of();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }

    static boolean trackedBuff(AciApi.Adapter adapter){return adapter instanceof RampartAdapter;}
    static void release(Mob caster,ManasSkillInstance skill,Runnable nativeRelease){
        if(PENDING.get()!=null||Availability.ADAPTER.isEmpty()||!(Availability.ADAPTER.getFirst() instanceof RampartAdapter adapter))return;
        var foe=caster.getTarget();
        int duration=adapter.safeDuration();
        if(duration<=0||!adapter.eligible(caster,caster,skill)||!valid(caster,foe))return;
        PENDING.set(new Pending(caster,foe,skill,Combat.owner(caster),duration));
        try{nativeRelease.run();}finally{PENDING.remove();}
    }

    public static void created(LivingEntity caster,Object record){
        var p=PENDING.get();
        if(p==null||p.caster!=caster)return;
        var state=new Guard(new WeakReference<>(p.caster),new WeakReference<>(p.foe),new WeakReference<>(p.skill),
            p.skill.getSkillId(),p.owner,caster.level().getGameTime()+p.duration);
        GUARDS.put(record,state);LATEST.put(p.caster,state);
    }

    private static boolean valid(Mob caster,LivingEntity foe){
        return foe instanceof RangedAttackMob&&Combat.eligibleDelayedAttack(caster,foe)
            &&caster.distanceToSqr(foe)>=25&&caster.distanceToSqr(foe)<=256;
    }

    private static boolean active(Guard state){
        var caster=state.caster.get();var foe=state.foe.get();
        if(caster==null||foe==null||caster.level().getGameTime()>=state.until||!valid(caster,foe)
            ||!Objects.equals(Combat.owner(caster),state.owner))return false;
        var slot=state.slot.get();var storage=SkillAPI.getSkillsFrom(caster);
        return slot!=null&&storage!=null&&storage.getSkill(state.id).orElse(null)==slot;
    }

    public static boolean active(Object record){
        var state=GUARDS.get(record);
        return state==null||active(state);
    }

    public static boolean allowProjectile(Object record,Projectile projectile){
        var state=GUARDS.get(record);
        if(state==null)return true;
        var foe=state.foe.get();
        return foe!=null&&projectile.getOwner()==foe&&active(state);
    }

    public static boolean allowPush(Object record){
        return !GUARDS.containsKey(record);
    }

    private static List<AciApi.Adapter> find(){
        try{
            var forms=Class.forName(NightmaresGeysers.FORMS);
            Method cfg=forms.getDeclaredMethod("cfg");
            if(!cfg.trySetAccessible())return List.of();
            Field section=cfg.getReturnType().getField("Rampart");
            var fields=section.getType();
            return List.of(new RampartAdapter(cfg,section,fields.getField("durationTicks"),fields.getField("length"),
                fields.getField("height"),fields.getField("distance")));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return List.of();}
    }

    private record RampartAdapter(Method config,Field section,Field duration,Field length,Field height,Field offset)
        implements AciApi.Adapter {
        public AciApi.Role role(){return AciApi.Role.BUFF;}
        public int mode(){return 0;}
        public double priority(){return 73;}
        public double range(Mob actor,ManasSkillInstance skill){return 1;}
        public int castTicks(Mob actor,ManasSkillInstance skill){return ((Magic)skill.getSkill()).getCastingTime(skill,actor);}
        public LivingEntity select(Mob actor,ManasSkillInstance skill){return null;}
        public boolean faceFoeForSelf(){return true;}
        public boolean selfOnly(){return true;}
        public boolean defensive(){return true;}
        public boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill){
            var guard=LATEST.get(actor);
            return actor==target&&valid(actor,actor.getTarget())&&(guard==null||!active(guard))&&safeDuration()>0;
        }
        int safeDuration(){
            try{
                var u=section.get(config.invoke(null));
                int time=duration.getInt(u);
                double len=length.getDouble(u),y=height.getDouble(u),d=offset.getDouble(u);
                return time>0&&time<=300&&len>0&&len<=16&&y>0&&y<=6&&d>0&&d<=6?time:0;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return 0;}
        }
    }
    private NightmaresRamparts(){}
}
