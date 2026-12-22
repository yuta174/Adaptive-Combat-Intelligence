package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedDevilZeroth;
import dev.tensura.aci.ScopedDevilZerothDefenses;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.DevilSlayerArts",remap=false)
abstract class ScopedDevilZerothEffectsMixin {
    @Shadow @Final private static List<?> ARROWS;
    @Shadow @Final private static List<?> BURSTS;
    @Shadow @Final private static List<?> WALLS;
    @WrapOperation(method="loose",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$nativeArrow(List<?> q,Object body,Operation<Boolean> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        return ScopedDevilZeroth.enqueue(q,body,k,true,()->stock.call(q,body));
    }
    @WrapOperation(method="startZeroth",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$nativeBurst(List<?> q,Object body,Operation<Boolean> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        return ScopedDevilZeroth.enqueue(q,body,k,false,()->stock.call(q,body));
    }
    @Inject(method="tickAll",at=@At("HEAD"),require=1)
    private static void aci$prune(MinecraftServer server,CallbackInfo ci){
        ScopedDevilZeroth.sweep(ARROWS,server);ScopedDevilZeroth.sweep(BURSTS,server);ScopedDevilZerothDefenses.wallSweep(WALLS,server);
    }
    @ModifyExpressionValue(method={"tickArrows","tickBursts"},at=@At(value="INVOKE",ordinal=0,target="Ljava/util/Iterator;next()Ljava/lang/Object;"),require=2)
    private static Object aci$rememberNativeRecord(Object body,@Share("zeroth") LocalRef<Object> frame){frame.set(body);return body;}
    @ModifyExpressionValue(method="tickArrows",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"),require=1)
    private static List<LivingEntity> aci$arrowRecipients(List<LivingEntity> recipients,@Share("zeroth") LocalRef<Object> frame){
        return ScopedDevilZeroth.recipients(frame.get(),recipients);
    }
    @ModifyExpressionValue(method="tickBursts",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static List<LivingEntity> aci$burstRecipients(List<LivingEntity> recipients,@Share("zeroth") LocalRef<Object> frame){
        return ScopedDevilZeroth.recipients(frame.get(),recipients);
    }
    @WrapOperation(method="tickArrows",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;hit(Lnet/minecraft/world/entity/LivingEntity;F)Z"),require=1)
    private static boolean aci$arrowStrike(SlayerArts.Striker k,LivingEntity t,float damage,Operation<Boolean> stock,@Share("zeroth") LocalRef<Object> frame){
        return ScopedDevilZeroth.strike(frame.get(),k,t,damage,true,()->stock.call(k,t,damage));
    }
    @WrapOperation(method="tickBursts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"),require=1)
    private static boolean aci$burstStrike(SlayerArts.Striker k,LivingEntity t,float damage,Operation<Boolean> stock,@Share("zeroth") LocalRef<Object> frame){
        return ScopedDevilZeroth.strike(frame.get(),k,t,damage,false,()->stock.call(k,t,damage));
    }
    @WrapOperation(method={"tickArrows","tickBursts"},at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts;freeze(Lnet/minecraft/world/entity/LivingEntity;I)V"),require=2)
    private static void aci$freeze(LivingEntity t,int ticks,Operation<Void> stock,@Share("zeroth") LocalRef<Object> frame){
        if(ScopedDevilZeroth.freeze(frame.get(),t,ticks))stock.call(t,ticks);
    }
    @WrapOperation(method="tickArrows",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"),require=1)
    private static void aci$bowPush(LivingEntity t,Vec3 v,double force,Operation<Void> stock,@Share("zeroth") LocalRef<Object> frame){
        if(ScopedDevilZeroth.push(frame.get(),t,v,force,true))stock.call(t,v,force);
    }
    @WrapOperation(method="tickBursts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;pushFrom(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"),require=1)
    private static void aci$burstPush(LivingEntity t,Vec3 v,double force,Operation<Void> stock,@Share("zeroth") LocalRef<Object> frame){
        if(ScopedDevilZeroth.push(frame.get(),t,v,force,false))stock.call(t,v,force);
    }
    @WrapOperation(method="raiseWall",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$nativeWall(List<?> q,Object body,Operation<Boolean> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        return ScopedDevilZerothDefenses.wallAdd(q,body,k,()->stock.call(q,body));
    }
    @ModifyExpressionValue(method="tickWalls",at=@At(value="INVOKE",ordinal=0,target="Ljava/util/Iterator;next()Ljava/lang/Object;"),require=1)
    private static Object aci$rememberWall(Object body,@Share("zerothWall") LocalRef<Object> ref){ref.set(body);return body;}
    @ModifyExpressionValue(method="tickWalls",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static List<Entity> aci$leaveForeignProjectiles(List<Entity> list,@Share("zerothWall") LocalRef<Object> ref){
        return ScopedDevilZerothDefenses.projectiles(ref.get(),list);
    }
    @WrapOperation(method="tickWalls",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/projectile/Projectile;discard()V"),require=1)
    private static void aci$doNotDestroyForeignProjectile(Projectile p,Operation<Void> stock,@Share("zerothWall") LocalRef<Object> ref){
        if(ScopedDevilZerothDefenses.projectileWrite(ref.get()))stock.call(p);
    }
    @ModifyExpressionValue(method="tickWalls",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static List<LivingEntity> aci$nativeWallFoe(List<LivingEntity> list,@Share("zerothWall") LocalRef<Object> ref){
        return ScopedDevilZerothDefenses.recipients(ref.get(),list);
    }
    @WrapOperation(method="tickWalls",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"),require=1)
    private static void aci$originalNativeWallPush(LivingEntity t,Vec3 v,double strength,Operation<Void> stock,@Share("zerothWall") LocalRef<Object> ref){
        if(ScopedDevilZerothDefenses.push(ref.get(),t,v,strength))stock.call(t,v,strength);
    }

}
