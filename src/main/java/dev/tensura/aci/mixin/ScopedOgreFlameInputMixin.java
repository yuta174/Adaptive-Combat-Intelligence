package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedFlameJails;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets=ScopedFlameJails.OGRE_SKILL,remap=false)
abstract class ScopedOgreFlameInputMixin implements ScopedFlameJails.InputHook{
    @WrapMethod(method="onHeld")
    private boolean aci$exactOgreHeld(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
        return ScopedFlameJails.nativeHold(a,i,tick,mode)&&stock.call(i,a,tick,mode);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getPlayerPOVHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/ClipContext$Fluid;D)Lnet/minecraft/world/phys/BlockHitResult;"),require=1)
    private BlockHitResult aci$exactOriginalOgreFloor(Level w,Entity a,ClipContext.Fluid f,double reach,Operation<BlockHitResult> stock,
            @Local(argsOnly=true) ManasSkillInstance i,@Local(argsOnly=true) LivingEntity holder){
        return ScopedFlameJails.ogreGround(holder,i,stock.call(w,a,f,reach));
    }
}
