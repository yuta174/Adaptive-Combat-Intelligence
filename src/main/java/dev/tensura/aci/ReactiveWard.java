package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.aspectual.barrier.ReinforcedBarrierMagic;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Respond to a classified hit with one native mastered self-cast. */
enum ReactiveWard implements AciApi.Adapter {
    MAGIC(1), PHYSICAL(2);

    private final int mode;
    ReactiveWard(int mode) { this.mode=mode; }

    static boolean matches(ManasSkillInstance i) {
        return !Settings.legacyNativeAdapters && i.getSkillId()!=null
            && "tensura:reinforced_barrier".equals(i.getSkillId().toString())
            && i.getSkill() instanceof ReinforcedBarrierMagic spell
            && spell.getClass()==ReinforcedBarrierMagic.class && i.getModes()==3 && !i.shouldRemove()
            && "reinforced_barrier.magic".equals(spell.getModeId(i,1))
            && "reinforced_barrier.physic".equals(spell.getModeId(i,2));
    }

    public AciApi.Role role() { return AciApi.Role.BUFF; }
    public int mode() { return mode; }
    public double priority() { return 84; }
    public boolean defensive() { return true; }
    public boolean selfOnly() { return true; }
    public double range(Mob actor, ManasSkillInstance i) { return 1; }
    public LivingEntity select(Mob actor, ManasSkillInstance i) { return null; }

    public int castTicks(Mob actor, ManasSkillInstance i) {
        return ((ReinforcedBarrierMagic)i.getSkill()).getCastingTime(i,actor);
    }

    public boolean eligible(Mob actor, LivingEntity target, ManasSkillInstance i) {
        if (target!=actor || !VerifiedLanes.wardCaster(actor,i) || i.onCoolDown(mode)
                || actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_BARRIER))
                || actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PHYSICAL_BARRIER))) return false;
        var spell=(ReinforcedBarrierMagic)i.getSkill();
        if (spell.nextMode(actor,i,0,this==PHYSICAL)!=mode
                || !(spell.getMagiculeCost(actor,i,mode)>0) || spell.getAuraCost(actor,i,mode)!=0) return false;
        var foe=Combat.currentHostile(actor);
        if (foe==null) return false;
        var hit=actor.getLastDamageSource();
        if (!Combat.wardThreat(actor,foe,this,i,hit)) return false;
        if (hit==null) return true; // Only an admitted hold can outlive its hit record.
        if (hit.getEntity()!=foe) return false;
        boolean magic=TensuraDamageHelper.isTensuraMagic(hit);
        boolean physical=TensuraDamageHelper.isPhysicalAttack(hit);
        return magic!=physical && (this==MAGIC ? magic : physical);
    }
}
