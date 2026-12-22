package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.OriginsHeldFields;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={
    "io.github.dranyas.trorigins.ability.factors.DragonFactorAbyssSkill",
    "io.github.dranyas.trorigins.ability.factors.DragonFactorEarthSkill",
    "io.github.dranyas.trorigins.ability.factors.DragonFactorFrostSkill",
    "io.github.dranyas.trorigins.ability.factors.DragonFactorScorchSkill",
    "io.github.dranyas.trorigins.ability.factors.DragonFactorStormSkill",
    "io.github.dranyas.trorigins.ability.extra.DragonSpiritHakiSkill"
},remap=false)
abstract class OriginsHeldFieldSkillMixin implements OriginsHeldFields.ScopedSkill {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(OriginsHeldFields.canPress(a,i,mode))original.call(i,a,key,mode);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> original){
        return OriginsHeldFields.enterHold(a,i,tick,mode)&&original.call(i,a,tick,mode);
    }
    @WrapMethod(method="onRelease")
    private void aci$release(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,Operation<Void> original){
        if(!OriginsHeldFields.enterRelease(a,i,mode))return;
        original.call(i,a,tick,key,mode);
        OriginsHeldFields.observeRelease(a,i,mode);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$meter(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return OriginsHeldFields.payment(a,i,mode,false,()->original.call(a,i,mode));
    }
}
