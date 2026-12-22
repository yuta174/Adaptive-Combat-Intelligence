package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ShotArt;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedGravitySingularity;
import dev.tensura.aci.ScopedGravityGodOrbit;
import dev.tensura.aci.ScopedNightmareHybridStatus;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
abstract class ScopedGravitySingularityEffectsMixin {
    @Shadow @Final private static List<?> SHOTS;

    @WrapOperation(method="shoot",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$bindNewBody(List<?> q,Object body,Operation<Boolean> stock,
            @Local(argsOnly=true) SlayerArts.Striker k,@Local(argsOnly=true) ShotArt art){
        return ScopedGravitySingularity.enqueue(q,body,k,art,()->stock.call(q,body));
    }
    @Inject(method="tickShots",at=@At("HEAD"),require=1)
    private static void aci$prune(MinecraftServer server,CallbackInfo ci){ScopedGravitySingularity.sweep(SHOTS,server);ScopedGravityGodOrbit.sweep(SHOTS,server);}
    @ModifyExpressionValue(method="tickShots",at=@At(value="INVOKE",ordinal=0,target="Ljava/util/Iterator;next()Ljava/lang/Object;"),require=1)
    private static Object aci$rememberBody(Object record,@Share("aciSingularityShot") LocalRef<Object> f){
        f.set(record);return record;
    }
    @ModifyExpressionValue(method="tickShots",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"),require=1)
    private static List<LivingEntity> aci$clipRoster(List<LivingEntity> found,@Share("aciSingularityShot") LocalRef<Object> f){
        return ScopedGravityGodOrbit.roster(f.get(),ScopedGravitySingularity.roster(f.get(),found));
    }

    @WrapOperation(method="tickShots",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;pullToward(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DD)V"),require=1)
    private static void aci$nativeFlightPull(ServerLevel w,LivingEntity caster,Vec3 center,double radius,double amount,Operation<Void> stock,
            @Share("aciSingularityShot") LocalRef<Object> f){
        if(!ScopedGravityGodOrbit.tracked(f.get())||radius==0&&amount==0)
            ScopedGravitySingularity.pull(f.get(),w,caster,center,radius,amount,()->stock.call(w,caster,center,radius,amount));
    }
    @ModifyExpressionValue(method="pullToward",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static List<LivingEntity> aci$pullRoster(List<LivingEntity> found){
        return ScopedGravitySingularity.pullRoster(found);
    }
    @WrapOperation(method="pullToward",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"),require=1)
    private static void aci$onlyOriginalPull(LivingEntity t,double x,double y,double z,Operation<Void> stock){
        if(ScopedGravitySingularity.pullWrite(t,x,y,z))stock.call(t,x,y,z);
    }
    @WrapOperation(method="tickShots",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;strike(Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;Lnet/minecraft/world/entity/LivingEntity;FF)V"),require=1)
    private static void aci$exactDirect(SlayerArts.Striker k,LivingEntity t,float damage,float seconds,Operation<Void> stock,
            @Share("aciSingularityShot") LocalRef<Object> f){
        ScopedGravitySingularity.hit(f.get(),k,t,damage,seconds,true,()->ScopedGravityGodOrbit.strike(f.get(),k,t,damage,seconds,true,()->stock.call(k,t,damage,seconds)));
    }
    @WrapOperation(method="tickShots",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"),require=1)
    private static void aci$exactDirectPush(LivingEntity t,Vec3 direction,double amount,Operation<Void> stock,
            @Share("aciSingularityShot") LocalRef<Object> f){
        if(ScopedGravitySingularity.push(f.get(),t,direction,amount)&&ScopedGravityGodOrbit.push(f.get(),t,direction,amount))stock.call(t,direction,amount);
    }
    @WrapOperation(method="tickShots",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;finish(Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms$Shot;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;)V"),require=3)
    private static void aci$loadedTerminal(@Coerce Object body,Vec3 at,LivingEntity direct,Operation<Void> stock){
        ScopedGravitySingularity.finish(body,at,direct,()->ScopedGravityGodOrbit.finish(body,at,direct,()->stock.call(body,at,direct)));
    }
    @WrapOperation(method="finish",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static List<LivingEntity> aci$blastRoster(
            ServerLevel w,Class<LivingEntity> kind,AABB bounds,Predicate<? super LivingEntity> predicate,
            Operation<List<LivingEntity>> stock,@Coerce Object body){
        return ScopedGravityGodOrbit.tracked(body)?List.of():ScopedGravitySingularity.blastRoster(body,stock.call(w,kind,bounds,predicate));
    }
    @WrapOperation(method="finish",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;strike(Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;Lnet/minecraft/world/entity/LivingEntity;FF)V"),require=1)
    private static void aci$exactBlast(SlayerArts.Striker k,LivingEntity t,float damage,float seconds,Operation<Void> stock,@Coerce Object body){
        ScopedGravitySingularity.hit(body,k,t,damage,seconds,false,()->ScopedGravityGodOrbit.strike(body,k,t,damage,seconds,false,()->stock.call(k,t,damage,seconds)));
    }
    @WrapOperation(method="finish",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;split(Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms$Shot;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;)V"),require=1)
    private static void aci$nativeAtomicOffspring(@Coerce Object body,Vec3 at,LivingEntity direct,Operation<Void> stock){
        ScopedGravitySingularity.split(body,at,direct,()->stock.call(body,at,direct));
    }
    @WrapOperation(method="split",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static <T extends LivingEntity> List<T> aci$originalSplitCandidates(ServerLevel w,Class<T> type,AABB box,
            Predicate<? super T> test,Operation<List<T>> stock){
        return ScopedGravitySingularity.splitRoster(w,type,box,()->stock.call(w,type,box,test));
    }
    @WrapOperation(method="split",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$originalDescendant(List<?> q,Object body,Operation<Boolean> stock){
        return ScopedGravitySingularity.child(q,body,()->stock.call(q,body));
    }
    @WrapOperation(method="strike",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;touch(Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;Lnet/minecraft/world/entity/LivingEntity;FF)V"),require=1)
    private static void aci$noStaleAftermath(SlayerArts.Striker k,LivingEntity t,float damage,float seconds,Operation<Void> stock){
        ScopedGravitySingularity.touch(k,t,seconds,()->ScopedGravityGodOrbit.touch(k,t,seconds,()->stock.call(k,t,damage,seconds)));
    }
    @WrapMethod(method="effect")
    private static void aci$ownedNativeHeavyGravity(LivingEntity t,Holder<MobEffect> kind,float seconds,int amp,Operation<Void> stock){
        ScopedGravitySingularity.effect(t,kind,seconds,amp,()->ScopedGravityGodOrbit.effect(t,kind,seconds,amp,()->stock.call(t,kind,seconds,amp)));
    }
    @WrapOperation(method="effect",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),require=1)
    private static boolean aci$bindNativeHeavyGravity(LivingEntity t,MobEffectInstance e,Operation<Boolean> stock){
        return dev.tensura.aci.ScopedSkyCyclones.status(t,e,()->dev.tensura.aci.ScopedSlayerHazards.effect(t,e,()->ScopedNightmareHybridStatus.nativeAdd(t,e,()->stock.call(t,e))));
    }
}
