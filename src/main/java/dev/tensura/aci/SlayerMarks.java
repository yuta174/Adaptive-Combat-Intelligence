package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

/** A shared route for native delayed marks whose primary strike can be isolated from splash. */
public final class SlayerMarks {
    private static final String PREFIX="com.github.hvnbael.trnightmare.";
    public static final String FORMS=PREFIX+"ability.magic.slayer.SlayerForms";
    private static final String TYPE=PREFIX+"ability.magic.slayer.ArcaneSlayerSpellMagic";
    private static final Set<String> IDS=Set.of("gold_devil_verdict","gravity_dragon_meteor","space_devil_cut");
    private static final Input INPUT=new Input();
    private record Release(Mob actor,Mob target,ManasSkillInstance skill,UUID owner,long deadline){}
    private static final ThreadLocal<Release> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final Map<Object,Impact> IMPACT=new WeakHashMap<>();
    private static final class Impact {
        final WeakReference<Object> striker;
        final WeakReference<Mob> actor,target;
        final WeakReference<ManasSkillInstance> skill;
        final UUID owner;
        final long deadline;
        boolean consumed;
        Impact(Object key,Release release) {
            striker=new WeakReference<>(key);actor=new WeakReference<>(release.actor());
            target=new WeakReference<>(release.target());skill=new WeakReference<>(release.skill());
            owner=release.owner();deadline=release.deadline();
        }
    }

    static boolean matches(String id,String implementation,int modes) {
        return modes==1&&TYPE.equals(implementation)&&id!=null&&id.startsWith("trnightmare:")
            &&IDS.contains(id.substring("trnightmare:".length()));
    }
    static AciApi.Adapter adapter(ManasSkillInstance skill) {
        return Settings.slayerMarks&&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters
            &&skill.getSkillId()!=null&&matches(skill.getSkillId().toString(),skill.getSkill().getClass().getName(),skill.getModes())
            &&skill.getSkill() instanceof Magic&&StockCastOwnership.pinnedPair()
            &&Access.API!=null?INPUT:null;
    }
    static boolean delayed(AciApi.Adapter adapter){return adapter==INPUT;}
    static boolean candidate(Mob actor,ManasSkillInstance skill) {
        return adapter(skill)==INPUT&&VerifiedLanes.extendedActor(actor,skill)
            &&stockTarget(actor.getTarget())&&read(skill)!=null
            &&actor.level().getGameTime()>=NEXT.getOrDefault(actor,Long.MIN_VALUE);
    }
    private static boolean stockTarget(LivingEntity target) {
        return target instanceof Mob&&target instanceof Enemy
            &&"minecraft".equals(BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getNamespace());
    }
    static void release(Mob actor,LivingEntity target,ManasSkillInstance skill,Runnable nativeRelease) {
        if(ACTIVE.get()!=null||!candidate(actor,skill)||actor.getTarget()!=target||!(target instanceof Mob foe))return;
        var tuning=read(skill);
        if(tuning==null||INPUT.select(actor,skill)!=target)return;
        ACTIVE.set(new Release(actor,foe,skill,Combat.owner(actor),actor.level().getGameTime()+tuning.delay+2));
        try{nativeRelease.run();}finally{ACTIVE.remove();}
    }

    /** Called at the exact native mark target pick, just before provider queuing. */
    public static LivingEntity queueTarget(LivingEntity caster,LivingEntity selected,Object striker,
            LivingEntity identityCaster,ManasSkillInstance skill,int mode,float scale) {
        var release=ACTIVE.get();
        if(release==null||caster!=release.actor())return selected;
        if(caster!=identityCaster||selected!=release.target()||skill!=release.skill()||mode!=0
            ||!Float.isFinite(scale)||scale<=0||scale>64
            ||!valid(release.actor(),release.target(),skill,release.owner(),release.deadline()))return null;
        if(caster.level().getGameTime()<NEXT.getOrDefault(release.actor(),Long.MIN_VALUE))return null;
        // A native striker is a record. Remove an old equal key before insertion to retain
        // this exact weak key. Impact authorization itself always uses reference identity.
        IMPACT.remove(striker);
        IMPACT.put(striker,new Impact(striker,release));
        NEXT.put(release.actor(),release.deadline());
        return selected;
    }

    /** Runs before the provider's primary or bystander strike can apply any effect. */
    public static boolean permit(Object striker,LivingEntity target,float damage,float effectSeconds) {
        var impact=IMPACT.get(striker);
        if(impact==null||impact.striker.get()!=striker)return true;
        var actor=impact.actor.get();var foe=impact.target.get();
        if(target!=foe||impact.consumed)return false;
        impact.consumed=true;
        return actor!=null&&foe!=null&&safeDamage(damage,effectSeconds)
            &&valid(actor,foe,impact.skill.get(),impact.owner,impact.deadline);
    }

