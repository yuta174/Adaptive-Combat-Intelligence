package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedTimedControl;
import dev.tensura.aci.ScopedAstarothPhantasmal;
import io.github.manasmods.manascore.network.api.util.Changeable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="io.github.manasmods.tensura.effect.debuff.DrowsinessEffect",remap=false)
abstract class ScopedTimedControlDrowsinessMixin {
    @Inject(method="applyEffectTick",at=@At("HEAD"),cancellable=true)
    private void aci$scopePeriodicDrowsiness(LivingEntity e,int amp,CallbackInfoReturnable<Boolean> ci){
        if(!ScopedAstarothPhantasmal.drowsyReader(e)||!ScopedTimedControl.periodic(e,ScopedTimedControl.SLEEP))ci.setReturnValue(true);
    }
    @Inject(method="onBeingDamaged",at=@At("HEAD"),cancellable=true)
    private void aci$scopeIncomingAmplification(LivingEntity e,DamageSource s,Changeable<Float> damage,CallbackInfoReturnable<Boolean> ci){
        if(!ScopedAstarothPhantasmal.drowsyReader(e)||!ScopedTimedControl.drowsyDamage(e,s))ci.setReturnValue(true);
    }
}