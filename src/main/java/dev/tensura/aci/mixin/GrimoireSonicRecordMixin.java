package dev.tensura.aci.mixin;

import dev.tensura.aci.GrimoireBursts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire$Resonant",remap=false)
abstract class GrimoireSonicRecordMixin implements GrimoireBursts.ResonanceRecord {
    @Shadow private int hits;
    @Unique private GrimoireBursts.Frame aci$resonance;
    public GrimoireBursts.Frame aci$resonance(){return aci$resonance;}
    public void aci$resonance(GrimoireBursts.Frame f){aci$resonance=f;}
    public int aci$hits(){return hits;}
}
