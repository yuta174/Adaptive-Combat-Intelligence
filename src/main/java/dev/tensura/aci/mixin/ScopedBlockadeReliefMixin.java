package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedBlockadeRelief;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.extra.SpacetimeManipulationSkill",remap=false)
public abstract class ScopedBlockadeReliefMixin {
    @Shadow private void autoCleanseSlotDebuffs(LivingEntity actor){throw new AssertionError();}

    // Only the stock unequipped branch reaches this instruction. Leave its cleanup intact.
    @Inject(method="onTick",require=1,at=@At(value="INVOKE",shift=At.Shift.AFTER,
        target="Lcom/github/hvnbael/trnightmare/ability/skill/extra/SpacetimeManipulationSkill;removeWarpShot(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$relief(ManasSkillInstance i,LivingEntity actor,CallbackInfo ci){
        if(ScopedBlockadeRelief.offer(this,i,actor))autoCleanseSlotDebuffs(actor);
    }
}
