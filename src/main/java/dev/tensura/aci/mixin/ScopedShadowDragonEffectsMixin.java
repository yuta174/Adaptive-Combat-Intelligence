package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonMagic;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=GrimoireBursts.SHADOW_DRAGON+"ShadowDragonMagic",remap=false)
public abstract class ScopedShadowDragonEffectsMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/shadow/dragon/ShadowDragonMagic";
    private static final String HIT=M+";hurt("+M+"$Cast;Lnet/minecraft/world/entity/LivingEntity;FZ)Z";
    private static final String QUERY="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";
    @Inject(method="startRoar",at=@At("HEAD"))
    private static void aci$noForeignTakeover(ServerLevel w,ShadowDragonMagic.Cast c,float d,CallbackInfo ci){
        GrimoireBursts.darkRoarPreflight(c,w);
    }
    @WrapOperation(method="startRoar",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$bindRoar(List<Object> queue,Object q,Operation<Boolean> stock,ServerLevel w,ShadowDragonMagic.Cast c,float d){
        return GrimoireBursts.admitDarkRoar(queue,q,w,c,()->stock.call(queue,q));
    }
    @Inject(method="tickRoars",at=@At("HEAD"))
    private static void aci$sweep(MinecraftServer s,CallbackInfo ci){GrimoireBursts.sweepDarkRoars(ScopedShadowDragonState.aci$roars(),s);}
    @WrapOperation(method="tickRoars",at=@At(value="INVOKE",target=M+"$Roar;level()Lnet/minecraft/server/level/ServerLevel;",ordinal=0))
    private static ServerLevel aci$remember(@Coerce Object rec,Operation<ServerLevel> stock,@Share("aci$darkRoar") LocalRef<Object> cur){
        cur.set(rec);return stock.call(rec);
    }
    @WrapOperation(method="tickRoars",at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$roarTargets(ServerLevel w,Class<T> type,AABB bbox,Predicate<? super T> pred,
                           Operation<List<T>> stock,@Share("aci$darkRoar") LocalRef<Object> cur){
        return GrimoireBursts.darkRoarTargets(cur.get(),w,type,()->stock.call(w,type,bbox,pred));
    }
    @WrapOperation(method="wings",at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$wingTargets(ServerLevel w,Class<T> type,AABB bbox,Predicate<? super T> pred,
                           Operation<List<T>> stock,ServerLevel level,ShadowDragonMagic.Cast c,float d,long seed){
        return GrimoireBursts.darkWingTargets(c,w,type,()->stock.call(w,type,bbox,pred));
    }
    @WrapOperation(method="tickRoars",at=@At(value="INVOKE",target=HIT))
    private static boolean aci$roarHit(ShadowDragonMagic.Cast c,LivingEntity t,float d,boolean reset,Operation<Boolean> stock,
                                     @Share("aci$darkRoar") LocalRef<Object> cur){
        return GrimoireBursts.darkDragonHit(c,t,d,reset,cur.get(),()->stock.call(c,t,d,reset));
    }
    @WrapOperation(method={"slash","wings"},at=@At(value="INVOKE",target=HIT),require=2)
    private static boolean aci$directHit(ShadowDragonMagic.Cast c,LivingEntity t,float d,boolean reset,Operation<Boolean> stock){
        return GrimoireBursts.darkDragonHit(c,t,d,reset,null,()->stock.call(c,t,d,reset));
    }
    @WrapOperation(method="tickRoars",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$roarBlind(LivingEntity t,MobEffectInstance effect,Entity caster,Operation<Boolean> stock,
                             @Share("aci$darkRoar") LocalRef<Object> cur){
        return GrimoireBursts.darkDragonBlind(cur.get(),t,effect,caster,()->stock.call(t,effect,caster));
    }
    @WrapOperation(method="wings",at=@At(value="INVOKE",
        target=M+";push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$wingPush(LivingEntity t,Vec3 direction,double force,Operation<Void> stock){
        if(GrimoireBursts.darkWingPush(t,direction,force))stock.call(t,direction,force);
    }
    @WrapOperation(method="slash",at=@At(value="INVOKE",
        target=M+";slashSpot(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 aci$slashLanding(ServerLevel w,LivingEntity a,LivingEntity t,Operation<Vec3> stock){
        return GrimoireBursts.darkSlashSpot(w,a,t,()->stock.call(w,a,t));
    }
    @WrapOperation(method="slash",at=@At(value="INVOKE",
        target=M+";teleport(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;FF)V"))
    private static void aci$moveOnlyActor(LivingEntity a,Vec3 p,float yaw,float pitch,Operation<Void> stock){
        if(GrimoireBursts.darkSlashMove(a,p,yaw,pitch))stock.call(a,p,yaw,pitch);
    }
}
