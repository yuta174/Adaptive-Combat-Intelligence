package dev.tensura.aci.mixin;
import dev.tensura.aci.AquaFrogRain;
import dev.tensura.aci.Combat;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.water.AcidRainMagic;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(value=AcidRainMagic.class,remap=false)
abstract class AquaFrogRainCastMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$nestedPress(ManasSkillInstance i,LivingEntity a,int slot,int mode,CallbackInfo ci){
        if(Combat.rainBusy(a))ci.cancel();
    }
    @Inject(method="onHeld",at=@At("HEAD"),cancellable=true)
    private void aci$held(ManasSkillInstance i,LivingEntity a,int tick,int mode,CallbackInfoReturnable<Boolean> ci){
        if(!AquaFrogRain.enterHeld(a,i,tick,mode))ci.setReturnValue(false);
    }
    @Inject(method="onRelease",at=@At("HEAD"),cancellable=true)
    private void aci$release(ManasSkillInstance i,LivingEntity a,int tick,int slot,int mode,CallbackInfo ci){
        if(!AquaFrogRain.enterRelease(a,i,mode))ci.cancel();
    }
}
