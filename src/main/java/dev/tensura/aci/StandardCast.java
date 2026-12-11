package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Shared native release path for audited, ordinary magic; metadata is separate from execution. */
final class StandardCast {
    @FunctionalInterface
    interface Range { double get(Mob caster, ManasSkillInstance skill); }
    @FunctionalInterface
    interface Target { LivingEntity select(Mob caster, ManasSkillInstance skill, double range); }
    @FunctionalInterface
    interface Check { boolean allowed(Mob caster, LivingEntity target, ManasSkillInstance skill); }
    @FunctionalInterface
    interface Observe { Boolean applied(LivingEntity target); }

    record Profile(AciApi.Role role, int mode, double priority, boolean projectile,
                   boolean defensive, Range distance, Target target, Check check, Observe observe, boolean pressed, int fixedHeldTicks)
            implements AciApi.Adapter {
        Profile(AciApi.Role role, int mode, double priority, boolean projectile, boolean defensive,
                Range distance, Target target, Check check, Observe observe) {
            this(role, mode, priority, projectile, defensive, distance, target, check, observe, false, -1);
        }

        Profile(AciApi.Role role, int mode, double priority, boolean projectile, boolean defensive,
                Range distance, Target target, Check check, Observe observe, boolean pressed) {
            this(role, mode, priority, projectile, defensive, distance, target, check, observe, pressed, -1);
        }

        @Override public double range(Mob caster, ManasSkillInstance skill) {
            return distance.get(caster, skill);
        }

        @Override public LivingEntity select(Mob caster, ManasSkillInstance skill) {
            return target.select(caster, skill, range(caster, skill));
        }

        @Override public int castTicks(Mob caster, ManasSkillInstance skill) {
            return pressed ? 0 : fixedHeldTicks>=0 ? fixedHeldTicks : skill.getSkill() instanceof Magic magic ? magic.getCastingTime(skill, caster) : -1;
        }

        @Override public boolean eligible(Mob caster, LivingEntity victim, ManasSkillInstance skill) {
            return check.allowed(caster, victim, skill);
        }

        @Override public Boolean observedControl(LivingEntity victim) {
            return observe.applied(victim);
        }
    }

    private StandardCast() {}
}
