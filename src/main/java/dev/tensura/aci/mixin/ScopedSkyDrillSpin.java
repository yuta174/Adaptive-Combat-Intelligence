package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedSkyDrill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets=ScopedSkyDrill.PKG+"SkyDragonMagic$Spin",remap=false)
abstract class ScopedSkyDrillSpin implements ScopedSkyDrill.Spin {
    @Shadow @Final private LivingEntity entity;
    public LivingEntity aci$drillVictim(){return entity;}
}
