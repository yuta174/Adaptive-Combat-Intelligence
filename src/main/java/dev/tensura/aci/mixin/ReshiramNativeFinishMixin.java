package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.MysticismBreathRoutes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets="io.github.Memoires.mysticism.ability.skill.unique.ReshiramSkill",remap=false)
abstract class ReshiramNativeFinishMixin {
    @WrapMethod(method="onRelease")
    private void aci$finishOnlyHeld(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> stock){
        if(MysticismBreathRoutes.enterFinish(a,i,key,mode))stock.call(i,a,ticks,key,mode);
    }
}
