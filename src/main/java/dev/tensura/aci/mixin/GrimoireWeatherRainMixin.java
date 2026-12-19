package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareGrimoireMagicConfig;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireRains",remap=false)
abstract class GrimoireWeatherRainMixin {
    @WrapMethod(method="start")
    private static void aci$beforeNativeReplacement(ServerLevel w,LivingEntity a,DamageSource d,int weight,Operation<Void> original){
        if(GrimoireBursts.startRain(w,a,d,weight))original.call(w,a,d,weight);
    }
    @WrapOperation(method="start",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$ownedRainRecord(Map<?,?> data,Object key,Object value,Operation<Object> original,
            ServerLevel w,LivingEntity a,DamageSource d,int weight){
        return GrimoireBursts.admitRain(data,key,value,w,a,d,weight,()->original.call(data,key,value));
    }
    @WrapOperation(method="onServerTick",at=@At(value="FIELD",opcode=Opcodes.GETFIELD,ordinal=0,target="Lcom/github/hvnbael/trnightmare/ability/magic/grimoire/GrimoireRains$Rain;until:J"))
    private static long aci$currentRain(@Coerce Object rain,Operation<Long> original,@Share("aci$rain") LocalRef<Object> current){
        current.set(rain);return original.call(rain);
    }
    @WrapOperation(method="onServerTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;isAlive()Z"))
    private static boolean aci$providerEnd(LivingEntity a,Operation<Boolean> original,@Share("aci$rain") LocalRef<Object> current){
        return original.call(a)&&GrimoireBursts.rainLive(current.get());
    }
    @WrapMethod(method="upkeep")
    private static boolean aci$exactNativePeriodicDebit(@Coerce Object rain,NightmareGrimoireMagicConfig.ViolentRain cfg,Operation<Boolean> original){
        return GrimoireBursts.rainUpkeep(rain,()->original.call(rain,cfg));
    }
    @WrapOperation(method="pulse",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/misc/MiscSpellTargets;enemiesNear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DZ)Ljava/util/List;"))
    private static List<LivingEntity> aci$originalNativeRain(ServerLevel w,LivingEntity a,Vec3 center,double radius,boolean ray,
            Operation<List<LivingEntity>> original,@Coerce Object rain,NightmareGrimoireMagicConfig.ViolentRain cfg){
        return GrimoireBursts.rainTargets(rain,w,a,center,radius,()->original.call(w,a,center,radius,ray));
    }
    @WrapOperation(method="pulse",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private static void aci$originalRainHit(LivingEntity t,DamageSource d,float n,Operation<Void> original,@Coerce Object rain,NightmareGrimoireMagicConfig.ViolentRain cfg){
        if(GrimoireBursts.rainDamage(rain,t,d,n))original.call(t,d,n);
    }
}
