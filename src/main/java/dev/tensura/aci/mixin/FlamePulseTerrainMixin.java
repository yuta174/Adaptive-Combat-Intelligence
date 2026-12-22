package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.SpiritPulse;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.intrinsic.FlameTransformSkill;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(value=FlameTransformSkill.class,remap=false)
abstract class FlamePulseTerrainMixin {
    @WrapOperation(method="onDamageEntity",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/skill/intrinsic/FlameTransformSkill;placeFire(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/BlockPos;)V"))
    private void aci$noTerrainFromBorrowedPulse(FlameTransformSkill self,ManasSkillInstance skill,LivingEntity victim,BlockPos pos,Operation<Void> nativePlace){
        if(!SpiritPulse.suppressFireBlock(skill,victim))nativePlace.call(self,skill,victim,pos);
    }
}
