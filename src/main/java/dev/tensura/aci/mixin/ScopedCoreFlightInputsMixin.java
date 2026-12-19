package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreFlight;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={ScopedCoreFlight.A,ScopedCoreFlight.G},remap=false)
abstract class ScopedCoreFlightInputsMixin implements ScopedCoreFlight.Hook {
    @Inject(method="onHeld",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$held(ManasSkillInstance i,LivingEntity a,int held,int mode,CallbackInfoReturnable<Boolean> ci){
        if(!ScopedCoreFlight.enter(a,i,held,mode))ci.setReturnValue(false);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedCoreFlight.debit(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;resetFallDistance()V"))
    private void aci$fall(LivingEntity a,Operation<Void> stock){
        ScopedCoreFlight.fall(a,()->stock.call(a));
    }
}
