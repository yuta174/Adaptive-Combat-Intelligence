package dev.tensura.aci.mixin;
import dev.tensura.aci.GiantBatDrain;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.intrinsic.DrainSkill;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(value=DrainSkill.class,remap=false) abstract class GiantBatDrainMixin {
    @ModifyExpressionValue(method="onPressed",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$lockDrain(LivingEntity selected,ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        return GiantBatDrain.authorize(selected,skill,actor,mode);
    }
}
