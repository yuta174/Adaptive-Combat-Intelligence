package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.SlayerChannels;
import dev.tensura.aci.SlayerChannels.Engine;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
abstract class SlayerChannelSlayerFormsMixin {
    @Inject(method="beam",at=@At("HEAD"))
    private static void aci$startBeam(CallbackInfoReturnable<Boolean> ci,@Local(argsOnly=true) SlayerArts.Striker s) {
        SlayerChannels.track(s,s.caster(),s.instance(),s.mode(),Engine.FORMS_BEAM);
    }
    @ModifyExpressionValue(method="tickBeams",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms$Beam;striker()Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;",ordinal=0))
    private static SlayerArts.Striker aci$captureBeam(SlayerArts.Striker s,@Share("aciChannel") LocalRef<Object> ref) {
        ref.set(s);return s;
    }
    @ModifyExpressionValue(method="tickBeams",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$filterBeam(List<LivingEntity> candidates,@Share("aciChannel") LocalRef<Object> ref) {
        return SlayerChannels.restrict(ref.get(),candidates,Engine.FORMS_BEAM);
    }

    @Inject(method="shoot",at=@At("HEAD"))
    private static void aci$startShot(CallbackInfoReturnable<Boolean> ci,@Local(argsOnly=true) SlayerArts.Striker s) {
        SlayerChannels.track(s,s.caster(),s.instance(),s.mode(),Engine.FORMS_SHOT);
    }
    @ModifyExpressionValue(method="tickShots",at=@At(value="FIELD",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms$Shot;striker:Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;",
        opcode=org.objectweb.asm.Opcodes.GETFIELD,ordinal=0))
    private static SlayerArts.Striker aci$shotFlightScope(SlayerArts.Striker s,@Share("aciShot") LocalRef<Object> ref) {
        ref.set(s);return s;
    }
    @ModifyExpressionValue(method="tickShots",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$shotCollision(List<LivingEntity> candidates,@Share("aciShot") LocalRef<Object> ref) {
        return SlayerChannels.restrict(ref.get(),candidates,Engine.FORMS_SHOT);
    }
    @ModifyExpressionValue(method="finish",at=@At(value="FIELD",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms$Shot;striker:Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;",
        opcode=org.objectweb.asm.Opcodes.GETFIELD,ordinal=0))
    private static SlayerArts.Striker aci$shotTerminalScope(SlayerArts.Striker s,@Share("aciShot") LocalRef<Object> ref) {
        ref.set(s);return s;
    }
    @ModifyExpressionValue(method="finish",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$shotSplash(List<LivingEntity> candidates,@Share("aciShot") LocalRef<Object> ref) {
        return SlayerChannels.restrict(ref.get(),candidates,Engine.FORMS_SHOT);
    }

    @WrapOperation(method="tickShots",at=@At(value="INVOKE",
      target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;pullToward(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DD)V"))
    private static void aci$noUnexpectedPull(ServerLevel level,LivingEntity caster,Vec3 center,double radius,double power,
       Operation<Void> stock,@Share("aciShot") LocalRef<Object> ref) {
        if(!SlayerChannels.noPull(ref.get()))stock.call(level,caster,center,radius,power);
    }
}
