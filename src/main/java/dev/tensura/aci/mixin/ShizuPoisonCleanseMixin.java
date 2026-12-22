package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ShizuPoisonCleanse;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.unique.DegenerateSkill;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=DegenerateSkill.class,remap=false)
abstract class ShizuPoisonCleanseMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$onlySeparate(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo c){
        if(!ShizuPoisonCleanse.claim(a,i,key,mode))c.cancel();
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target=
      "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$keepNativeEntityRay(LivingEntity a,double range,boolean fluids,Operation<LivingEntity> nativeRay){
        return ShizuPoisonCleanse.pick(a,range,fluids,()->nativeRay.call(a,range,fluids));
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target=
      "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getPlayerPOVHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/ClipContext$Fluid;D)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult aci$keepNativeBlockRay(Level l,Entity a,ClipContext.Fluid fluid,double range,Operation<BlockHitResult> nativeRay){
        return ShizuPoisonCleanse.block(l,a,fluid,range,()->nativeRay.call(l,a,fluid,range));
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target=
      "Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;removePredicateEffect(Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Predicate;D)Z"))
    private boolean aci$cleanseOnlyExistingSelfAffliction(LivingEntity receiver,Predicate<Holder<MobEffect>> p,double cost,
            Operation<Boolean> nativeCall,ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ShizuPoisonCleanse.cleanse(receiver,p,cost,a,i,mode,()->nativeCall.call(receiver,p,cost));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target=
      "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$noOtherDebits(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> nativeDebit){
        // A scoped Separate self-cleanse only bills via removePredicateEffect.
        // In particular, never clear Severance added during its removal event.
        return ShizuPoisonCleanse.scoped(a)||nativeDebit.call(a,i,mode);
    }
}
