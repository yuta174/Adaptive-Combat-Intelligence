package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.BlackLightningPress;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=TensuraDamageHelper.class,remap=false)
abstract class ScopedLightningDamageMixin {
    @WrapOperation(method="hurtDouble",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=3)
    private static boolean aci$guardBothDamageComponents(Entity target,DamageSource source,float damage,Operation<Boolean> original){
        return BlackLightningPress.hurt(target,source,()->original.call(target,source,damage));
    }
    // This branch is reached only after the first native component succeeded. Don't reset its
    // i-frames or attempt the second component if a synchronous callback revoked authority.
    @Inject(method="hurtDouble",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,ordinal=0,
        target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I"),cancellable=true)
    private static void aci$preserveFirstHit(Entity target,DamageSource first,float amount,DamageSource second,float split,
                                             CallbackInfoReturnable<Boolean> cir){
        if(!BlackLightningPress.allowHurt(target,first))cir.setReturnValue(true);
    }
}
