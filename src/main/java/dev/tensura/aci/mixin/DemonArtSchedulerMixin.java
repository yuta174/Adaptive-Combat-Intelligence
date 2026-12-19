package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.DemonChannels;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.demon.DemonArts",remap=false)
abstract class DemonArtSchedulerMixin {
    @WrapOperation(method="schedule",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$identifyNativeTask(List<?> tasks,Object task,Operation<Boolean> orig,@Local(argsOnly=true) LivingEntity actor){
        return DemonChannels.enqueue(task,actor,()->orig.call(tasks,task));
    }
    @ModifyExpressionValue(method="onServerTick",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;"))
    private static Object aci$current(Object task,@Share("aciDemon") LocalRef<Object> ref){
        ref.set(task);return task;
    }
    @WrapOperation(method="onServerTick",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/demon/DemonArts$Step;run(I)Z"))
    private static boolean aci$scopedStep(@Coerce Object step,int age,Operation<Boolean> orig,@Share("aciDemon") LocalRef<Object> task){
        return DemonChannels.step(task.get(),age,()->orig.call(step,age));
    }
    @ModifyExpressionValue(method={"lambda$breath$2","lambda$darkBurn$5","strikeLine"},at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=3)
    private static List<Entity> aci$nativeCandidates(List<Entity> list,@Local(argsOnly=true) LivingEntity actor){
        return DemonChannels.recipients(actor,list);
    }
    @WrapOperation(method={"lambda$breath$2","lambda$darkBurn$5","strikeLine"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=3)
    private static boolean aci$liveImpact(LivingEntity target,DamageSource type,float amount,Operation<Boolean> orig){
        return DemonChannels.effect(target)&&orig.call(target,type,amount);
    }
    @WrapOperation(method={"lambda$breath$2","lambda$darkBurn$5"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;igniteForSeconds(F)V"),require=2)
    private static void aci$scopedFire(LivingEntity target,float seconds,Operation<Void> orig){
        if(DemonChannels.effect(target))orig.call(target,seconds);
    }
    @WrapOperation(method="lambda$darkBurn$5",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$scopedBurn(LivingEntity target,MobEffectInstance effect,Entity actor,Operation<Boolean> orig){
        return DemonChannels.effect(target)&&orig.call(target,effect,actor);
    }
    @WrapOperation(method="strikeLine",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private static void aci$scopedKnockback(LivingEntity target,Vec3 move,Operation<Void> orig){
        if(DemonChannels.effect(target))orig.call(target,move);
    }
    @WrapOperation(method={"lambda$voidRay$3","greyRay"},at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/demon/DemonArts;rayEnd(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 aci$fullNativeRay(ServerLevel l,LivingEntity a,Vec3 from,Vec3 dir,double distance,Operation<Vec3> orig){
        var end=orig.call(l,a,from,dir,distance);
        DemonChannels.rayEndpoint(a,from,end,distance);
        return end;
    }
    @WrapOperation(method={"lambda$voidRay$3","greyRay"},at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/demon/DemonArts;blast(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;F)V"))
    private static void aci$noScopedBlast(ServerLevel l,ManasSkillInstance i,LivingEntity a,Vec3 at,float size,Operation<Void> orig){
        if(DemonChannels.unscopedTerrain())orig.call(l,i,a,at,size);
    }
    @WrapOperation(method="lambda$breath$2",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private static boolean aci$noScopedTerrain(ServerLevel l,BlockPos p,BlockState s,Operation<Boolean> orig){
        return DemonChannels.unscopedTerrain()&&orig.call(l,p,s);
    }
}
