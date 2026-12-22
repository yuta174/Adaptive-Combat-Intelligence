package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedGravityGodOrbit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(value=AbstractSkeleton.class,remap=false)
abstract class ScopedGravityGodOrbitArrowMixin {
    @WrapOperation(method="performRangedAttack",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),require=1)
    private boolean aci$nativeSkeletonArrow(Level w,Entity arrow,Operation<Boolean> stock,LivingEntity original,float strength){
        return ScopedGravityGodOrbit.skeletonArrow(w,arrow,(LivingEntity)(Object)this,original,()->stock.call(w,arrow));
    }
}
