package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=GrimoireBursts.SHADOW+"ShadowMagic",remap=false)
public abstract class ScopedShadowChantsStepEffectsMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/shadow/ShadowMagic;";
    @WrapOperation(method="step",at=@At(value="INVOKE",target=M+"stepSpot(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 aci$find(ServerLevel w,LivingEntity a,LivingEntity t,Operation<Vec3> stock){
        return GrimoireBursts.stepNativeSpot(w,a,t,()->stock.call(w,a,t));
    }
    @WrapOperation(method="step",at=@At(value="INVOKE",target=M+"teleport(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;FF)V"))
    private static void aci$move(LivingEntity a,Vec3 point,float yaw,float pitch,Operation<Void> stock){
        GrimoireBursts.shadowStepTeleport(a,point,yaw,pitch,()->stock.call(a,point,yaw,pitch));
    }
    @WrapOperation(method="step",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$window(Map<Object,Object> map,Object key,Object raw,Operation<Object> stock,ServerLevel w,LivingEntity a,LivingEntity t,long seed){
        return GrimoireBursts.admitShadowAmbush(map,key,raw,w,a,t,()->stock.call(map,key,raw));
    }
    @WrapMethod(method="ambush")
    private static float aci$ownedBonus(LivingEntity target,DamageSource src,float amount,Operation<Float> stock){
        return GrimoireBursts.shadowAmbush(target,src,amount,()->stock.call(target,src,amount));
    }
}
