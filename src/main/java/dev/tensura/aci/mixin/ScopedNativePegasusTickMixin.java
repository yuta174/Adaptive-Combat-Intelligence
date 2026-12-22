package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedNativeSummons;
import net.minecraft.world.entity.TamableAnimal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets={"io.github.manasmods.tensura.entity.monster.PegasusEntity","io.github.manasmods.tensura.entity.monster.BasiliskEntity","io.github.manasmods.tensura.entity.monster.HoundDogEntity","io.github.manasmods.tensura.entity.monster.AquaFrogEntity"},remap=false)
abstract class ScopedNativePegasusTickMixin {
    @Inject(method="customServerAiStep()V",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$bodyBeforeNativeBrain(CallbackInfo cb){
        var self=(TamableAnimal)(Object)this;
        if(!ScopedNativeSummons.marked(self))return;
        ScopedNativeSummons.bodyTick(self);
        if(self.isRemoved()||!self.isAlive())cb.cancel();
    }
}
