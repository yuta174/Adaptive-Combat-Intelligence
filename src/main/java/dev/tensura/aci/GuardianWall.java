package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.unique.GuardianSkill;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Native self press only. Never toggle a paid wall off or repair partial state. */
enum GuardianWall implements AciApi.Adapter {
    INPUT;

    static boolean matches(ManasSkillInstance i) {
        return Settings.ironWall && !Settings.legacyNativeAdapters && i.getSkillId()!=null
            && "tensura:guardian".equals(i.getSkillId().toString())
            && i.getSkill() instanceof GuardianSkill skill && skill.getClass()==GuardianSkill.class
            && !i.isTemporarySkill() && !i.shouldRemove() && i.getMastery()>=0 && !i.isToggled()
            && i.getModes()==2 && "guardian.iron_wall".equals(skill.getModeId(i,1));
    }

    public AciApi.Role role() { return AciApi.Role.BUFF; }
    public int mode() { return 1; }
    public boolean pressed() { return true; }
    public double priority() { return 69; }
    public int castTicks(Mob e, ManasSkillInstance i) { return 0; }
    public double range(Mob e, ManasSkillInstance i) { return 1; }
    public LivingEntity select(Mob e, ManasSkillInstance i) { return null; }

    public boolean eligible(Mob actor, LivingEntity target, ManasSkillInstance i) {
        if (actor!=target || !VerifiedLanes.wallCaster(actor,i) || i.onCoolDown(mode())) return false;
        var skill=(GuardianSkill)i.getSkill();
        var cfg=GuardianSkill.CONFIG;
        if (cfg.wallArmor!=15 || cfg.wallKnockResist!=0.4
                || skill.getMagiculeCost(actor,i,mode())!=100 || skill.getAuraCost(actor,i,mode())!=0)
            return false;
        // Both native modifiers use the skill registry ID. Payment precedes the native toggle.
        var armor=actor.getAttribute(Attributes.ARMOR);
        var resistance=actor.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        return armor!=null && resistance!=null && !armor.hasModifier(i.getSkillId())
            && !resistance.hasModifier(i.getSkillId());
    }
}
