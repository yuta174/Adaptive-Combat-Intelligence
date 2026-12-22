package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareFireDragonMagicConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=GrimoireBursts.FIRE_DRAGON+"FireDragonMagic",remap=false)
public abstract class ScopedElementalDragonFireBallMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/fire/firedragon/FireDragonMagic";
    private static final String KIT="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit";
    @WrapOperation(method="launchBall",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$queue(List<Object> queue,Object rec,Operation<Boolean> stock,ServerLevel w,DragonSlayerKit.Striker s){
        return GrimoireBursts.admitFireBall(queue,rec,w,s,()->stock.call(queue,rec));
    }
    @Inject(method="tickBalls",at=@At("HEAD"))
    private static void aci$retire(MinecraftServer s,CallbackInfo ci){GrimoireBursts.sweepFireBalls(s);}
    @WrapOperation(method="tickBalls",at=@At(value="FIELD",target=M+"$Ball;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$remember(@Coerce Object rec,Operation<ServerLevel> stock,@Share("aci$fireBall") LocalRef<Object> cur){
        cur.set(rec);return stock.call(rec);
    }
    @WrapOperation(method="tickBalls",at=@At(value="INVOKE",
        target=KIT+";along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$along(ServerLevel w,LivingEntity a,Vec3 from,Vec3 to,double width,Operation<List<LivingEntity>> stock,
                                               @Share("aci$fireBall") LocalRef<Object> cur){
        return GrimoireBursts.ballAlong(cur.get(),w,a,from,to,width,()->stock.call(w,a,from,to,width));
    }
    @WrapOperation(method="explode",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$splash(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> pred,Operation<List<T>> stock,
                                                        @Coerce Object rec,Vec3 point,LivingEntity direct,NightmareFireDragonMagicConfig.BrilliantFlame config){
        return GrimoireBursts.ballSplash(rec,w,type,point,direct,()->stock.call(w,type,box,pred));
    }
    @WrapOperation(method="explode",require=2,at=@At(value="INVOKE",target=KIT+"$Striker;hit(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$hit(DragonSlayerKit.Striker c,LivingEntity t,float amount,Operation<Boolean> stock,@Coerce Object rec,Vec3 point,LivingEntity direct,NightmareFireDragonMagicConfig.BrilliantFlame config){
        return GrimoireBursts.ballHit(rec,c,t,point,direct,amount,()->stock.call(c,t,amount));
    }
    @WrapOperation(method="explode",require=2,at=@At(value="INVOKE",target=M+";ignite(Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private static void aci$burn(LivingEntity t,float n,Operation<Void> stock,@Coerce Object rec,Vec3 point,LivingEntity direct,NightmareFireDragonMagicConfig.BrilliantFlame config){
        if(GrimoireBursts.ballFollow(rec,t,point))stock.call(t,n);
    }
    @WrapOperation(method="explode",at=@At(value="INVOKE",target=KIT+";push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$push(LivingEntity t,Vec3 v,double n,Operation<Void> stock,@Coerce Object rec,Vec3 point,LivingEntity direct,NightmareFireDragonMagicConfig.BrilliantFlame config){
        if(GrimoireBursts.ballFollow(rec,t,point))stock.call(t,v,n);
    }
    @WrapOperation(method="explode",at=@At(value="INVOKE",target=KIT+";pushFrom(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$pushFrom(LivingEntity t,Vec3 v,double n,Operation<Void> stock,@Coerce Object rec,Vec3 point,LivingEntity direct,NightmareFireDragonMagicConfig.BrilliantFlame config){
        if(GrimoireBursts.ballFollow(rec,t,point))stock.call(t,v,n);
    }
}
