package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedSkySupport;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets=ScopedSkySupport.BUFF,remap=false)
public abstract class ScopedSkyBuffRecordMixin implements ScopedSkySupport.BuffSnapshot {
    @Shadow @Final private long[] until;
    @Shadow @Final private float[] power;
    public long aci$armorUntil(){return until[2];}
    public float aci$armorPower(){return power[2];}
}
