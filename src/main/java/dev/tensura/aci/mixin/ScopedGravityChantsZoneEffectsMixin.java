package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets=GrimoireBursts.GRAVITY+"GravityMagic",remap=false)
public abstract class ScopedGravityChantsZoneEffectsMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/gravity/GravityMagic";
    @WrapOperation(method="startZone",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$admitGravityField(List<Object> queue,Object rec,Operation<Boolean> stock,
                      ServerLevel w,LivingEntity actor,Vec3 position,long seed){
        return GrimoireBursts.admitGravityZone(queue,rec,w,actor,position,()->stock.call(queue,rec));
    }
    @WrapOperation(method="tickZones",at=@At(value="FIELD",target=M+"$Zone;until:J",opcode=Opcodes.GETFIELD))
    private static long aci$identify(@Coerce Object zone,Operation<Long> stock,@Share("zone") LocalRef<GrimoireBursts.Frame> current){
        var identity=zone instanceof GrimoireBursts.GravityField g?g.aci$pressure():null;
        current.set(identity);return GrimoireBursts.gravityZoneExpiry(identity,stock.call(zone));
    }
    @WrapOperation(method="tickZones",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$solo(ServerLevel w,Class<T> type,AABB foot,Predicate<? super T> predicate,
                         Operation<List<T>> stock,@Share("zone") LocalRef<GrimoireBursts.Frame> current){
        return GrimoireBursts.gravityZoneTargets(current.get(),w,type,()->stock.call(w,type,foot,predicate));
    }
    @WrapOperation(method="tickZones",at=@At(value="INVOKE",
        target=M+";effect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;II)V"),require=2)
    private static void aci$recheckStatus(LivingEntity foe,Holder<MobEffect> e,int ticks,int strength,Operation<Void> stock,
                           @Share("zone") LocalRef<GrimoireBursts.Frame> current){
        if(GrimoireBursts.gravityZoneWeakness(current.get(),foe,e,ticks,strength))stock.call(foe,e,ticks,strength);
    }
    @WrapOperation(method="tickZones",at=@At(value="INVOKE",
        target=M+";guardFall(Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private static void aci$noFallLease(LivingEntity candidate,int ticks,Operation<Void> stock,
                                  @Share("zone") LocalRef<GrimoireBursts.Frame> current){
        if(current.get()==null)stock.call(candidate,ticks);
    }
    @WrapOperation(method="tickZones",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private static void aci$originalHover(LivingEntity foe,double x,double y,double z,Operation<Void> stock,
                             @Share("zone") LocalRef<GrimoireBursts.Frame> current){
        if(GrimoireBursts.gravityZoneMotion(current.get(),foe,x,y,z))stock.call(foe,x,y,z);
    }
    @WrapOperation(method="tickZones",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;fallDistance:F",opcode=Opcodes.PUTFIELD))
    private static void aci$nativeFall(LivingEntity foe,float distance,Operation<Void> stock,
                             @Share("zone") LocalRef<GrimoireBursts.Frame> current){
        if(GrimoireBursts.gravityZoneOwn(current.get(),foe))stock.call(foe,distance);
    }
    @WrapOperation(method="tickZones",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD))
    private static void aci$nativeImpulse(LivingEntity foe,boolean value,Operation<Void> stock,
                             @Share("zone") LocalRef<GrimoireBursts.Frame> current){
        if(GrimoireBursts.gravityZoneOwn(current.get(),foe))stock.call(foe,value);
    }
    @WrapOperation(method="tickZones",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/navigation/PathNavigation;stop()V"))
    private static void aci$originalNav(PathNavigation nav,Operation<Void> stock,@Share("zone") LocalRef<GrimoireBursts.Frame> current){
        if(GrimoireBursts.gravityZoneStop(current.get(),nav))stock.call(nav);
    }
}
