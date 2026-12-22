package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedDarkChi;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedDarkChi.PROVIDER,remap=false)
abstract class ScopedDarkChiProviderMixin implements ScopedDarkChi.Woven {
    private static final String A="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    @WrapMethod(method="onPressed")
    private void aci$actualRaceStrike(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
        if(ScopedDarkChi.enter(i,a,key,mode))stock.call(i,a,key,mode);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/util/TRNHelper;getTargetingEntity("+A+"DZ)"+A),require=1)
    private LivingEntity aci$originalNativeSelection(LivingEntity a,double range,boolean fluids,Operation<LivingEntity> stock){
        return ScopedDarkChi.select(a,range,fluids,()->stock.call(a,range,fluids));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+A+I+"I)Z"),require=1)
    private boolean aci$singleActualAuraDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedDarkChi.debit(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/compat/tensura/LegacyTensuraDamageSources;soulConsumePiercing(Lnet/minecraft/world/entity/Entity;)"+D),require=1)
    private DamageSource aci$actualProviderSource(Entity a,Operation<DamageSource> stock){
        return ScopedDarkChi.nativeSource(a,()->stock.call(a));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=A+"hurt("+D+"F)Z",ordinal=0),require=1)
    private boolean aci$neverTakeUnadmittedExecute(LivingEntity t,DamageSource d,float raw,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
        return ScopedDarkChi.executeBranch(t,d,raw,a,()->stock.call(t,d,raw));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=A+"hurt("+D+"F)Z",ordinal=1),require=1)
    private boolean aci$regularOriginalPiercing(LivingEntity t,DamageSource d,float raw,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
        return ScopedDarkChi.hit(t,d,raw,a,()->stock.call(t,d,raw));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/compat/tensura/SkillInstanceCompat;setCooldownForInstance("+I+"I)V"),require=1)
    private void aci$actualRaceSettlement(ManasSkillInstance bill,int value,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
        ScopedDarkChi.cooldown(bill,value,a,()->stock.call(bill,value));
    }
}

@Mixin(value=SkillStorage.class,remap=false)
abstract class ScopedDarkChiNativeStoreMixin {
    @WrapOperation(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",at=@At(value="INVOKE",target=
        "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;canActivateSkill(Lnet/minecraft/world/entity/LivingEntity;I)Z"),require=1)
    private boolean aci$neverExecuteRedirectedActivation(ManasSkillInstance i,LivingEntity a,int mode,Operation<Boolean> stock){
        return ScopedDarkChi.activation(i,a,mode,()->stock.call(i,a,mode));
    }
}

