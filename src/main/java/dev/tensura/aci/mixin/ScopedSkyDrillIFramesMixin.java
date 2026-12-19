package dev.tensura.aci.mixin;

import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedGravityGodOrbit;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=TensuraDamageHelper.class,remap=false)
abstract class ScopedSkyDrillIFramesMixin {
    @WrapOperation(method="hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=3)
    private static boolean aci$orbitStillOwnsSplit(Entity target,DamageSource source,float value,Operation<Boolean> stock,
        Entity actual,DamageSource first,float amount,DamageSource second,float split){
        return ScopedGravityGodOrbit.pairWrite(target,first,second)&&stock.call(target,source,value);
    }
    @Inject(method="hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z",
        at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I"),
        require=2,cancellable=true)
    private static void aci$verifiedOwnedIFrames(Entity t,DamageSource first,float amount,DamageSource second,float split,
        CallbackInfoReturnable<Boolean> ci){
        if(!GrimoireBursts.firePairWrite(t,first)||!ScopedGravityGodOrbit.pairWrite(t,first,second))ci.setReturnValue(true);
    }
}
