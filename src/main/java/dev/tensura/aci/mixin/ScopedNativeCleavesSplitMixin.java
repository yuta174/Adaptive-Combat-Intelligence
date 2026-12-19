package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeCleaves;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
abstract class ScopedNativeCleavesSplitMixin {
    @WrapOperation(method="hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FFZ)Z",require=3,
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$recheckSplit(LivingEntity t,DamageSource d,float n,Operation<Boolean> op){
        return ScopedNativeCleaves.splitWrite(t,d)&&dev.tensura.aci.ScopedLuminSword.splitWrite(t,d)&&op.call(t,d,n);
    }
}
