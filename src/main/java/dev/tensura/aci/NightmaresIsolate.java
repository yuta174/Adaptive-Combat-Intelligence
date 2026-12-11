package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

/** Exact synchronous Nightmares debuff; native effects and normal duration are unchanged. */
final class NightmaresIsolate {
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:isolate");
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.holy.IsolateMagic";
    private static final class Binding { static final List<AciApi.Adapter> ADAPTER=find(); }

    static List<AciApi.Adapter> get(ManasSkillInstance skill) {
        return ID.equals(skill.getSkillId())&&NightmaresSupport.matched()
            &&TYPE.equals(skill.getSkill().getClass().getName())?Binding.ADAPTER:List.of();
    }

    private static boolean target(LivingEntity target) {
        if(!(target instanceof Mob mob)||!(mob instanceof Enemy)||!Combat.ordinaryMovementMob(mob))return false;
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        return id!=null&&id.getNamespace().equals("minecraft");
    }

    private static List<AciApi.Adapter> find() {
        try {
            var isolate=BuiltInRegistries.MOB_EFFECT.getHolder(ID).orElse(null);
            var core=BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse("trnightmare:core_damage")).orElse(null);
            if(isolate==null||core==null)return List.of();
            var field=Class.forName(TYPE).getDeclaredField("CONFIG");
            if(!field.trySetAccessible())return List.of();
            var c=field.getType();
            var config=new Config(field,c.getField("range"),c.getField("rangeMastered"),c.getField("isolateDuration"),
                c.getField("isolateLevel"),c.getField("isolateLevelMastered"),c.getField("castTime"));
            return List.of(profile(config,isolate,core));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}
    }

    private static AciApi.Adapter profile(Config config,Holder<MobEffect> isolate,Holder<MobEffect> core) {
        return new StandardCast.Profile(AciApi.Role.CONTROL,0,58,false,false,
            config::safeRange,
            (caster,skill,range)->ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,caster,range,1.5,true),
            (caster,victim,skill)->Settings.nightmaresMagic&&target(victim)&&config.safeRange(caster,skill)>0
                &&!victim.hasEffect(isolate)&&!victim.hasEffect(core),
            victim->victim.hasEffect(isolate));
    }

    private record Config(Field config,Field range,Field mastered,Field duration,Field amplifier,Field masteredAmplifier,Field castTime) {
        double safeRange(Mob caster,ManasSkillInstance skill) {
            try {
                var c=config.get(null);
                boolean masteredSkill=skill.isMastered(caster);
                double reach=(masteredSkill?mastered:range).getFloat(c);
                int amp=(masteredSkill?masteredAmplifier:amplifier).getInt(c),life=duration.getInt(c),cast=castTime.getInt(c);
                return Double.isFinite(reach)&&reach>0&&reach<=16&&amp>=0&&amp<=3&&life>0&&life<=60&&cast>=0&&cast<=10
                    ?reach:0;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return 0;}
        }
    }

    private NightmaresIsolate(){}
}
