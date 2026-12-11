package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.magic.aspectual.mental.HypnosMagic;
import io.github.manasmods.tensura.ability.magic.aspectual.mental.MentalCrushMagic;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Single-target aspects with the same native ray predicate at start and release. */
final class NativeMentalCast {
    private static final Lane HYPNOS = new Lane(true, 55);
    private static final Lane MENTAL_CRUSH = new Lane(false, 65);

    private record Lane(boolean hypnos, double priority) implements AciApi.Adapter {
        @Override public AciApi.Role role() { return AciApi.Role.CONTROL; }
        @Override public int mode() { return 0; }

        @Override public int castTicks(Mob caster, ManasSkillInstance skill) {
            return ((Magic) skill.getSkill()).getCastingTime(skill, caster);
        }

        @Override public double range(Mob caster, ManasSkillInstance skill) {
            return hypnos ? HypnosMagic.CONFIG.range : MentalCrushMagic.CONFIG.range;
        }

        @Override public LivingEntity select(Mob caster, ManasSkillInstance skill) {
            return ObjectSelectionHelper.getTargetingEntity(caster, range(caster, skill), false, true);
        }

        @Override public double estimatedMagiculeCost(Mob caster, LivingEntity target,
                                                       ManasSkillInstance skill, double nativeCost) {
            return hypnos
                ? Math.max(nativeCost, EnergyHelper.getMaxEP(target) * HypnosMagic.CONFIG.magiculeMultiplierCost)
                : nativeCost;
        }

        @Override public boolean eligible(Mob caster, LivingEntity target, ManasSkillInstance skill) {
            return target instanceof Mob mob && Combat.ordinaryMovementMob(mob)
                && Combat.currentHostile(caster) == target && !target.hasEffect(effect());
        }

        @Override public Boolean observedControl(LivingEntity target) {
            return target.hasEffect(effect());
        }

        private Holder<MobEffect> effect() {
            return TensuraMobEffects.getReference(hypnos ? TensuraMobEffects.SLEEP : TensuraMobEffects.FRAGILITY);
        }
    }

    static AciApi.Adapter adapter(ManasSkillInstance skill) {
        if (skill.getSkillId() == null || skill.getModes() != 1) return null;
        Class<?> type = skill.getSkill().getClass();
        return switch (skill.getSkillId().toString()) {
            case "tensura:hypnos" -> type == HypnosMagic.class ? HYPNOS : null;
            case "tensura:mental_crush" -> type == MentalCrushMagic.class ? MENTAL_CRUSH : null;
            default -> null;
        };
    }

    private NativeMentalCast() {}
}
