package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.FlameBreathChannel;
import io.github.manasmods.tensura.entity.magic.breath.IceBreathProjectile;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Ice's native freeze write is outside TensuraProjectile.hitEntity. Guard at the write. */
@Mixin(value=IceBreathProjectile.class,remap=false)
abstract class ScopedIceBreathImpactMixin {
    @WrapOperation(method="hitEntity",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;setTicksFrozen(I)V"))
    private void aci$freeze(Entity victim,int ticks,Operation<Void> original){
        if(FlameBreathChannel.contact((IceBreathProjectile)(Object)this,victim))
            original.call(victim,ticks);
    }
}
