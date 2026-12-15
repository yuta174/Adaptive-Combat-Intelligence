package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.battlewill.utility.DiamondPathArt;
import io.github.manasmods.tensura.ability.magic.aspectual.barrier.ReinforcedBarrierMagic;
import io.github.manasmods.tensura.ability.skill.extra.DemonLordHakiSkill;
import io.github.manasmods.tensura.ability.skill.extra.MagicAuraSkill;
import io.github.manasmods.tensura.ability.skill.extra.SacredHakiSkill;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ProjectileWeaponItem;
import java.util.function.Predicate;

/** Only self inputs. The hostile mob triggers the decision and never receives the input. */
final class NativeCombatArts {
    private NativeCombatArts() {}

    private static final StandardCast.Profile COMBINED = self(0, 73, false, false,
        a -> !a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PHYSICAL_BARRIER))
          && !a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_BARRIER)));
    private static final StandardCast.Profile DIAMOND = self(0, 70, true, false,
        a -> !a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.DIAMOND_PATH)));
    private static final StandardCast.Profile AURA = self(0, 66, true, true,
        a -> !a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_AURA)));
    // Both skills use the same effect. Another press could remove an existing coat.
    private static final StandardCast.Profile COAT = self(1, 68, true, true,
        a -> !a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.HAKI_COAT)));

    private static StandardCast.Profile self(int mode, int priority, boolean press, boolean melee,
                                             Predicate<Mob> missing) {
        return new StandardCast.Profile(AciApi.Role.BUFF, mode, priority, false, true,
            (a,i) -> 1, (a,i,r) -> null, (a,t,i) -> {
                if (a != t || !VerifiedLanes.combatArt(a,i) || !missing.test(a)) return false;
                var foe = Combat.currentHostile(a);
                if (!(foe instanceof Mob) || a.distanceToSqr(foe) > (melee ? 16 : 144)
                        || melee && a.getMainHandItem().getItem() instanceof ProjectileWeaponItem) return false;
                // Combat.ready also checks both balances and the native mode cooldown.
                var skill = (TensuraSkill)i.getSkill();
                double mp = skill.getMagiculeCost(a,i,mode);
                double aura = skill.getAuraCost(a,i,mode);
                return skill instanceof DiamondPathArt ? aura > 0 && mp == 0 : mp > 0 && aura == 0;
            }, t -> null, press);
    }

    static AciApi.Adapter adapter(ManasSkillInstance i) {
        if (!Settings.nativeCombatArts || i.getSkillId() == null) return null;
        var skill = i.getSkill();
        return switch (i.getSkillId().toString()) {
            case "tensura:reinforced_barrier" -> skill.getClass() == ReinforcedBarrierMagic.class
                && i.getModes() == 3 && "reinforced_barrier.combined".equals(
                    ((ReinforcedBarrierMagic)skill).getModeId(i,0)) ? COMBINED : null;
            case "tensura:diamond_path" -> skill.getClass() == DiamondPathArt.class
                && i.getModes() == 1 ? DIAMOND : null;
            case "tensura:magic_aura" -> skill.getClass() == MagicAuraSkill.class
                && i.getModes() == 7 && "magic_aura.default".equals(
                    ((MagicAuraSkill)skill).getModeId(i,0)) ? AURA : null;
            case "tensura:sacred_haki" -> skill.getClass() == SacredHakiSkill.class
                && i.getModes() == 2 && "haki.coat".equals(
                    ((SacredHakiSkill)skill).getModeId(i,1)) ? COAT : null;
            case "tensura:demon_lord_haki" -> skill.getClass() == DemonLordHakiSkill.class
                && i.getModes() == 2 && "haki.coat".equals(
                    ((DemonLordHakiSkill)skill).getModeId(i,1)) ? COAT : null;
            default -> null;
        };
    }
}
