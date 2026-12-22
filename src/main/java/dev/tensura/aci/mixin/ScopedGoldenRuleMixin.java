package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedGoldenRule;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.Skill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.feature.mysticism.GilgameshSkillCore",remap=false)
public abstract class ScopedGoldenRuleMixin {
    @WrapOperation(method="onTickInSlot",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/feature/mysticism/SkillSlotHelper;isInSlot(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lio/github/manasmods/tensura/ability/skill/Skill;)Z"))
    private static boolean aci$nativeGoldenRule(LivingEntity a,ManasSkillInstance i,Skill skill,Operation<Boolean> stock){
        return ScopedGoldenRule.equipped(a,i,skill,()->stock.call(a,i,skill));
    }
}
