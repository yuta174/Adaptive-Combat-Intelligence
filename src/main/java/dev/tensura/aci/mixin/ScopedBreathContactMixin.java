package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.FlameBreathChannel;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.breath.BreathEntity;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=TensuraProjectile.class,remap=false)
abstract class ScopedBreathContactMixin {
    @Unique private static boolean aci$allowed(TensuraProjectile p,Entity t){
        return !(p instanceof BreathEntity b)||FlameBreathChannel.contact(b,t);
    }
    @WrapOperation(method="hitEntity",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/TensuraProjectile;applyBurn(Lnet/minecraft/world/entity/Entity;)V"))
    private void aci$burn(TensuraProjectile p,Entity t,Operation<Void> original){
        if(aci$allowed(p,t))original.call(p,t);
    }
    @WrapOperation(method="hitEntity",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/TensuraProjectile;dealDamage(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$damage(TensuraProjectile p,Entity t,Operation<Boolean> original){
        return aci$allowed(p,t)&&original.call(p,t);
    }
    @WrapOperation(method="hitEntity",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/TensuraProjectile;applyMobEffects(Lnet/minecraft/world/entity/LivingEntity;)Z"),require=2)
    private boolean aci$effect(TensuraProjectile p,LivingEntity t,Operation<Boolean> original){
        return aci$allowed(p,t)&&original.call(p,t);
    }
    @WrapOperation(method="hitEntity",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/TensuraProjectile;knockBack(Lnet/minecraft/world/entity/Entity;)V"))
    private void aci$push(TensuraProjectile p,Entity t,Operation<Void> original){
        if(aci$allowed(p,t))original.call(p,t);
    }
}
