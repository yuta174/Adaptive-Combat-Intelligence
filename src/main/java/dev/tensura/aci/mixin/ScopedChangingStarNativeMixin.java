package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.skill.unique.ChangingStarSkill;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedChangingStar;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.ep.IExistence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedChangingStar.IMPL,remap=false)
abstract class ScopedChangingStarNativeMixin {
    @WrapOperation(method={"onToggleOn","onTick"},require=2,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/compat/tensura/SkillInstanceCompat;getActiveMode(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;)I"))
    private int aci$acceptActualMode(LivingEntity resolver,ManasSkillInstance skill,Operation<Integer> stock,ManasSkillInstance i,LivingEntity a){
        return ScopedChangingStar.actualMode(i,a,stock.call(resolver,skill));
    }
    @WrapOperation(method={"onToggleOn","onToggleOff"},require=6,at=@At(value="INVOKE",
        target="Lnet/minecraft/nbt/CompoundTag;putBoolean(Ljava/lang/String;Z)V"))
    private void aci$ownedRadiantNotSiblings(CompoundTag box,String key,boolean state,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
        ScopedChangingStar.marker(i,a,box,key,state,()->stock.call(box,key,state));
    }
    @WrapOperation(method="onToggleOff",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/skill/unique/ChangingStarSkill;removeIncandescentBoost(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$leaveIndependentIncandescentAlone(ChangingStarSkill impl,LivingEntity target,Operation<Void> stock,
                                                     ManasSkillInstance i,LivingEntity a){
        if(!ScopedChangingStar.preserveIncandescent(i,a))stock.call(impl,target);
    }
    @WrapOperation(method="onTouchEntity",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/skill/unique/ChangingStarSkill;isInSlot(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;)Z"))
    private boolean aci$borrowDoesNotGrantFlameOfLonging(ChangingStarSkill impl,LivingEntity a,ManasSkillInstance i,Operation<Boolean> stock){
        return !ScopedChangingStar.borrowed(i,a)&&stock.call(impl,a,i);
    }
    @WrapMethod(method="handleRadiantRestoration")
    private void aci$exactRadiantBody(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        ScopedChangingStar.radiantEntry(i,a,()->stock.call(i,a));
    }
    @WrapOperation(method="handleRadiantRestoration",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/skill/unique/ChangingStarSkill;spendMagicule(Lnet/minecraft/world/entity/LivingEntity;D)Z"))
    private boolean aci$oneStock500Debit(ChangingStarSkill impl,LivingEntity a,double cost,Operation<Boolean> stock){
        return ScopedChangingStar.debit(a,cost,()->stock.call(impl,a,cost));
    }
    @WrapOperation(method="spendMagicule",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/storage/ep/IExistence;setMagicule(D)V"))
    private void aci$genuineNativeBalanceWrite(IExistence balance,double next,Operation<Void> stock,LivingEntity a,double bill){
        ScopedChangingStar.payment(a,balance,next,()->stock.call(balance,next));
    }
    @WrapOperation(method="handleRadiantRestoration",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setToggled(Z)V"))
    private void aci$ownedInsufficientFundsStop(ManasSkillInstance i,boolean state,Operation<Void> stock,ManasSkillInstance caller,LivingEntity a){
        ScopedChangingStar.failedToggle(i,a,state,()->stock.call(i,state));
    }
    @WrapOperation(method="handleRadiantRestoration",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$oneNativeRegen(LivingEntity target,MobEffectInstance effect,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
        return target==a&&ScopedChangingStar.effect(i,a,effect,()->stock.call(target,effect));
    }
}
