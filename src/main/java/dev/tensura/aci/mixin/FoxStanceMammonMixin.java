package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.FoxStances;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo @Mixin(targets=FoxStances.MAMMON,remap=false)
abstract class FoxStanceMammonMixin {
    @WrapMethod(method="onTick")
    private void aci$refreshNativeStance(ManasSkillInstance i,LivingEntity e,Operation<Void> stock){
        FoxStances.refresh(i,e,()->stock.call(i,e));
    }
}
