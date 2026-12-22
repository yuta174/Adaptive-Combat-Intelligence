package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreInstantMove;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=ScopedCoreInstantMove.IMPL,remap=false)
public abstract class ScopedCoreInstantMoveMixin implements ScopedCoreInstantMove.Hook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo cb){
        if(!ScopedCoreInstantMove.enter(a,i,key,mode))cb.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$aura(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedCoreInstantMove.debit(a,i,mode,()->original.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getPlayerPOVHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/ClipContext$Fluid;D)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult aci$ray(Level w,Entity a,ClipContext.Fluid fluid,double reach,Operation<BlockHitResult> original){
        return ScopedCoreInstantMove.nativeRay(w,a,fluid,reach,()->original.call(w,a,fluid,reach));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;resetFallDistance()V"))
    private void aci$reset(LivingEntity a,Operation<Void> original){
        ScopedCoreInstantMove.fallDistance(a,()->original.call(a));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
    private void aci$move(LivingEntity a,double x,double y,double z,Operation<Void> original){
        ScopedCoreInstantMove.teleport(a,x,y,z,()->original.call(a,x,y,z));
    }
}
