package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.dualdragon.DualDragonModeMagic;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedDualDragonForms;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=DualDragonModeMagic.class,remap=false)
abstract class ScopedDualDragonReleaseMixin {
    @WrapMethod(method="onRelease")
    private void aci$firstReleaseOnly(ManasSkillInstance i,LivingEntity a,int held,int key,int mode,Operation<Void> stock){
        if(ScopedDualDragonForms.entry(i,a,held,key,mode))stock.call(i,a,held,key,mode);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/DualDragonModeMagic;outOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private static boolean aci$providerFee(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedDualDragonForms.pay(a,i,mode,()->stock.call(a,i,mode));
    }
}
