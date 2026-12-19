package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.dualdragon.HybridDragon;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNightmareHybrids;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.dualdragon.HybridModeMagic",remap=false)
abstract class ScopedNightmareHybridReleaseMixin {
    @WrapMethod(method="onRelease")
    private void aci$firstRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> stock){
        if(ScopedNightmareHybrids.entry(i,a,ticks,key,mode))stock.call(i,a,ticks,key,mode);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/HybridModeMagic;outOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"),require=1)
    private static boolean aci$fee(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedNightmareHybrids.pay(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/HybridDragon;start(Lnet/minecraft/world/entity/LivingEntity;Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/HybridDragon$Hybrid;ILio/github/manasmods/manascore/skill/api/ManasSkillInstance;)V"),require=1)
    private static void aci$start(LivingEntity a,HybridDragon.Hybrid h,int life,ManasSkillInstance i,Operation<Void> stock){
        ScopedNightmareHybrids.start(a,h,life,i,()->stock.call(a,h,life,i));
    }
}
