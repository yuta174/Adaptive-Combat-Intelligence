package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.WingedCatBlink;
import dev.tensura.aci.MaiSpatialBlink;
import io.github.manasmods.tensura.ability.subclass.ISpatialMovement;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=ISpatialMovement.class,remap=false)
public interface WingedCatWarpDestinationMixin{
    @WrapOperation(method="warp(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/resources/ResourceKey;)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
    private static void aci$afterNativeEvent(LivingEntity a,double x,double y,double z,Operation<Void> op){
        if(!WingedCatBlink.authorizeDestination(a,x,y,z))throw new WingedCatBlink.Declined();
        if(MaiSpatialBlink.authorizeDestination(a,x,y,z))op.call(a,x,y,z);
    }
}
