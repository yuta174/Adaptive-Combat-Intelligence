package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.water.HealingWatersMagic;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.NativeRecoveryPulses;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.water.HealingWatersMagic",remap=false)
abstract class ScopedRecoveryWatersMixin {
    @ModifyExpressionValue(method="onHeld",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<LivingEntity> aci$recoveryRecipients(List<LivingEntity> candidates,@Local(argsOnly=true) LivingEntity caster,
            @Local(argsOnly=true) ManasSkillInstance i,@Local(argsOnly=true,ordinal=1) int mode){
        return NativeRecoveryPulses.restrict(NativeRecoveryPulses.WATERS,candidates,caster,i,mode);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/water/HealingWatersMagic;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;DD)Z"))
    private boolean aci$nativeDebit(HealingWatersMagic self,LivingEntity caster,ManasSkillInstance i,double ap,double mp,Operation<Boolean> orig){
        return NativeRecoveryPulses.outOfEnergy(NativeRecoveryPulses.WATERS,caster,i,ap,mp,()->orig.call(self,caster,i,ap,mp));
    }
}
