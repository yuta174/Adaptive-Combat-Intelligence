package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonMagic;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedShadowDragonCrash;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo @Mixin(targets=GrimoireBursts.SHADOW_DRAGON+"ShadowDragonMagic",remap=false)
abstract class ScopedShadowDragonCrashEffectsMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/shadow/dragon/ShadowDragonMagic";
    private static final String PUT="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;";
    private static final String MOVE="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V";
    private static final String MARK="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z";
    private static final String RESET="Lnet/minecraft/world/entity/LivingEntity;resetFallDistance()V";
    private static final String HIT=M+";hurt("+M+"$Cast;Lnet/minecraft/world/entity/LivingEntity;FZ)Z";
    private static final String QUERY="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";
    @Inject(method="startCrash",at=@At("HEAD"))
    private static void aci$start(ServerLevel w,ShadowDragonMagic.Cast c,LivingEntity t,float direct,float splash,long seed,CallbackInfo ci){
        GrimoireBursts.darkCrashPreflight(w,c,t,direct,splash);
    }
    @WrapOperation(method="startCrash",at=@At(value="INVOKE",target="Ljava/util/List;removeIf(Ljava/util/function/Predicate;)Z"))
    private static boolean aci$noForeignReplacement(List<Object> queue,Predicate<Object> condition,Operation<Boolean> stock,
        ServerLevel w,ShadowDragonMagic.Cast c,LivingEntity t,float direct,float splash,long seed){
        if(GrimoireBursts.darkCrashStarting(c))return false; // No replacement of any queue record under ACI.
        return stock.call(queue,condition);
    }
    @WrapOperation(method="startCrash",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;stopRiding()V"))
    private static void aci$noDismount(LivingEntity a,Operation<Void> stock,ServerLevel w,ShadowDragonMagic.Cast c,
        LivingEntity t,float direct,float splash,long seed){
        if(!GrimoireBursts.darkCrashStarting(c))stock.call(a);
    }
    @WrapOperation(method="startCrash",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$ownBody(List<Object> queue,Object body,Operation<Boolean> stock,
        ServerLevel w,ShadowDragonMagic.Cast c,LivingEntity t,float direct,float splash,long seed){
        return GrimoireBursts.admitDarkCrash(queue,body,w,c,t,direct,splash,()->stock.call(queue,body));
    }
    @WrapOperation(method="startCrash",at=@At(value="INVOKE",target=PUT))
    private static Object aci$startFall(Map<?,?> stockMap,Object key,Object expiry,Operation<Object> stock,
        ServerLevel w,ShadowDragonMagic.Cast c,LivingEntity t,float direct,float splash,long seed){
        return GrimoireBursts.darkCrashStartFall(stockMap,c,key,expiry,map->stock.call(map,key,expiry));
    }
    @Inject(method="noFall",at=@At("HEAD"),cancellable=true)
    private static void aci$ownedFall(LivingEntity a,CallbackInfoReturnable<Boolean> cir){
        if(ScopedShadowDragonCrash.ownFall(a))cir.setReturnValue(true);
    }
    @Inject(method="tickCrashes",at=@At("HEAD"))
    private static void aci$prune(MinecraftServer server,CallbackInfo ci){ScopedShadowDragonCrash.prune(server);}
    @WrapOperation(method="tickCrashes",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;"))
    private static Object aci$current(Iterator<?> iter,Operation<Object> stock,@Share("aci$crash") LocalRef<Object> current){
        Object q=stock.call(iter);current.set(q);return q;
    }
    @WrapOperation(method="tickCrashes",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=M+"$Crash;end:Lnet/minecraft/world/phys/Vec3;"))
    private static void aci$ownedAnchor(@Coerce Object body,Vec3 p,Operation<Void> stock){
        if(ScopedShadowDragonCrash.updateEnd(body,p))stock.call(body,p);
    }
    @WrapOperation(method="tickCrashes",at=@At(value="INVOKE",target=M+";land("+M+"$Crash;)V"))
    private static void aci$nativeLand(@Coerce Object body,Operation<Void> stock){
        ScopedShadowDragonCrash.land(body,()->stock.call(body));
    }
    @WrapOperation(method="tickCrashes",at=@At(value="INVOKE",target=MOVE))
    private static void aci$flightMove(LivingEntity a,Vec3 v,Operation<Void> stock,@Share("aci$crash") LocalRef<Object> cur){
        ScopedShadowDragonCrash.move(cur.get(),a,v,false,()->stock.call(a,v));
    }
    @WrapOperation(method="tickCrashes",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=MARK))
    private static void aci$flightMark(LivingEntity a,boolean mark,Operation<Void> stock,@Share("aci$crash") LocalRef<Object> cur){
        if(ScopedShadowDragonCrash.mark(cur.get(),a,false))stock.call(a,mark);
    }
    @WrapOperation(method="tickCrashes",at=@At(value="INVOKE",target=RESET))
    private static void aci$flightReset(LivingEntity a,Operation<Void> stock,@Share("aci$crash") LocalRef<Object> cur){
        if(ScopedShadowDragonCrash.mark(cur.get(),a,false))stock.call(a);
    }
    @WrapOperation(method="land",at=@At(value="INVOKE",target=MOVE))
    private static void aci$landingMove(LivingEntity a,Vec3 v,Operation<Void> stock,@Coerce Object body){
        ScopedShadowDragonCrash.move(body,a,v,true,()->stock.call(a,v));
    }
    @WrapOperation(method="land",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=MARK))
    private static void aci$landingMark(LivingEntity a,boolean mark,Operation<Void> stock,@Coerce Object body){
        if(ScopedShadowDragonCrash.mark(body,a,true))stock.call(a,mark);
    }
    @WrapOperation(method="land",at=@At(value="INVOKE",target=RESET))
    private static void aci$landingReset(LivingEntity a,Operation<Void> stock,@Coerce Object body){
        if(ScopedShadowDragonCrash.mark(body,a,true))stock.call(a);
    }
    @WrapOperation(method="land",at=@At(value="INVOKE",target=PUT))
    private static Object aci$landFall(Map<?,?> stockMap,Object key,Object expiry,Operation<Object> stock,@Coerce Object body){
        if(body instanceof ScopedShadowDragonCrash.Body b&&b.aci$scope()!=null)
            return ScopedShadowDragonCrash.fallWrite(b,key,expiry,true,map->stock.call(map,key,expiry));
        return stock.call(stockMap,key,expiry);
    }
    @WrapOperation(method="land",at=@At(value="INVOKE",target=HIT,ordinal=0))
    private static boolean aci$singleNativeImpact(ShadowDragonMagic.Cast c,LivingEntity victim,float d,boolean reset,
        Operation<Boolean> stock,@Coerce Object body){
        return ScopedShadowDragonCrash.direct(body,c,victim,d,reset,()->stock.call(c,victim,d,reset));
    }
    @WrapOperation(method="land",at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$noBystanders(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> pred,
        Operation<List<T>> stock,@Coerce Object body){
        // The pinned native predicate excludes the original victim. Preserve that policy: never reroute splash to them.
        if(body instanceof ScopedShadowDragonCrash.Body b&&b.aci$scope()!=null)return List.of();
        return stock.call(w,type,box,pred);
    }
}
