package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedBloodTechniques;
import dev.tensura.aci.ScopedBloodTechniques.Queue;
import java.util.Iterator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.blood.BloodTechnique",remap=false)
abstract class ScopedBloodDeferredMixin {
    @WrapOperation(method="launchDiscs",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$disc(List<?> q,Object entry,Operation<Boolean> original,
                                   ServerLevel w,LivingEntity a,DamageSource source,long seed){
        return ScopedBloodTechniques.addDeferred(Queue.DISC,q,entry,w,a,source,null,()->original.call(q,entry));
    }
    @WrapOperation(method="startMeteor",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$meteor(List<?> q,Object entry,Operation<Boolean> original,
                                     ServerLevel w,LivingEntity a,DamageSource source,Vec3 point,long seed){
        return ScopedBloodTechniques.addDeferred(Queue.FALL,q,entry,w,a,source,point,()->original.call(q,entry));
    }
    @WrapOperation(method="land",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$pool(List<?> q,Object entry,Operation<Boolean> original){
        return ScopedBloodTechniques.addDeferred(Queue.POOL,q,entry,null,null,null,null,()->original.call(q,entry));
    }
    @WrapMethod(method="tickDiscs")
    private static void aci$discBoundary(MinecraftServer s,Operation<Void> original){
        ScopedBloodTechniques.iterate(Queue.DISC,()->original.call(s));
    }
    @WrapMethod(method="tickMeteors")
    private static void aci$meteorBoundary(MinecraftServer s,Operation<Void> original){
        ScopedBloodTechniques.iterate(Queue.FALL,()->original.call(s));
    }
    @WrapMethod(method="tickPools")
    private static void aci$poolBoundary(MinecraftServer s,Operation<Void> original){
        ScopedBloodTechniques.iterate(Queue.POOL,()->original.call(s));
    }
    @WrapOperation(method="tickDiscs",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=0),require=1)
    private static Object aci$discStep(Iterator<?> i,Operation<Object> original){
        return ScopedBloodTechniques.next(Queue.DISC,original.call(i));
    }
    @WrapOperation(method="tickMeteors",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;"),require=2)
    private static Object aci$meteorStep(Iterator<?> i,Operation<Object> original){
        return ScopedBloodTechniques.next(Queue.FALL,original.call(i));
    }
    @WrapOperation(method="tickPools",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=0),require=1)
    private static Object aci$poolStep(Iterator<?> i,Operation<Object> original){
        return ScopedBloodTechniques.next(Queue.POOL,original.call(i));
    }
    @WrapOperation(method="tickMeteors",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodTechnique;land(Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodTechnique$Meteor;Lcom/github/hvnbael/trnightmare/config/ability/magic/NightmareBloodTechniqueConfig$BloodMeteorite;)V"),require=1)
    private static void aci$land(@Coerce Object meteor,@Coerce Object config,Operation<Void> original){
        if(ScopedBloodTechniques.landable())original.call(meteor,config);
    }
    @WrapOperation(method="tickMeteors",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"),require=1)
    private static void aci$lastMeteorCue(ServerLevel w,Player p,double x,double y,double z,SoundEvent s,SoundSource src,float vol,float tone,Operation<Void> original){
        if(ScopedBloodTechniques.sound())original.call(w,p,x,y,z,s,src,vol,tone);
    }
    @WrapOperation(method={"tickDiscs","land","tickPools"},at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=3)
    private static List<LivingEntity> aci$deferredRoster(ServerLevel w,Class<LivingEntity> cls,AABB bounds,
                              Predicate<LivingEntity> nativeFilter,Operation<List<LivingEntity>> original){
        return ScopedBloodTechniques.delayedTargets(w,bounds,nativeFilter,p->original.call(w,cls,bounds,p));
    }
    @WrapOperation(method={"tickDiscs","land"},at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodTechnique;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=2)
    private static boolean aci$deferredDamage(LivingEntity t,DamageSource src,float raw,Operation<Boolean> original){
        return ScopedBloodTechniques.deferredHurt(t,src,raw,()->original.call(t,src,raw));
    }
    @WrapOperation(method="land",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodTechnique;pushAway(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"),require=1)
    private static void aci$deferredPush(LivingEntity t,Vec3 point,double raw,Operation<Void> original){
        if(ScopedBloodTechniques.deferredPush(t,point,raw))original.call(t,point,raw);
    }
    @WrapOperation(method={"tickDiscs","tickPools"},at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodTechnique;bleed(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;I)V"),require=2)
    private static void aci$exactDeferredBleed(LivingEntity t,LivingEntity a,int seconds,Operation<Void> original){
        ScopedBloodTechniques.deferredBleedScope(t,a,seconds,()->original.call(t,a,seconds));
    }
    @WrapOperation(method="bleed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"),require=1)
    private static boolean aci$deferredBleeding(LivingEntity t,MobEffectInstance e,Entity src,Operation<Boolean> original){
        return ScopedBloodTechniques.deferredBleed(t,e,src,()->original.call(t,e,src));
    }
    @WrapOperation(method="tickPools",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"),require=1)
    private static boolean aci$deferredSlow(LivingEntity t,MobEffectInstance e,Entity src,Operation<Boolean> original){
        return ScopedBloodTechniques.deferredSlow(t,e,src,()->original.call(t,e,src));
    }
}
