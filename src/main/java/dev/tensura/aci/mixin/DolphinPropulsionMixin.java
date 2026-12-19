package dev.tensura.aci.mixin;
import dev.tensura.aci.HydraulicCast;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.common.HydraulicPropulsionSkill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=HydraulicPropulsionSkill.class,remap=false) abstract class DolphinPropulsionMixin{
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$singlePress(ManasSkillInstance i,LivingEntity a,int k,int mode,CallbackInfo ci){if(!HydraulicCast.admit(a,i,k,mode))ci.cancel();}
}
