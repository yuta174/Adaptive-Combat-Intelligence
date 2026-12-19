package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.MysticPulse;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
import io.github.manasmods.manascore.network.api.util.Changeable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="io.github.Memoires.mysticism.ability.skill.intrinsic.ParalysisTransformSkill",remap=false)
abstract class MysticPulseMixin implements MysticPulse.Scoped {
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeCost(LivingEntity actor,ManasSkillInstance skill,int mode,Operation<Boolean> original) {
        return MysticPulse.outOfEnergy(actor,skill,mode,()->original.call(actor,skill,mode));
    }

    @Inject(method="onDamageEntity(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)V",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$oneContact(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource source,CallbackInfo cb){
        if(!MysticPulse.allow(a,i,t,0,0))cb.cancel();
    }
    @Inject(method="onDamageEntity(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;Lio/github/manasmods/manascore/network/api/util/Changeable;)Z",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$noSecondaryHit(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource source,Changeable<Float> damage,CallbackInfoReturnable<Boolean> cb){
        if(MysticPulse.blockSecondary(a,i))cb.setReturnValue(true);
    }
}
