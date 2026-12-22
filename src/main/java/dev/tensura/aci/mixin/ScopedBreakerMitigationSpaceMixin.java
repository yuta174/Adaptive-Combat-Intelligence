package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedBreakerMitigation;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedBreakerMitigation.BREAKER,remap=false)
abstract class ScopedBreakerMitigationSpaceMixin {
    @WrapOperation(method="onDamageEntity",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/skill/unique/BreakerSkill;isSpaceBreakerActive(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;)Z"))
    private boolean aci$noBorrowedSpaceOffense(ManasSkillInstance i,Operation<Boolean> stock){
        return ScopedBreakerMitigation.outgoingFlag(i,stock.call(i));
    }
    @WrapOperation(method="onToggleOff",require=3,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;remove(Ljava/lang/String;)V"))
    private void aci$preserveIndependentLimitlessSpace(CompoundTag tag,String key,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
        if(!ScopedBreakerMitigation.ownedBreakerOff(i,a))stock.call(tag,key);
    }
    @WrapOperation(method="onToggleOff",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean aci$preserveIndependentSpatialBlockade(LivingEntity target,Holder<MobEffect> effect,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
        return !ScopedBreakerMitigation.ownedBreakerOff(i,a)&&stock.call(target,effect);
    }
}
