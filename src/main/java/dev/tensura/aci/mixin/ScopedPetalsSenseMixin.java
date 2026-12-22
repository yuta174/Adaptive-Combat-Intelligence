package dev.tensura.aci.mixin;

import dev.tensura.aci.ArcaneSenseToggles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo @Mixin(targets={
    "org.petalsdereincarnation.petals.ability.skill.unique.EnigmaSkill",
    "org.petalsdereincarnation.petals.ability.skill.unique.PerfectEnigmaSkill"
},remap=false)
abstract class ScopedPetalsSenseMixin implements ArcaneSenseToggles.PetalsSenseWoven {}
