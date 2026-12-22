package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedTimedControl;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="io.github.manasmods.tensura.effect.debuff.InfiniteImprisonmentEffect",remap=false)
abstract class ScopedTimedControlPrisonEffectMixin {
    @Inject(method="applyEffectTick",at=@At("HEAD"),cancellable=true)
    private void aci$scopePeriodicDrain(LivingEntity e,int amp,CallbackInfoReturnable<Boolean> ci){
        if(!ScopedTimedControl.periodic(e,ScopedTimedControl.PRISON))ci.setReturnValue(true);
    }
}