package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedDevour;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.blood.DevourMagic",remap=false)
abstract class ScopedDevourNativeMixin {
    private static final String LEGACY="Lcom/github/hvnbael/trnightmare/compat/tensura/LegacySkillHelper;";
    private static final String A="Lnet/minecraft/world/entity/LivingEntity;";
    @WrapMethod(method="onRelease")
    private void aci$nativeRelease(ManasSkillInstance i,LivingEntity a,int age,int key,int mode,Operation<Void> stock){
        if(ScopedDevour.enter(a,i,age,key,mode))stock.call(i,a,age,key,mode);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+A+"Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"),require=1)
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedDevour.debit(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=LEGACY+"getTargetingEntity("+A+"DZ)"+A),require=1)
    private LivingEntity aci$selected(LivingEntity a,double range,boolean allowed,Operation<LivingEntity> stock){
        return ScopedDevour.pick(a,range,allowed,()->stock.call(a,range,allowed));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=A+"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1)
    private boolean aci$nativeBite(LivingEntity t,DamageSource src,float raw,Operation<Boolean> stock){
        return ScopedDevour.damage(t,src,raw,()->stock.call(t,src,raw));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/network/play2client/FangBiteFxPacket;send("+A+"IF)V"),require=1)
    private void aci$nativeCue(LivingEntity t,int kind,float f,Operation<Void> stock){
        ScopedDevour.effect(t,kind,f,()->stock.call(t,kind,f));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=A+"heal(F)V"),require=1)
    private void aci$nativeSelfHeal(LivingEntity a,float n,Operation<Void> stock){
        ScopedDevour.heal(a,n,()->stock.call(a,n));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=LEGACY+"learnSkill("+A+"Lio/github/manasmods/manascore/skill/api/ManasSkill;)Z"),require=1)
    private boolean aci$noLethalBranchForOwnedInput(LivingEntity a,ManasSkill i,Operation<Boolean> stock){
        return ScopedDevour.learn(a,i,()->stock.call(a,i));
    }
}

@Mixin(value=LivingEntity.class,remap=false)
abstract class ScopedDevourHealthMixin {
    @WrapMethod(method="heal(F)V")
    private void aci$matchSingleRealHeal(float v,Operation<Void> stock){
        ScopedDevour.enterHeal((LivingEntity)(Object)this,v,()->stock.call(v));
    }
    @WrapOperation(method="heal(F)V",at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/event/EventHooks;onLivingHeal(Lnet/minecraft/world/entity/LivingEntity;F)F"),require=1)
    private float aci$authenticHealingEvent(LivingEntity a,float v,Operation<Float> stock){
        return ScopedDevour.healEvent(a,v,()->stock.call(a,v));
    }
    @WrapOperation(method="heal(F)V",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"),require=1)
    private void aci$exactOriginalHealWrite(LivingEntity a,float v,Operation<Void> stock){
        ScopedDevour.healCommit(a,v,()->stock.call(a,v));
    }
}

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.event.BloodRiteHandler",remap=false)
abstract class ScopedDevourPactBoundaryMixin {
    @WrapOperation(method="onHeal",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodRite;shareHeal(Lnet/minecraft/world/entity/LivingEntity;F)V"),require=1)
    private static void aci$withholdIfOutsidePactEntered(LivingEntity a,float n,Operation<Void> stock){
        if(ScopedDevour.share(a)&&dev.tensura.aci.ScopedMysticDefenses.mayShareNativeHeal(a)
            &&dev.tensura.aci.ScopedChangingStar.mayShareNativeHeal(a)
            &&dev.tensura.aci.ScopedLifeReturns.mayShareNativeHeal(a))stock.call(a,n);
    }
}

