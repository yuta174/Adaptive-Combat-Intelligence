package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreCube;
import io.github.manasmods.tensura.entity.magic.barrier.DarkCubeEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=DarkCubeEntity.class,remap=false)
abstract class ScopedCoreCubeEffectMixin {
    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/barrier/DarkCubeEntity;dealDamage(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$boundDamage(DarkCubeEntity q,Entity t,Operation<Boolean> stock){
        return ScopedCoreCube.deal(q,t,()->stock.call(q,t));
    }
    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z",ordinal=1))
    private boolean aci$boundEffect(LivingEntity t,MobEffectInstance e,Operation<Boolean> stock){
        return ScopedCoreCube.effect((DarkCubeEntity)(Object)this,t,e,()->stock.call(t,e));
    }
}
