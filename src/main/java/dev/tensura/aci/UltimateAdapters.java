package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.data.TensuraTags;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.*;
import java.lang.reflect.*;
import java.util.*;

/** Optional, exact-version native Ultimate modes. Never grant, copy or invoke unaudited modes. */
final class UltimateAdapters {
    private static final String ASMODEUS="com.github.hvnbael.trnightmare.ability.skill.ultimate.AsmodeusSkill";
    private static final String URIEL="com.github.hvnbael.trnightmare.ability.skill.ultimate.UrielLordOfOathSkill";
    private static final String FOX_URIEL = "com.foxablazeultimate.ability.skill.uriel.UrielSkill";
    private static final int FOX_CLEANSE_MODE = 2;
    private static final ResourceLocation URIEL_SELF_BARRIER = ResourceLocation.fromNamespaceAndPath("trnightmare", "uriel_multilayer_self");
    private static final Map<Class<?>,List<AciApi.Adapter>> CACHE=new HashMap<>();
    static List<AciApi.Adapter> get(ManasSkillInstance i){
        if(i.getSkillId()==null)return List.of();String id=i.getSkillId().toString(),type=i.getSkill().getClass().getName();
        if(id.equals("trnightmare:uriel_lord_of_oath")&&type.equals(URIEL))return List.of(URIEL_BARRIER);
        if (Settings.experimentalFoxCleanse && foxCleanse(i)) return List.of(FoxCleanse.ADAPTER);
        if(!id.equals("trnightmare:asmodeus")||!type.equals(ASMODEUS))return List.of();
        return CACHE.computeIfAbsent(i.getSkill().getClass(),UltimateAdapters::create);
    }
    static boolean barrierEmpty(double amount){return Double.isFinite(amount)&&amount<=0;}
    static boolean urielBarrier(ManasSkillInstance instance) {
        return instance.getSkillId() != null && "trnightmare:uriel_lord_of_oath".equals(instance.getSkillId().toString())
            && instance.getSkill() instanceof Skill skill && URIEL.equals(skill.getClass().getName())
            && instance.getModes() == 3 && "trnightmare.uriel.universal_barrier".equals(skill.getModeId(instance, 1));
    }

    static boolean urielBarrier(AciApi.Adapter adapter) {
        return adapter == URIEL_BARRIER;
    }

    /** A repeat press removes a positive native barrier, so check again at dispatch. */
    private static final AciApi.Adapter URIEL_BARRIER = new AciApi.Adapter() {
        public AciApi.Role role() { return AciApi.Role.BUFF; }
        public int mode() { return 1; }
        public boolean pressed() { return true; }
        public boolean selfOnly() { return true; }
        public boolean defensive() { return true; }
        public double priority() { return 88; }
        public int castTicks(Mob actor, ManasSkillInstance skill) { return 0; }
        public double range(Mob actor, ManasSkillInstance skill) { return 1; }
        public LivingEntity select(Mob actor, ManasSkillInstance skill) { return null; }

        public boolean eligible(Mob actor, LivingEntity target, ManasSkillInstance skill) {
            if (target != actor || actor.isShiftKeyDown() || !urielBarrier(skill)) return false;
            boolean staged = VerifiedLanes.stagedUrielBarrier(actor, skill) && Combat.currentHostile(actor) != null;
            if (!staged && !(Settings.legacyNativeAdapters && Settings.ultimateSkills && Settings.advancedUltimate)) return false;
            var barrier = actor.getAttribute(TensuraAttributes.MULTILAYER_BARRIER);
            if (barrier == null) return false;
            var active = barrier.getModifier(URIEL_SELF_BARRIER);
            return active == null || barrierEmpty(active.amount());
        }
    };

    static boolean foxCleanse(ManasSkillInstance instance) {
        return instance.getSkillId() != null && "foxablazeultimate:uriel".equals(instance.getSkillId().toString())
            && instance.getSkill() instanceof Skill skill && FOX_URIEL.equals(skill.getClass().getName())
            && instance.getModes() == 7 && "uriel.cleanse".equals(skill.getModeId(instance, FOX_CLEANSE_MODE));
    }

    static boolean foxCleanse(AciApi.Adapter adapter) {
        return Settings.experimentalFoxCleanse && adapter == FoxCleanse.ADAPTER;
    }

    private static final class FoxCleanse {
        private static final AciApi.Adapter ADAPTER = new StandardCast.Profile(
            AciApi.Role.BUFF, FOX_CLEANSE_MODE, 82, false, true,
            (actor, skill) -> 1, (actor, skill, range) -> null,
            (actor, target, skill) -> actor == target && !actor.isShiftKeyDown()
                && VerifiedLanes.stagedFoxCleanse(actor, skill) && Combat.currentHostile(actor) instanceof Mob
                && hasSafeCleanseTarget(actor),
            target -> null, true);
    }

    private static boolean hasSafeCleanseTarget(Mob actor) {
        var interference = TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE);
        boolean harmful = false;
        for (var effect : actor.getActiveEffects()) {
            var type = effect.getEffect();
            if (!type.is(TensuraTags.MobEffects.AFFECTED_BY_LAW_MANIPULATION) && !type.equals(interference)) continue;
            // Native Cleanse removes every matching effect, including any a data pack adds.
            if (type.value().getCategory() != MobEffectCategory.HARMFUL) return false;
            harmful = true;
        }
        return harmful;
    }

    private static List<AciApi.Adapter> create(Class<?> c){try{
        Method config=c.getMethod("DefaultConfig");
        return List.of(new AciApi.Adapter(){
            public AciApi.Role role(){return AciApi.Role.HEAL;}
            public int mode(){return 3;}
            public boolean pressed(){return true;}
            public boolean selfOnly(){return true;}
            public int castTicks(Mob e,ManasSkillInstance i){return 0;}
            public double priority(){return 101;}
            public double range(Mob e,ManasSkillInstance i){return 1;}
            public LivingEntity select(Mob e,ManasSkillInstance i){return null;} // mode 3 without sneaking always selects self
            private double cost(Mob e,ManasSkillInstance i){try{Object cfg=config.invoke(i.getSkill());double v=cfg.getClass().getField(i.isMastered(e)?"magiculeCostArousalMastered":"magiculeCostArousal").getDouble(cfg);return Double.isFinite(v)&&v>0?v:Double.NaN;}catch(ReflectiveOperationException|RuntimeException ex){return Double.NaN;}}
            public double estimatedMagiculeCost(Mob e,LivingEntity t,ManasSkillInstance i,double nativeCost){return Math.max(nativeCost,Math.max(0,e.getMaxHealth()-e.getHealth())*cost(e,i));}
            public boolean eligible(Mob e,LivingEntity t,ManasSkillInstance i){var x=TensuraStorages.getExistenceFrom(e);double unit=cost(e,i);return (Settings.ultimateSkills||VerifiedLanes.asmodeus(e,i,3))&&t==e&&!e.isShiftKeyDown()&&e.getHealth()<e.getMaxHealth()*.55f&&Double.isFinite(unit)&&x!=null&&x.getMagicule()>=unit;}
        });
    }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return List.of();}}
}
