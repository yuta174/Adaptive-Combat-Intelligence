package dev.tensura.aci;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.resist.ResistSkill;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.resources.ResourceLocation;
/** Evidence is not proof of resistance. Family penalties are soft and decay after success. */
final class ResistanceLearning {
    static String family(ManasSkillInstance i){if(!i.getSkill().getClass().getName().startsWith("io.github.manasmods.tensura.ability.magic."))return null;return switch(i.getSkill().getClass().getSimpleName()){
        case "MentalCrushMagic","HypnosMagic" -> "spiritual_attack";
        case "ShadowBindMagic" -> "darkness_attack";
        case "EarthJailMagic" -> "earth_attack";
        case "FireMagic","FireBoltMagic","FireLanceMagic" -> "flame_attack";
        case "ThunderLanceMagic" -> "electricity_attack";
        case "WaterCutterMagic" -> "water_attack";
        case "WindBladeMagic","WindCutterMagic" -> "wind_attack";
        default -> null;
    };}
    static double penalty(double evidence,boolean resistance,boolean nullification){return Policy.resistancePenalty(evidence,resistance,nullification);}
    static double assess(LivingEntity target,String family,double evidence,Policy.Profile profile){
        if(!Settings.resistanceLearning||family==null||evidence>=0)return 0;
        // Only analytical mobs check registered resistance after observing a failure. No blind omniscience.
        if (profile != Policy.Profile.ANALYTICAL && profile != Policy.Profile.MANAS)
            return penalty(evidence, false, false);
        var storage = SkillAPI.getSkillsFrom(target);
        if (storage == null) return penalty(evidence, false, false);
        boolean immune = !ResistSkill.isNullificationDisabled(target.level())
            && active(storage, target, family + "_nullification");
        boolean resist = !immune && active(storage, target, family + "_resistance");
        return penalty(evidence, resist, immune);
    }

    private static boolean active(SkillStorage storage, LivingEntity target, String path) {
        var instance = storage.getSkill(ResourceLocation.fromNamespaceAndPath("tensura", path)).orElse(null);
        return instance != null && instance.getSkill() instanceof ResistSkill && instance.isToggled()
            && !instance.shouldRemove() && instance.canInteractSkill(target);
    }
}
