package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedWoeRest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
@Pseudo @Mixin(targets=ScopedWoeRest.NATIVE,remap=false)
abstract class ScopedWoeRestSkillMixin implements ScopedWoeRest.Woven {}
