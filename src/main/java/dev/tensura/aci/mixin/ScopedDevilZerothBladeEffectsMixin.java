package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.*;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedDevilZerothDefenses;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts",remap=false)
abstract class ScopedDevilZerothBladeEffectsMixin{
    @WrapOperation(method="forgeBlade",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
    private static Object aci$exactBlade(Map<?,?> m,Object id,Object body,Operation<Object> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        return ScopedDevilZerothDefenses.bladeAdd(m,id,body,k,()->stock.call(m,id,body));
    }
    @WrapOperation(method="forgeBlade",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts;applyReach(Lnet/minecraft/world/entity/LivingEntity;D)V"),require=1)
    private static void aci$ownNativeReach(LivingEntity a,double amount,Operation<Void> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        ScopedDevilZerothDefenses.nativeReach(a,amount,k,()->stock.call(a,amount));
    }
    @WrapOperation(method="onMelee",at=@At(value="INVOKE",ordinal=1,target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$ownNativeMelee(List<?> q,Object body,Operation<Boolean> stock,LivingEntity a,LivingEntity t,float raw){
        return ScopedDevilZerothDefenses.nativePending(q,body,a,t,raw,()->stock.call(q,body));
    }
    @Inject(method="tick",at=@At("HEAD"),require=1)
    private static void aci$expireExactBlades(MinecraftServer s,CallbackInfo ci){ScopedDevilZerothDefenses.bladeSweep(s);}
    @WrapMethod(method="tickPending")
    private static void aci$forgetSkippedPending(Operation<Void> stock){ScopedDevilZerothDefenses.tickPending(()->stock.call());}
    @ModifyExpressionValue(method="tickPending",at=@At(value="INVOKE",ordinal=0,target="Ljava/util/Iterator;next()Ljava/lang/Object;"),require=1)
    private static Object aci$actualMeleeFollowup(Object o,@Share("zerothBlade") LocalRef<Object> ref){ref.set(o);return o;}
    @WrapOperation(method="tickPending",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"),require=1)
    private static boolean aci$onlyOriginalFollowup(SlayerArts.Striker k,LivingEntity t,float v,Operation<Boolean> stock,@Share("zerothBlade") LocalRef<Object> ref){
        return ScopedDevilZerothDefenses.pendingHit(ref.get(),k,t,v,()->stock.call(k,t,v));
    }
}
