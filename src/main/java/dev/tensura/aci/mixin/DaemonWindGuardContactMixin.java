package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.DaemonWindGuard;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.breath.WindBreathProjectile;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=WindBreathProjectile.class,remap=false)
abstract class DaemonWindGuardContactMixin {
    @WrapOperation(method="hitEntity",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/SkillHelper;pushBackFromPos(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;FD)V"))
    private void aci$assignOnlyOriginal(BlockPos from,Entity target,Entity a,ManasSkillInstance s,float power,double penalty,Operation<Void> original){
        DaemonWindGuard.push((WindBreathProjectile)(Object)this,target,()->original.call(from,target,a,s,power,penalty));
    }
}
