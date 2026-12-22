package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedFlameBurn;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=TensuraProjectile.class,remap=false)
abstract class ScopedFlameNativeBurnMixin {
    @WrapOperation(method="applyBurn",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/Entity;setRemainingFireTicks(I)V"),require=1)
    private void aci$recordExactCounter(Entity t,int ticks,Operation<Void> stock) {
        ScopedFlameBurn.nativeSet((Entity)(Object)this,t,ticks,()->stock.call(t,ticks));
    }
}
