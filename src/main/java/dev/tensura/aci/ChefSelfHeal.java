package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.ability.skill.unique.ChefSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.effect.EffectStorage;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Only the unshifted, HP-only branch. All payment and healing stay in Chef. */
enum ChefSelfHeal implements AciApi.Adapter {
    INPUT;

    static boolean matches(ManasSkillInstance i) {
        return Settings.chefSelfHeal && !Settings.legacyNativeAdapters && i.getSkillId()!=null
            && "tensura:chef".equals(i.getSkillId().toString()) && i.getSkill().getClass()==ChefSkill.class
            && i.getModes()==1 && !i.shouldRemove() && !i.isToggled();
    }

    public AciApi.Role role() { return AciApi.Role.HEAL; }
    public int mode() { return 0; }
    public boolean pressed() { return true; }
    public boolean selfOnly() { return true; }
    public double priority() { return 92; }
    public int castTicks(Mob actor, ManasSkillInstance i) { return 0; }
    public double range(Mob actor, ManasSkillInstance i) { return 1; }
    public LivingEntity select(Mob actor, ManasSkillInstance i) { return null; }

    public double estimatedMagiculeCost(Mob actor, LivingEntity target, ManasSkillInstance i, double quote) {
        // The displayed per-effect quote does not cover the HP debit. Budget the full
        // missing health before pressing, even if native conversion rounds down.
        double cost=(actor.getMaxHealth()-actor.getHealth())*60.0;
        return cost>=1 && cost<=Integer.MAX_VALUE ? Math.max(quote, Math.ceil(cost)) : Double.POSITIVE_INFINITY;
    }

    public boolean eligible(Mob actor, LivingEntity target, ManasSkillInstance i) {
        if (actor!=target || !VerifiedLanes.chefCaster(actor,i) || actor.isShiftKeyDown()
                || !(actor.getHealth()>0 && actor.getHealth()<actor.getMaxHealth()*.75f)
                || !actor.getActiveEffects().isEmpty() || SkillUtils.shouldCancelHealing(actor)) return false;
        var effects=TensuraStorages.getEffectFrom(actor);
        if (effects==null || effects.getSeveranceAmount()!=0
                || EffectStorage.getSeveranceMaxHealth(actor)!=actor.getMaxHealth()) return false;
        var cfg=ConfigRegistry.getConfig(UniqueSkillConfig.class).Chef;
        var skill=(ChefSkill)i.getSkill();
        return cfg.magiculeCostHP==60 && cfg.cooldown==5 && skill.getMagiculeCost(actor,i,0)==100
            && skill.getAuraCost(actor,i,0)==0;
    }
}
