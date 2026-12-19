package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import dev.tensura.aci.ScopedRequip;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=ScopedRequip.ARMORY,remap=false)
abstract class ScopedRequipArmoryMixin {
    @WrapOperation(method="startWheel",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$wheel(Map<?,?> map,Object key,Object value,Operation<Object> original,ServerLevel w,LivingEntity a,DamageSource d,float amount,long seed){
        return ScopedRequip.wheel(w,a,d,map,key,value,()->original.call(map,key,value));
    }
    @WrapOperation(method="startStorm",require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$storm(List<?> list,Object value,Operation<Boolean> original,ServerLevel w,LivingEntity a,DamageSource d,Vec3 center,float amount,long seed){
        return ScopedRequip.storm(w,a,d,center,list,value,()->original.call(list,value));
    }
    @Inject(method="volley",at=@At("HEAD"),cancellable=true,require=1)
    private static void aci$protectWheel(ServerLevel w,LivingEntity a,CallbackInfo cb){
        if(!ScopedRequip.stockVolley(a))cb.cancel();
    }
    @WrapOperation(method="tickWheels",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/misc/MiscSpellTargets;target(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$target(ServerLevel w,LivingEntity a,double range,Operation<LivingEntity> original){
        return ScopedRequip.wheelTarget(w,a,original.call(w,a,range));
    }
    @Inject(method="fire",at=@At("HEAD"),cancellable=true,require=1)
    private static void aci$fire(@Coerce Object wheel,int key,LivingEntity t,Vec3 fallback,long now,CallbackInfo cb){
        if(!ScopedRequip.wheelFire(wheel,t))cb.cancel();
    }
    @WrapMethod(method="launchBlade")
    private static void aci$launch(@Coerce Object storm,int index,long now,@Coerce Object config,Operation<Void> original){
        ScopedRequip.stormStep(storm,()->original.call(storm,index,now,config));
    }
    @WrapMethod(method="strike")
    private static void aci$strike(@Coerce Object storm,int index,@Coerce Object config,Operation<Void> original){
        ScopedRequip.stormStep(storm,()->original.call(storm,index,config));
    }
    @WrapOperation(method={"launchBlade","strike"},require=2,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$query(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> predicate,Operation<List<T>> original){
        return original.call(w,type,box,ScopedRequip.filter(w,box,predicate));
    }
    @WrapOperation(method={"tickFlights","strike"},require=2,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ExplosionBlasts;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$hurt(LivingEntity t,DamageSource d,float amount,Operation<Boolean> original){
        return ScopedRequip.damage(t,d,amount,()->original.call(t,d,amount));
    }
}
