package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ArcaneSenseToggles;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=SkillStorage.class,remap=false)
abstract class ScopedManasPhaserTickMixin {
    @WrapOperation(method="tickSkills",require=1,
        at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;onTick(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private static void aci$nativeLearnedTick(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        ArcaneSenseToggles.phaserManasTick(a,i,()->stock.call(i,a));
    }
}
