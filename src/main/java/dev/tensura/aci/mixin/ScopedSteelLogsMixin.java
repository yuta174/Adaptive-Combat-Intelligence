package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSteelMagicConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedChantedSteel;
import java.util.Iterator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedChantedSteel.STEEL,remap=false)
abstract class ScopedSteelLogsMixin {
    @WrapOperation(method="startLogs",require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$ownedLogs(List<Object> list,Object record,Operation<Boolean> stock,ServerLevel w,
                                         DragonSlayerKit.Striker striker,Vec3 origin,Vec3 forward){
        return ScopedChantedSteel.queueLogs(record,w,striker,origin,forward,()->stock.call(list,record));
    }
    @WrapOperation(method="tickLogs",require=1,at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=0))
    private static Object aci$exactMark(Iterator<?> iterator,Operation<Object> stock,
                                       @Share("aci$logs")LocalRef<ScopedChantedSteel.Lease> scope){
        var record=stock.call(iterator);scope.set(ScopedChantedSteel.logScope(record));return record;
    }
    @WrapOperation(method="tickLogs",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;isAlive()Z"))
    private static boolean aci$retireOnlyOurInvalidLogs(LivingEntity caster,Operation<Boolean> stock,
                                                       @Share("aci$logs")LocalRef<ScopedChantedSteel.Lease> scope){
        return stock.call(caster)&&ScopedChantedSteel.nativeLogLive(scope.get());
    }
    @WrapOperation(method="tickLogs",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$originalInBothNativePhases(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> pred,
                                                  Operation<List<T>> stock,@Share("aci$logs")LocalRef<ScopedChantedSteel.Lease> scope){
        var q=scope.get();if(q==null)return stock.call(w,type,box,pred);
        if(!ScopedChantedSteel.nativeLogLive(q))return List.of();
        Predicate<T> allowed=e->e instanceof LivingEntity living&&q.allows(living)&&pred.test(e);
        return stock.call(w,type,box,allowed);
    }
    @WrapOperation(method="tickLogs",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$onlyOriginalStriker(DragonSlayerKit.Striker s,LivingEntity t,float damage,Operation<Boolean> stock,
                                                 @Share("aci$logs")LocalRef<ScopedChantedSteel.Lease> scope){
        return ScopedChantedSteel.logHit(scope.get(),s,t,damage,()->stock.call(s,t,damage));
    }
    @WrapOperation(method="tickLogs",require=2,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic;bleed(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lcom/github/hvnbael/trnightmare/config/ability/magic/NightmareSteelMagicConfig$DemonLogs;)V"))
    private static void aci$nativeBleeding(LivingEntity t,LivingEntity a,NightmareSteelMagicConfig.DemonLogs cfg,Operation<Void> stock,
                                          @Share("aci$logs")LocalRef<ScopedChantedSteel.Lease> scope){
        ScopedChantedSteel.logBleed(scope.get(),t,a,()->stock.call(t,a,cfg));
    }
    @WrapOperation(method="bleed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$leaseBleedingCarrier(LivingEntity t,MobEffectInstance effect,Entity a,Operation<Boolean> stock){
        return ScopedChantedSteel.logStatus(t,effect,a,()->stock.call(t,effect,a));
    }
    @WrapOperation(method="tickLogs",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private static void aci$nativeOriginalKnockup(LivingEntity t,double x,double y,double z,Operation<Void> stock,
                                                 @Share("aci$logs")LocalRef<ScopedChantedSteel.Lease> scope){
        if(ScopedChantedSteel.logPush(scope.get(),t,x,y,z))stock.call(t,x,y,z);
    }
    @WrapOperation(method="tickLogs",require=1,at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD))
    private static void aci$onlyMarkedNativePush(LivingEntity t,boolean marked,Operation<Void> stock,
                                                 @Share("aci$logs")LocalRef<ScopedChantedSteel.Lease> scope){
        if(ScopedChantedSteel.logMarked(scope.get(),t,marked))stock.call(t,marked);
    }
}
