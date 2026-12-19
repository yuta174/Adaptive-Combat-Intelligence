package dev.tensura.aci.mixin;

import dev.tensura.aci.ArcaneSenseToggles;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.unique.AnalystSkill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=AnalystSkill.class,remap=false)
abstract class ScopedMasteredAnalystMixin implements ArcaneSenseToggles.AnalystWoven {
    @Inject(method="onTick",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$neverTrainThroughLease(ManasSkillInstance i,LivingEntity a,CallbackInfo ci){
        if(ArcaneSenseToggles.ownsAnalystTick(a,i))ci.cancel();
    }
    @Inject(method="onPressed",at=@At("HEAD"),require=1)
    private void aci$yieldForeignAppraisal(ManasSkillInstance i,LivingEntity a,int k,int mode,CallbackInfo ci){
        ArcaneSenseToggles.foreignAnalystInput(a);
    }
    @Inject(method="onHeld",at=@At("HEAD"),require=1)
    private void aci$yieldForeignAnalysis(ManasSkillInstance i,LivingEntity a,int held,int mode,CallbackInfoReturnable<Boolean> ci){
        ArcaneSenseToggles.foreignAnalystInput(a);
    }
}
