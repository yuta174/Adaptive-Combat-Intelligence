package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedMagiculeResponses;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo @Mixin(targets="io.github.Memoires.mysticism.ability.skill.unique.SubjugatorSkill",remap=false)
abstract class ScopedSubjugatorLoyaltyMixin implements ScopedMagiculeResponses.LoyaltyWoven {
    @WrapMethod(method="onTick")
    private void aci$loyalty(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        ScopedMagiculeResponses.loyaltyTick(i,a,()->stock.call(i,a));
    }
}
