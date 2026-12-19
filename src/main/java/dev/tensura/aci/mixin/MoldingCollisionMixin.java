package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedMoldings;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Entity.class)
abstract class MoldingCollisionMixin {
    @Inject(method="push(Lnet/minecraft/world/entity/Entity;)V",at=@At("HEAD"),cancellable=true)
    private void aci$noBystanderBodyPush(Entity other,CallbackInfo ci){
        if(ScopedMoldings.collision((Entity)(Object)this,other)||dev.tensura.aci.ScopedIceEagles.collision((Entity)(Object)this,other)||dev.tensura.aci.ScopedLegacyIceDragon.collision((Entity)(Object)this,other))ci.cancel();
    }
}
