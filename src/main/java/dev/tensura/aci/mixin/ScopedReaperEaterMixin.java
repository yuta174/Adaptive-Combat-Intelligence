package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSoulOffense;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedSoulOffense.REAPER,remap=false)
abstract class ScopedReaperEaterMixin implements ScopedSoulOffense.EaterHook {
    @WrapMethod(method="onPressed")
    private void aci$exactLearnedEater(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
        ScopedSoulOffense.eater(i,a,key,mode,()->stock.call(i,a,key,mode));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$onlyOriginal(LivingEntity a,double range,boolean parts,Operation<LivingEntity> stock){
        return ScopedSoulOffense.target(a,stock.call(a,range,parts));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$nativeCurrentOpposingEpFee(LivingEntity a,double ap,double mp,Operation<Boolean> stock){
        return ScopedSoulOffense.payEater(a,ap,mp,()->stock.call(a,ap,mp));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$exactNativeEaterAttack(LivingEntity t,DamageSource d,float raw,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
        return ScopedSoulOffense.damage(a,t,d,raw,()->stock.call(t,d,raw));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;getEPGain(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)D"))
    private double aci$realOriginalGain(LivingEntity t,LivingEntity a,Operation<Double> stock){
        return ScopedSoulOffense.eaterGain(t,a,()->stock.call(t,a));
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;gainMagicule(Lnet/minecraft/world/entity/LivingEntity;DLio/github/manasmods/tensura/util/EnergyHelper$GainType;)V"))
    private void aci$ordinaryOrActuallyDrainedNativeCredit(LivingEntity a,double n,EnergyHelper.GainType type,Operation<Void> stock){
        ScopedSoulOffense.eatCredit(a,n,type,()->stock.call(a,n,type));
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putBoolean(Ljava/lang/String;Z)V"))
    private void aci$realOriginalSpecies(CompoundTag tag,String key,boolean on,Operation<Void> stock){
        ScopedSoulOffense.trackFood(tag,key,on,()->stock.call(tag,key,on));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/nbt/CompoundTag;put(Ljava/lang/String;Lnet/minecraft/nbt/Tag;)Lnet/minecraft/nbt/Tag;"))
    private Tag aci$commitOnlyNativeEatenList(CompoundTag tag,String key,Tag value,Operation<Tag> stock){
        return ScopedSoulOffense.attachFood(tag,key,value,()->stock.call(tag,key,value));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;drainEnergy(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;DZLio/github/manasmods/tensura/util/EnergyHelper$DrainType;Lio/github/manasmods/tensura/util/EnergyHelper$GainType;)Z"))
    private boolean aci$originalFirstSpeciesActualDrain(LivingEntity t,Entity a,double n,boolean flag,EnergyHelper.DrainType d,EnergyHelper.GainType g,Operation<Boolean> stock){
        return ScopedSoulOffense.eatDrain(t,a,n,flag,d,g,()->stock.call(t,a,n,flag,d,g));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/storage/ep/IExistence;setSkippingEPDrop(Z)V"))
    private void aci$skipOnlyActuallyDrainedOriginal(IExistence state,boolean flag,Operation<Void> stock){
        ScopedSoulOffense.skipNativeDrop(state,flag,()->stock.call(state,flag));
    }
}