    private static boolean valid(Mob actor,Mob target,ManasSkillInstance skill,UUID owner,long deadline) {
        if(skill==null||adapter(skill)==null||!Settings.enabled||!Objects.equals(owner,Combat.owner(actor))
            ||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
            ||actor.isRemoved()||target.isRemoved()||!actor.isAlive()||!stockTarget(target)
            ||level.getEntity(actor.getUUID())!=actor||level.getEntity(target.getUUID())!=target
            ||level.getGameTime()>deadline||!Combat.eligibleDelayedAttack(actor,target)
            ||!VerifiedLanes.extendedActor(actor,skill)||actor.getTarget()!=target
            ||adapter(skill).range(actor,skill)<actor.distanceTo(target))return false;
        var storage=SkillAPI.getSkillsFrom(actor);
        return storage!=null&&storage.getSkill(skill.getSkillId()).orElse(null)==skill;
    }

    static boolean safeDamage(float damage,float effectSeconds) {
        return Float.isFinite(damage)&&damage>0&&damage<=1024
            &&Float.isFinite(effectSeconds)&&effectSeconds>=0&&effectSeconds<=60;
    }
    static boolean safeTuning(double range,double radius,double cost,int cast,int delay,int cooldown,
            float damage,float effectSeconds) {
        return range>0&&range<=48&&radius>=0&&radius<=8&&Double.isFinite(cost)&&cost>0
            &&cast>=0&&cast<=200&&delay>0&&delay<=80&&cooldown>0&&safeDamage(damage,effectSeconds);
    }
    private record Tuning(double range,int delay){}
    private static Tuning read(ManasSkillInstance skill) {
        var api=Access.API;
        if(api==null)return null;
        try{
            var spell=api.spell.invoke(skill.getSkill());
            if(!skill.getSkillId().getPath().equals(api.id.invoke(spell)))return null;
            var a=api.art.invoke(null,spell);
            if(a==null||a.getClass()!=api.strikeArt)return null;
            double range=api.range.getDouble(a);int delay=api.delay.getInt(a);
            return safeTuning(range,api.radius.getDouble(a),api.cost.getDouble(a),api.cast.getInt(a),
                delay,api.cooldown.getInt(a),api.damage.getFloat(a),api.effect.getFloat(a))?new Tuning(range,delay):null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError invalid){return null;}
    }
    private static final class Input implements AciApi.Adapter {
        public AciApi.Role role(){return AciApi.Role.DAMAGE;}
        public int mode(){return 0;}
        public double priority(){return 66;}
        public int castTicks(Mob actor,ManasSkillInstance skill){return ((Magic)skill.getSkill()).getCastingTime(skill,actor);}
        public double range(Mob actor,ManasSkillInstance skill){var t=read(skill);return t==null?0:t.range();}
        public LivingEntity select(Mob actor,ManasSkillInstance skill){
            try{return (LivingEntity)Access.API.aim.invoke(null,actor,range(actor,skill));}
            catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
        public boolean eligible(Mob actor,LivingEntity target,ManasSkillInstance skill) {
            return target==actor.getTarget()&&candidate(actor,skill);
        }
    }

    private record Access(Method spell,Method id,Method art,Method aim,Class<?> strikeArt,
            Field range,Field radius,Field cost,Field cast,Field delay,Field cooldown,Field damage,Field effect) {
        static final Access API=bind();
        static Access bind() {
            try {
                var loader=SlayerMarks.class.getClassLoader();
                var forms=Class.forName(FORMS,false,loader);
                var instance=Class.forName(TYPE,false,loader);
                var kit=Class.forName(PREFIX+"ability.magic.DragonSlayerKit",false,loader);
                var s=instance.getMethod("spell");var type=s.getReturnType();
                var strike=Class.forName(PREFIX+"config.ability.magic.NightmareSlayerArtsMagicConfig$StrikeArt",false,loader);
                return new Access(s,type.getMethod("id"),forms.getMethod("art",type),
                    kit.getMethod("lookTarget",LivingEntity.class,double.class),strike,strike.getField("range"),
                    strike.getField("radius"),strike.getField("magiculeCost"),strike.getField("castTicks"),
                    strike.getField("delayTicks"),strike.getField("cooldown"),strike.getField("damage"),
                    strike.getField("effectSeconds"));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return null;}
        }
    }

    private SlayerMarks(){}
}
