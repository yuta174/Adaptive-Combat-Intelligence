package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedNightmareHybrids;
import dev.tensura.aci.ScopedNightmareHybridStatus;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.dualdragon.HybridDragon",remap=false)
abstract class ScopedNightmareHybridEffectsMixin {
    @WrapOperation(method="start",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
    private static Object aci$bindState(Map<?,?> q,Object key,Object state,Operation<Object> stock,@Local(argsOnly=true) LivingEntity actor){
        return ScopedNightmareHybrids.put(q,key,state,actor,()->stock.call(q,key,state));
    }
    @WrapMethod(method="onAttacker")
    private static void aci$originalSpell(LivingIncomingDamageEvent e,Operation<Void> stock){
        ScopedNightmareHybrids.outgoing(e,()->stock.call(e));
    }
    @Inject(method="roar",at=@At("HEAD"),cancellable=true,require=1)
    private static void aci$noRecast(ServerLevel w,LivingEntity a,CallbackInfoReturnable<Boolean> cir){
        if(!ScopedNightmareHybrids.roar(a))cir.setReturnValue(false);
    }
    @Inject(method="onServerTick",at=@At("HEAD"),require=1)
    private static void aci$prune(ServerTickEvent.Post e,CallbackInfo ci){ScopedNightmareHybrids.prune(e.getServer());}

    @ModifyExpressionValue(method={"onServerTick","tickMeteors"},at=@At(value="INVOKE",ordinal=0,target="Ljava/util/Iterator;next()Ljava/lang/Object;"),require=2)
    private static Object aci$nativeOuterRecord(Object body,@Share("hybrid") LocalRef<Object> frame){frame.set(body);return body;}
    @ModifyExpressionValue(method="onHit",at=@At(value="INVOKE",ordinal=1,target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static List<LivingEntity> aci$miasmaSplash(List<LivingEntity> found){return ScopedNightmareHybrids.splash(found);}
    @ModifyExpressionValue(method="onServerTick",at=@At(value="INVOKE",ordinal=0,target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static List<LivingEntity> aci$abyssAura(List<LivingEntity> found,@Share("hybrid") LocalRef<Object> frame){
        return ScopedNightmareHybrids.aura(frame.get(),found);
    }
    @ModifyExpressionValue(method="onServerTick",at=@At(value="INVOKE",ordinal=1,target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static List<LivingEntity> aci$corrosionAura(List<LivingEntity> found,@Share("hybrid") LocalRef<Object> frame){
        return ScopedNightmareHybrids.aura(frame.get(),found);
    }
    @ModifyExpressionValue(method="tickMeteors",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static List<LivingEntity> aci$meteorAura(List<LivingEntity> found,@Share("hybrid") LocalRef<Object> frame){
        return ScopedNightmareHybrids.meteorTargets(frame.get(),found);
    }
    @WrapOperation(method="onServerTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"),require=1)
    private static void aci$limitedPull(LivingEntity t,double x,double y,double z,Operation<Void> stock,@Share("hybrid") LocalRef<Object> frame){
        if(ScopedNightmareHybrids.pull(frame.get(),t,x,y,z))stock.call(t,x,y,z);
    }
    @WrapOperation(method="effect",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),require=1)
    private static boolean aci$captureNativeStatus(LivingEntity t,MobEffectInstance effect,Operation<Boolean> stock){
        return ScopedNightmareHybridStatus.nativeAdd(t,effect,()->stock.call(t,effect));
    }
    @WrapOperation(method="onHit",at=@At(value="INVOKE",ordinal=0,target="Lnet/minecraft/world/entity/LivingEntity;heal(F)V"),require=1)
    private static void aci$limitedDrain(LivingEntity caster,float amount,Operation<Void> stock){
        if(ScopedNightmareHybrids.drainHeal(caster,amount))stock.call(caster,amount);
    }
    @WrapOperation(method="onHit",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/HybridDragon;effect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;FI)V"),require=10)
    private static void aci$nativeHitEffect(LivingEntity t,Holder<MobEffect> effect,float seconds,int amp,Operation<Void> stock){
        ScopedNightmareHybrids.hitEffect(t,effect,seconds,amp,()->stock.call(t,effect,seconds,amp));
    }
    @WrapOperation(method="onServerTick",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/HybridDragon;effect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;FI)V"),require=1)
    private static void aci$nativeAuraEffect(LivingEntity t,Holder<MobEffect> effect,float seconds,int amp,Operation<Void> stock,@Share("hybrid") LocalRef<Object> frame){
        ScopedNightmareHybrids.auraEffect(frame.get(),t,effect,seconds,amp,()->stock.call(t,effect,seconds,amp));
    }
    @WrapOperation(method="tickMeteors",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/HybridDragon;effect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;FI)V"),require=1)
    private static void aci$nativeMeteorEffect(LivingEntity t,Holder<MobEffect> effect,float seconds,int amp,Operation<Void> stock,@Share("hybrid") LocalRef<Object> frame){
        ScopedNightmareHybrids.meteorEffect(frame.get(),t,effect,seconds,amp,()->stock.call(t,effect,seconds,amp));
    }
    @WrapOperation(method="onHit",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/HybridDragon;meteor(Lnet/minecraft/server/level/ServerLevel;Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/HybridDragon$Active;Lnet/minecraft/world/entity/LivingEntity;)V"),require=1)
    private static void aci$actualMeteorOrigin(ServerLevel w,@Coerce Object active,LivingEntity t,Operation<Void> stock){
        ScopedNightmareHybrids.meteor(w,active,t,()->stock.call(w,active,t));
    }
    @WrapOperation(method="tickMeteors",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/HybridDragon$Active;hurt(Lnet/minecraft/world/entity/LivingEntity;F)Z"),require=1)
    private static boolean aci$actualImpactOrigin(@Coerce Object active,LivingEntity t,float damage,Operation<Boolean> stock,
            @Share("hybrid") LocalRef<Object> frame){
        return ScopedNightmareHybrids.meteorHurt(frame.get(),active,t,damage,()->stock.call(active,t,damage));
    }
    @WrapOperation(method="meteor",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$queuedMeteor(List<?> q,Object body,Operation<Boolean> stock){
        return ScopedNightmareHybrids.enqueueMeteor(q,body,()->stock.call(q,body));
    }
}
