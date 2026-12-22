package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedMagiculeResponses;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=SkillStorage.class,remap=false)
abstract class ScopedDreamerTickMixin {
    @WrapOperation(method="tickSkills",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;canTick(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private static boolean aci$nativeRecoveryGate(ManasSkillInstance i,LivingEntity a,Operation<Boolean> stock){
        if(!ScopedMagiculeResponses.tracksRecovery(i,a))return stock.call(i,a);
        return ScopedMagiculeResponses.recovery(i,a,()->stock.call(i,a));
    }
}
