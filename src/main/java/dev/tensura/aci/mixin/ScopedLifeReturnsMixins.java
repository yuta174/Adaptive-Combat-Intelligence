package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedLifeReturns;
import dev.tensura.aci.ScopedFortunePurge;
import dev.tensura.aci.ScopedStatusQuo;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.Skills;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.storage.ep.IExistence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class ScopedLifeReturnsMixins {
    @Pseudo @Mixin(targets=ScopedLifeReturns.IMPL,remap=false)
    static abstract class Provider implements ScopedLifeReturns.Provider {
        @WrapMethod(method="onTick")
        private void aci$lifeReturnsOneNativeBody(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedLifeReturns.nativeBody(i,a,()->stock.call(i,a));
        }
        @WrapOperation(method="onTick",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IF)Z"))
        private boolean aci$lifeReturnsExactCost(LivingEntity a,ManasSkillInstance i,int mode,float scale,Operation<Boolean> stock){
            return ScopedLifeReturns.cost(a,i,mode,scale,()->stock.call(a,i,mode,scale));
        }
        @WrapOperation(method="onTick",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setToggled(Z)V"))
        private void aci$lifeReturnsNativeTermination(ManasSkillInstance i,boolean desired,Operation<Void> stock){
            ScopedLifeReturns.nativeOff(i,desired,()->stock.call(i,desired));
        }
        @WrapOperation(method="onTick",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;heal(F)V"))
        private void aci$lifeReturnsActualHeal(LivingEntity a,float amount,Operation<Void> stock){
            ScopedLifeReturns.providerHeal(a,amount,()->stock.call(a,amount));
        }
        @WrapOperation(method="onTick",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/storage/ep/IExistence;setSpiritualHealth(D)V"))
        private void aci$lifeReturnsPairedSpirit(IExistence ep,double value,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            ScopedLifeReturns.spirit(a,ep,value,()->stock.call(ep,value));
        }
        @WrapOperation(method="onTick",require=1,at=@At(value="INVOKE",target=
            "Lcom/github/propheticeclipse/tensurastarlight/ability/skill/unique/LifeReturnsSkill;addMasteryPoint(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$lifeReturnsActualMastery(@Coerce Object k,ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedLifeReturns.mastery(a,i,()->stock.call(k,i,a));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    static abstract class NativeHealth {
        @WrapMethod(method="heal(F)V")
        private void aci$lifeReturnsExactHealFrame(float v,Operation<Void> stock){
            ScopedLifeReturns.enterHeal((LivingEntity)(Object)this,v,()->stock.call(v));
        }
        @WrapOperation(method="heal(F)V",require=1,at=@At(value="INVOKE",target=
            "Lnet/neoforged/neoforge/event/EventHooks;onLivingHeal(Lnet/minecraft/world/entity/LivingEntity;F)F"))
        private float aci$lifeReturnsRealHealEvent(LivingEntity a,float v,Operation<Float> stock){
            return ScopedLifeReturns.event(a,v,()->stock.call(a,v));
        }
        @WrapOperation(method="heal(F)V",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
        private void aci$lifeReturnsLateActualHP(LivingEntity a,float v,Operation<Void> stock){
            ScopedLifeReturns.lateHp(a,v,()->stock.call(a,v));
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    static abstract class Schedule {
        @WrapMethod(method="tickSkills")
        private static void aci$lifeReturnsRealManasSelection(LivingEntity a,Skills b,Operation<Void> stock){
            ScopedStatusQuo.cycle(a,b,()->ScopedLifeReturns.cycle(a,b,()->stock.call(a,b)));
        }
        @WrapOperation(method="tickSkills",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;canTick(Lnet/minecraft/world/entity/LivingEntity;)Z"))
        private static boolean aci$lifeReturnsNativeCanTick(ManasSkillInstance i,LivingEntity a,Operation<Boolean> stock){
            return ScopedStatusQuo.canTick(i,a,()->ScopedLifeReturns.canTick(i,a,()->stock.call(i,a)));
        }
        @WrapOperation(method="tickSkills",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;onTick(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private static void aci$lifeReturnsNaturalManasPulse(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedStatusQuo.pulse(i,a,()->ScopedLifeReturns.scheduled(i,a,()->stock.call(i,a)));
        }
    }
    @Mixin(value=ManasSkillInstance.class,remap=false)
    static abstract class Toggle {
        @Inject(method="setToggled",require=1,at=@At("HEAD"))
        private void aci$lifeReturnsToggleOwnership(boolean desired,CallbackInfo ci){
            ScopedLifeReturns.setter((ManasSkillInstance)(Object)this,desired);
            ScopedFortunePurge.setter((ManasSkillInstance)(Object)this,desired);
        }
        @Inject(method="deserialize",require=1,at=@At("HEAD"))
        private void aci$lifeReturnsForeignRestore(CompoundTag tag,CallbackInfo ci){
            ScopedLifeReturns.restored((ManasSkillInstance)(Object)this);
            ScopedFortunePurge.restored((ManasSkillInstance)(Object)this);
        }
        @WrapOperation(method="serialize",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putBoolean(Ljava/lang/String;Z)V"))
        private void aci$lifeReturnsTransientBit(CompoundTag tag,String key,boolean value,Operation<Void> stock){
            stock.call(tag,key,ScopedLifeReturns.serialized((ManasSkillInstance)(Object)this,key,ScopedFortunePurge.serialized((ManasSkillInstance)(Object)this,key,value)));
        }
    }
    private ScopedLifeReturnsMixins(){}
}

