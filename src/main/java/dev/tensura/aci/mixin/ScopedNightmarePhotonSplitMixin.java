package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNightmareBodies;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
abstract class ScopedNightmarePhotonSplitMixin {
    @WrapOperation(method="hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FFZ)Z",
        require=3,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$exactSplitVictim(LivingEntity t,DamageSource d,float v,Operation<Boolean> stock){
        return dev.tensura.aci.ScopedCrushingGravity.writes(t,d)&&ScopedNightmareBodies.late(t,d)&&stock.call(t,d,v);
    }
    @WrapOperation(method="hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FFZ)Z",
        require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private static void aci$resetOnlyOriginal(LivingEntity t,int v,Operation<Void> stock,
            LivingEntity expected,DamageSource d,float hit,float split,boolean mode){
        if(t==expected&&dev.tensura.aci.ScopedCrushingGravity.writes(t,d)&&ScopedNightmareBodies.late(t,d))stock.call(t,v);
    }
}
