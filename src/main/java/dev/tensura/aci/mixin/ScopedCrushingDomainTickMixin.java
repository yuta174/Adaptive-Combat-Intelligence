package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedCrushingGravity;
import dev.tensura.aci.ScopedCrushingGravity.Body;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets=ScopedCrushingGravity.GRAVITY,remap=false)
abstract class ScopedCrushingDomainTickMixin {
    private static final String G="Lcom/github/hvnbael/trnightmare/ability/magic/gravity/GravityMagic;";
    @WrapOperation(method="startDomain",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$bodyAsPublished(Map<?,?> m,Object k,Object v,Operation<Object> stock,
        ServerLevel w,LivingEntity a,DamageSource source,float damage,long seed){
        return ScopedCrushingGravity.start(m,k,v,w,a,source,damage,()->stock.call(m,k,v));
    }
    @WrapMethod(method="tickDomains")
    private static void aci$ownsClear(MinecraftServer s,Operation<Void> stock){
        ScopedCrushingGravity.tick(s,()->stock.call(s));
    }
    @WrapOperation(method="tickDomains",require=1,at=@At(value="FIELD",opcode=Opcodes.GETFIELD,target="Lcom/github/hvnbael/trnightmare/ability/magic/gravity/GravityMagic$Domain;until:J"))
    private static long aci$bodyExpiry(@Coerce Object nativeRecord,Operation<Long> stock,@Share("domain") LocalRef<Body> scope){
        var b=ScopedCrushingGravity.owned(nativeRecord);scope.set(b);
        return ScopedCrushingGravity.expiry(b,stock.call(nativeRecord));
    }
    @WrapOperation(method="tickDomains",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$onlyOriginal(ServerLevel w,Class<T> c,AABB bounds,Predicate<? super T> each,
            Operation<List<T>> stock,@Share("domain") LocalRef<Body> scope){
        return ScopedCrushingGravity.targets(scope.get(),w,c,()->stock.call(w,c,bounds,each));
    }
    @WrapOperation(method="tickDomains",require=1,at=@At(value="INVOKE",target=G+"effect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;II)V"))
    private static void aci$slow(LivingEntity t,Holder<MobEffect> kind,int ticks,int amp,Operation<Void> stock,@Share("domain") LocalRef<Body> scope){
        ScopedCrushingGravity.slow(scope.get(),t,kind,ticks,amp,()->stock.call(t,kind,ticks,amp));
    }
    @WrapOperation(method="effect",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private static boolean aci$boundedStatus(LivingEntity t,MobEffectInstance effect,Operation<Boolean> stock){
        return ScopedCrushingGravity.status(t,effect,()->stock.call(t,effect));
    }
    @WrapOperation(method="tickDomains",require=1,at=@At(value="INVOKE",target=G+"unfly(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private static void aci$originalFlight(LivingEntity t,Operation<Void> stock,@Share("domain") LocalRef<Body> scope){
        if(ScopedCrushingGravity.original(scope.get(),t))stock.call(t);
    }
    @WrapOperation(method="tickDomains",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private static boolean aci$exactPulse(LivingEntity t,DamageSource d,float hit,boolean reset,Operation<Boolean> stock,@Share("domain") LocalRef<Body> scope){
        return ScopedCrushingGravity.damage(scope.get(),t,d,hit,reset,()->stock.call(t,d,hit,reset));
    }
    @WrapOperation(method="tickDomains",require=1,at=@At(value="INVOKE",target=G+"pin(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private static void aci$exactPin(LivingEntity t,Operation<Void> stock,@Share("domain") LocalRef<Body> scope){
        ScopedCrushingGravity.pin(scope.get(),t,()->stock.call(t));
    }
    @WrapOperation(method="pin",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addTransientModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
    private static void aci$ownedModifier(AttributeInstance a,AttributeModifier m,Operation<Void> stock){
        ScopedCrushingGravity.addPin(a,m,()->stock.call(a,m));
    }
    @WrapOperation(method="pin",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$nativePinAdmission(Map<?,?> map,Object key,Object value,Operation<Object> stock){
        return ScopedCrushingGravity.nativePinMap(map,key,value,()->stock.call(map,key,value));
    }
    @WrapOperation(method="tickDomains",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setJumping(Z)V"))
    private static void aci$exactJump(LivingEntity t,boolean jump,Operation<Void> stock,@Share("domain") LocalRef<Body> scope){
        if(ScopedCrushingGravity.original(scope.get(),t))stock.call(t,jump);
    }
    @WrapOperation(method="tickDomains",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private static void aci$exactMove(LivingEntity t,double x,double y,double z,Operation<Void> stock,@Share("domain") LocalRef<Body> scope){
        if(ScopedCrushingGravity.movement(scope.get(),t,x,y,z))stock.call(t,x,y,z);
    }
    @WrapOperation(method="tickDomains",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z"))
    private static void aci$exactMovementMark(LivingEntity t,boolean mark,Operation<Void> stock,@Share("domain") LocalRef<Body> scope){
        if(ScopedCrushingGravity.original(scope.get(),t))stock.call(t,mark);
    }
}
