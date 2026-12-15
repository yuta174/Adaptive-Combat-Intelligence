package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.unique.OppressorSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Two synchronous native presses. The existing movement adapters own modes 0 and 1. */
enum OppressorPress implements AciApi.Adapter {
    OPPRESS(2, AciApi.Role.CONTROL, 350),
    BLEVE(3, AciApi.Role.DAMAGE, 1000);

    private final int mode;
    private final AciApi.Role role;
    private final double cost;

    OppressorPress(int mode, AciApi.Role role, double cost) {
        this.mode = mode;
        this.role = role;
        this.cost = cost;
    }

    static boolean matches(ManasSkillInstance i) {
        return i.getSkillId()!=null && "tensura:oppressor".equals(i.getSkillId().toString())
            && i.getSkill() instanceof OppressorSkill skill && skill.getClass()==OppressorSkill.class
            && i.getModes()==5 && !i.isToggled() && !i.shouldRemove()
            && (i.getTag()==null || !i.getTag().getBoolean("masteryPower"))
            && "oppressor.oppress".equals(skill.getModeId(i,2))
            && "oppressor.bleve".equals(skill.getModeId(i,3));
    }

    public int mode() { return mode; }
    public AciApi.Role role() { return role; }
    public boolean pressed() { return true; }
    public double priority() { return this==OPPRESS ? 64 : 68; }
    public int castTicks(Mob actor, ManasSkillInstance i) { return 0; }

    public double range(Mob actor, ManasSkillInstance i) {
        var cfg=ConfigRegistry.getConfig(UniqueSkillConfig.class).Oppressor;
        return (this==OPPRESS ? cfg.oppressRange : cfg.bleveRange)==20 ? 20 : 0;
    }

    public LivingEntity select(Mob actor, ManasSkillInstance i) {
        double range=range(actor,i);
        if (range==0) return null;
        // Native BLEVE expands the ray by 0.2. Require the center ray to agree as well.
        var center=ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,actor,range,0,false);
        if (center==null || center!=Combat.currentHostile(actor)) return null;
        if (this==BLEVE && ObjectSelectionHelper.getTargetingEntity(
                LivingEntity.class,actor,range,0.2,false)!=center) return null;
        return center;
    }

    public boolean eligible(Mob actor, LivingEntity target, ManasSkillInstance i) {
        if (!VerifiedLanes.oppressorCaster(actor,i) || target==null || target!=Combat.currentHostile(actor)
                || i.onCoolDown(mode) || range(actor,i)==0) return false;
        var skill=(OppressorSkill)i.getSkill();
        if (skill.getMagiculeCost(actor,i,mode)!=cost || skill.getAuraCost(actor,i,mode)!=0) return false;
        double d=actor.distanceToSqr(target);
        var cfg=ConfigRegistry.getConfig(UniqueSkillConfig.class).Oppressor;
        if (this==BLEVE) return d>4 && d<=36 && cfg.bleveCooldown==10 && target.hurtTime==0;
        // Already oppressed switches native execution to a double-cost damage follow-up.
        return d>36 && d<=256 && cfg.oppressDuration==600 && cfg.oppressBurden==2
            && !target.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.OPPRESSION))
            && !target.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.BURDEN));
    }
}
