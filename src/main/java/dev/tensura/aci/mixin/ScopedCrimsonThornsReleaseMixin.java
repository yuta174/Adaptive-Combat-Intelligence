package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCrimsonThorns;
import dev.tensura.aci.ScopedHaemalCrown;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.blood.AbstractBloodRiteMagic",remap=false)
abstract class ScopedCrimsonThornsReleaseMixin {
    @WrapMethod(method="onRelease")
    private void aci$nativeRelease(ManasSkillInstance i,LivingEntity a,int held,int slot,int mode,Operation<Void> stock){
        if(ScopedHaemalCrown.enter(a,i,held,slot,mode,()->ScopedCrimsonThorns.enter(a,i,held,slot,mode)))stock.call(i,a,held,slot,mode);
    }
    @WrapOperation(method="pay",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$magicules(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedHaemalCrown.debit(a,i,mode,()->ScopedCrimsonThorns.debit(a,i,mode,()->stock.call(a,i,mode)));
    }
    @WrapOperation(method="pay",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodRite;spill(Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private void aci$verifyPaidHealth(LivingEntity a,float hp,Operation<Void> stock){
        ScopedCrimsonThorns.spill(a,hp,()->stock.call(a,hp));
    }
}
