package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.TouchContact;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.common.CorrosionSkill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=CorrosionSkill.class,remap=false)
abstract class CorrosionPressMixin {
    // Never expose native inventory conversion through the borrowed contact slot.
    @WrapMethod(method="onPressed")
    private void aci$excludeConversion(ManasSkillInstance skill,LivingEntity caster,int key,int mode,Operation<Void> original){
        if(!TouchContact.borrowedCorrosion(caster,skill))original.call(skill,caster,key,mode);
    }
}
