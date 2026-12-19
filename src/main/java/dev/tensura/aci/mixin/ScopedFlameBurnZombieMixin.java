package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedFlameBurn;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=Zombie.class,remap=false)
abstract class ScopedFlameBurnZombieMixin implements ScopedFlameBurn.RelayHook {
    @WrapOperation(method="doHurtTarget",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/Entity;igniteForSeconds(F)V"),require=1)
    private void aci$noOwnedBurnRelay(Entity target,float seconds,Operation<Void> stock) {
        if(ScopedFlameBurn.relay((Entity)(Object)this)) stock.call(target,seconds);
    }
}
