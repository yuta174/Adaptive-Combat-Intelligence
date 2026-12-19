package dev.tensura.aci.mixin;

import dev.tensura.aci.ElementalForms;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.tensura.effect.ability.MagicElementalEffect;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=MagicElementalEffect.class,remap=false)
abstract class ElementalFormDamageMixin {
    @Inject(method="onDamagingEntity",at=@At("HEAD"),cancellable=true)
    private void aci$ownOpponent(LivingEntity actor,LivingEntity target,DamageSource source,
            Changeable<Float> damage,CallbackInfoReturnable<Boolean> ci) {
        if(!ElementalForms.outgoingAllowed(actor,target))ci.setReturnValue(true);
    }
}
