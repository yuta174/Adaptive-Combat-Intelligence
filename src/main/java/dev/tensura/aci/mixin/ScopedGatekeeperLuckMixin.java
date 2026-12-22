package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedMagiculeResponses;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets="io.github.Memoires.mysticism.ability.skill.unique.GatekeeperSkill",remap=false)
abstract class ScopedGatekeeperLuckMixin implements ScopedMagiculeResponses.GateWoven {
    @WrapMethod(method="onTick")
    private void aci$nativeLuck(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        ScopedMagiculeResponses.gateTick(i,a,()->stock.call(i,a));
    }
    @WrapOperation(method="onTick",require=1,at=@At(value="INVOKE",
        target="Lio/github/Memoires/mysticism/ability/skill/unique/GatekeeperSkill;cleanupGates(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$guardGateCustody(@Coerce Object provider,LivingEntity actor,Operation<Void> stock,
                                      ManasSkillInstance i,LivingEntity a){
        if(ScopedMagiculeResponses.allowGateCleanup(i,actor))stock.call(provider,actor);
    }
}
