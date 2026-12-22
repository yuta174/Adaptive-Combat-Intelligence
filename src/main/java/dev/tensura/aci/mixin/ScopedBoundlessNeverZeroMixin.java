package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedBoundlessNeverZero;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets=ScopedBoundlessNeverZero.IMPL,remap=false)
abstract class ScopedBoundlessNeverZeroMixin implements ScopedBoundlessNeverZero.ProviderWoven {
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String P="Lcom/github/hvnbael/trnightmare/ability/skill/unique/BoundlessSkill;";
    private static final String BODY="onBeingDamaged("+M+L+D+"F)Z";

    @WrapMethod(method=BODY)
    private boolean aci$exactNeverZeroBody(ManasSkillInstance i,LivingEntity actor,DamageSource source,float raw,Operation<Boolean> stock){
        return ScopedBoundlessNeverZero.provider(i,actor,source,raw,()->stock.call(i,actor,source,raw));
    }
    @WrapOperation(method=BODY,require=1,at=@At(value="INVOKE",target=P+"isNeverZeroActive("+M+L+")Z"))
    private boolean aci$nativeEmptySlotPredicate(@Coerce Object self,ManasSkillInstance i,LivingEntity actor,
            Operation<Boolean> stock,ManasSkillInstance input,LivingEntity recipient,DamageSource source,float raw){
        return ScopedBoundlessNeverZero.active(i,actor,source,raw,()->stock.call(self,i,actor));
    }
    @WrapOperation(method=BODY,require=1,at=@At(value="INVOKE",target=
        "Lcom/github/hvnbael/trnightmare/compat/tensura/LegacySkillHelper;outOfMagiculeStillConsume("+L+"D)D"))
    private double aci$exactNativePayment(LivingEntity actor,double fee,Operation<Double> stock,
            ManasSkillInstance i,LivingEntity recipient,DamageSource source,float raw){
        return ScopedBoundlessNeverZero.charge(actor,fee,i,source,raw,()->stock.call(actor,fee));
    }
    @WrapOperation(method=BODY,require=1,at=@At(value="INVOKE",ordinal=1,target=P+"ripple("+L+D+")V"))
    private void aci$paidNativeCue(@Coerce Object self,LivingEntity actor,DamageSource source,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity recipient,DamageSource original,float raw){
        if(source==original)ScopedBoundlessNeverZero.ripple(actor,source,i,()->stock.call(self,actor,source));
    }
}
