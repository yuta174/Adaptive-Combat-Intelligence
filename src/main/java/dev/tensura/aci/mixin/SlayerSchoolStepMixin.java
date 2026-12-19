package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.SlayerSteps;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SchoolSlayerArts",remap=false)
abstract class SlayerSchoolStepMixin {
    @ModifyExpressionValue(method="flashStep",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;dashEnd(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 aci$nativeEnd(Vec3 end,@Local(argsOnly=true) SlayerArts.Striker k){return SlayerSteps.endpoint(k,end);}
    @ModifyExpressionValue(method="flashStep",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$originalLane(List<LivingEntity> nativeTargets,@Local(argsOnly=true) SlayerArts.Striker k){return SlayerSteps.recipients(k,nativeTargets);}
    @ModifyExpressionValue(method="shadeStep",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;lookTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$originalRay(LivingEntity nativeTarget,@Local(argsOnly=true) SlayerArts.Striker k){return SlayerSteps.ray(k,nativeTarget);}
    @WrapOperation(method={"flashStep","shadeStep"},at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$once(SlayerArts.Striker k,LivingEntity t,float power,Operation<Boolean> stock){return SlayerSteps.strike(k,t,()->stock.call(k,t,power));}
    @WrapOperation(method="flashStep",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
    private static void aci$flashLanding(LivingEntity a,double x,double y,double z,Operation<Void> stock){SlayerSteps.move(a,x,y,z,true,()->stock.call(a,x,y,z));}
    @WrapOperation(method="shadeStep",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;moveTo(DDDFF)V"))
    private static void aci$shadeLanding(LivingEntity a,double x,double y,double z,float yaw,float pitch,Operation<Void> stock){SlayerSteps.move(a,x,y,z,false,()->stock.call(a,x,y,z,yaw,pitch));}
}
