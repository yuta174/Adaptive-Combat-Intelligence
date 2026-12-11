package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmaresQueuedFields;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=TensuraDamageHelper.class,remap=false)
public abstract class NightmaresSteelSplitMixin {
    // On native first-hit success, stop before changing vanilla's invulnerability state for the second hit.
    @Inject(method="hurtDouble",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I",opcode=Opcodes.GETFIELD),cancellable=true)
    private static void aci$afterSuccess(Entity target,DamageSource second,float secondDamage,DamageSource first,
                                         float firstDamage,CallbackInfoReturnable<Boolean> cir){
        if(!NightmaresQueuedFields.allowSplitFollowup(target,first,second))cir.setReturnValue(true);
    }
    // Native first-hit failure can jump directly to the alternative second-hit site.
    @WrapOperation(method="hurtDouble",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",ordinal=2))
    private static boolean aci$afterFailure(Entity target,DamageSource actual,float amount,Operation<Boolean> call,
                                           Entity victim,DamageSource second,float secondDamage,DamageSource first,float firstDamage){
        return NightmaresQueuedFields.allowSplitFollowup(target,first,second)&&call.call(target,actual,amount);
    }
}
