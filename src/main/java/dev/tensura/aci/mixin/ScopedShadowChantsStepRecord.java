package dev.tensura.aci.mixin;

import dev.tensura.aci.GrimoireBursts;
import org.spongepowered.asm.mixin.*;

@Pseudo @Mixin(targets=GrimoireBursts.SHADOW+"ShadowMagic$Ambush",remap=false)
public abstract class ScopedShadowChantsStepRecord implements GrimoireBursts.ShadowStepRecord {
    @Unique private GrimoireBursts.Frame aci$scope;
    @Shadow @Final long until;
    @Shadow long usedAt;
    @Shadow @Final float multiplier;
    @Shadow @Final boolean meleeOnly;
    public GrimoireBursts.Frame aci$stepScope(){return aci$scope;}
    public void aci$stepScope(GrimoireBursts.Frame f){aci$scope=f;}
    public long aci$stepUntil(){return until;}
    public long aci$stepUsedAt(){return usedAt;}
    public float aci$stepMultiplier(){return multiplier;}
    public boolean aci$stepMelee(){return meleeOnly;}
}
