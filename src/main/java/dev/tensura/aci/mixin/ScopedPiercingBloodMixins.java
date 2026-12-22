package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedPiercingBlood;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

final class ScopedPiercingBloodMixins {
    @Pseudo @Mixin(targets=ScopedPiercingBlood.SKILL,remap=false)
    abstract static class Skill implements ScopedPiercingBlood.Woven {
        @WrapMethod(method="onHeld")
        private boolean aci$ownedHold(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
            return ScopedPiercingBlood.nativeHold(a,i,tick,mode,()->stock.call(i,a,tick,mode));
        }
        @WrapMethod(method="onRelease")
        private void aci$nativeCleanup(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,Operation<Void> stock){
            if(ScopedPiercingBlood.nativeRelease(a,i,tick,key,mode))stock.call(i,a,tick,key,mode);
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/ConvergenceMagic;consumeForPiercing(Lnet/minecraft/world/entity/LivingEntity;)I"))
        private int aci$ownedCharge(LivingEntity a,Operation<Integer> stock){
            return ScopedPiercingBlood.charges(a,()->stock.call(a));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
        private boolean aci$oneNativeDebit(LivingEntity a,double aura,double mp,Operation<Boolean> stock){
            return ScopedPiercingBlood.debit(a,aura,mp,()->stock.call(a,aura,mp));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I",opcode=Opcodes.PUTFIELD))
        private void aci$feeIFrames(LivingEntity a,int value,Operation<Void> stock){
            if(ScopedPiercingBlood.reset(a,value))stock.call(a,value);
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$requireNativeBloodFee(LivingEntity a,DamageSource source,float amount,Operation<Boolean> stock){
            return ScopedPiercingBlood.hp(a,source,amount,()->stock.call(a,source,amount));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/PiercingBloodMagic;pierce(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;IFD)V"))
        private void aci$exactPulse(@Coerce Object spell,ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode,float d,double range,Operation<Void> stock){
            ScopedPiercingBlood.pierce(w,i,a,mode,d,range,()->stock.call(spell,w,i,a,mode,d,range));
        }
        @WrapOperation(method="pierce",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private List<LivingEntity> aci$selectOriginal(ServerLevel w,Class<LivingEntity> type,AABB area,Predicate<? super LivingEntity> pred,Operation<List<LivingEntity>> stock){
            var picked=ScopedPiercingBlood.query(w,area,pred);
            return picked==null?stock.call(w,type,area,pred):picked;
        }
        @WrapOperation(method="pierce",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
        private boolean aci$nativeOriginalDamage(LivingEntity t,DamageSource d,float amount,boolean reset,Operation<Boolean> stock){
            return ScopedPiercingBlood.damage(t,d,amount,reset,()->stock.call(t,d,amount,reset));
        }
        @WrapOperation(method="pierce",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$nativeOwnedBleed(LivingEntity t,MobEffectInstance e,Entity a,Operation<Boolean> stock){
            return ScopedPiercingBlood.bleed(t,e,a,()->stock.call(t,e,a));
        }
    }

    @Pseudo @Mixin(targets=ScopedPiercingBlood.BODY,remap=false)
    abstract static class Body {
        @WrapOperation(method="fire",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$ownedBeam(ServerLevel w,Entity e,Operation<Boolean> stock,ServerLevel level,LivingEntity a,double range){
            return w==level&&ScopedPiercingBlood.spawn(w,e,a,range,()->stock.call(w,e));
        }
    }

    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
    abstract static class Split {
        @WrapOperation(method="hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FFZ)Z",require=1,
            at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private static boolean aci$ownNativeSplit(Entity t,DamageSource x,float a,DamageSource y,float b,Operation<Boolean> stock){
            return ScopedPiercingBlood.split(t,x,a,y,b,()->stock.call(t,x,a,y,b));
        }
    }
}
