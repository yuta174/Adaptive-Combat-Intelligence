package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.EndermanShadowVeil;
import io.github.manasmods.tensura.effect.ability.ShadowStepEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=ShadowStepEffect.class,remap=false)
abstract class EndermanShadowVeilEffectMixin {
    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/SubordinateHelper;presenceConcealing(Lnet/minecraft/world/entity/LivingEntity;D)V"))
    private void aci$scopedActor(LivingEntity a,double radius,Operation<Void> op){
        EndermanShadowVeil.scan(a,radius,()->op.call(a,radius));
    }
}
