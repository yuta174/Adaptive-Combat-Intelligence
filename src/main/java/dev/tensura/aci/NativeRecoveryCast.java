package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.ability.magic.aspectual.recovery.FullRecoveryMagic;
import io.github.manasmods.tensura.ability.magic.aspectual.recovery.RecoveryMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

final class NativeRecoveryCast {
    private static final AciApi.Adapter RECOVERY = new Lane(
        () -> config().Recovery.range, () -> config().Recovery.hpHealPercentage,
        () -> config().Recovery.magiculeCost, 86);
    private static final AciApi.Adapter FULL_RECOVERY = new Lane(
        () -> config().FullRecovery.range, () -> config().FullRecovery.hpHealPercentage,
        () -> config().FullRecovery.magiculeCost, 92);

    private static AspectualMagicConfig config() {
        return ConfigRegistry.getConfig(AspectualMagicConfig.class);
    }

    private record Lane(DoubleSupplier nativeRange, Supplier<Float> fraction,
                        DoubleSupplier costPerHp, double priority) implements AciApi.Adapter {
        @Override public AciApi.Role role() { return AciApi.Role.HEAL; }
        @Override public int mode() { return 0; }
        @Override public boolean selfOnly() { return true; }

        @Override public int castTicks(Mob caster, ManasSkillInstance skill) {
            return ((Magic) skill.getSkill()).getCastingTime(skill, caster);
        }

        @Override public double range(Mob caster, ManasSkillInstance skill) {
            return nativeRange.getAsDouble();
        }

        @Override public LivingEntity select(Mob caster, ManasSkillInstance skill) {
            return ObjectSelectionHelper.getTargetingEntity(caster, range(caster, skill), false);
        }

        @Override public boolean eligible(Mob caster, LivingEntity target, ManasSkillInstance skill) {
            return target == caster;
        }

        @Override public double estimatedMagiculeCost(Mob caster, LivingEntity target,
                                                       ManasSkillInstance skill, double nativeCost) {
            float healed = Math.min(target.getMaxHealth() - target.getHealth(), fraction.get() * target.getMaxHealth());
            double price = Math.max(nativeCost, healed * costPerHp.getAsDouble());
            return healed > 0 && Double.isFinite(price) && price >= 1 && price <= Integer.MAX_VALUE
                ? (int) price : Double.POSITIVE_INFINITY;
        }
    }

    static AciApi.Adapter adapter(ManasSkillInstance skill) {
        if (skill.getSkillId() == null || skill.getModes() != 1) return null;
        Class<?> type = skill.getSkill().getClass();
        return switch (skill.getSkillId().toString()) {
            case "tensura:recovery" -> type == RecoveryMagic.class ? RECOVERY : null;
            case "tensura:full_recovery" -> type == FullRecoveryMagic.class ? FULL_RECOVERY : null;
            default -> null;
        };
    }

    private NativeRecoveryCast() {}
}
