package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.MaiSpatialBlink;
import io.github.manasmods.tensura.ability.skill.unique.TravelerSkill;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=TravelerSkill.class,remap=false)
abstract class TravelerInstantMotionMixin {
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getPlayerPOVHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/ClipContext$Fluid;D)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult aci$hit(Level l,Entity a,ClipContext.Fluid fluid,double range,Operation<BlockHitResult> op){
        return MaiSpatialBlink.nativeHit(a,range,op.call(l,a,fluid,range));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$debit(LivingEntity a,double aura,double mp,Operation<Boolean> op){
        return MaiSpatialBlink.debitTraveler(a,aura,mp,()->op.call(a,aura,mp));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/subclass/ISpatialMovement;warp(Lnet/minecraft/world/entity/LivingEntity;DDD)V"))
    private void aci$warp(LivingEntity a,double x,double y,double z,Operation<Void> op){
        MaiSpatialBlink.warp(a,x,y,z,()->op.call(a,x,y,z));
    }
}
