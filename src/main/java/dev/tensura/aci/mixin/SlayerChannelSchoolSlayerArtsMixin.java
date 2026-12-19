package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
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
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SchoolSlayerArts",remap=false)
abstract class SlayerChannelSchoolSlayerArtsMixin {
    @Inject(method="startBeam",at=@At("HEAD"))
    private static void aci$startBeam(CallbackInfo ci,@Local(argsOnly=true) SlayerArts.Striker s) {
        SlayerChannels.track(s,s.caster(),s.instance(),s.mode(),Engine.SCHOOL_BEAM);
    }
    @ModifyExpressionValue(method="tickBeams",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts$Beam;striker()Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;",ordinal=0))
    private static SlayerArts.Striker aci$captureBeam(SlayerArts.Striker s,@Share("aciChannel") LocalRef<Object> ref) {
        ref.set(s);return s;
    }
    @ModifyExpressionValue(method="tickBeams",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$filterBeam(List<LivingEntity> candidates,@Share("aciChannel") LocalRef<Object> ref) {
        return SlayerChannels.restrict(ref.get(),candidates,Engine.SCHOOL_BEAM);
    }
    @Inject(method="startCone",at=@At("HEAD"))
    private static void aci$startCone(CallbackInfo ci,@Local(argsOnly=true) SlayerArts.Striker s) {
        SlayerChannels.track(s,s.caster(),s.instance(),s.mode(),Engine.SCHOOL_CONE);
    }
    @ModifyExpressionValue(method="tickCones",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts$Cone;striker()Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;",ordinal=0))
    private static SlayerArts.Striker aci$captureCone(SlayerArts.Striker s,@Share("aciChannel") LocalRef<Object> ref) {
        ref.set(s);return s;
    }
    @ModifyExpressionValue(method="tickCones",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$filterCone(List<LivingEntity> candidates,@Share("aciChannel") LocalRef<Object> ref) {
        return SlayerChannels.restrict(ref.get(),candidates,Engine.SCHOOL_CONE);
    }

    @Inject(method="fire",at=@At("HEAD"))
    private static void aci$startShot(CallbackInfo ci,@Local(argsOnly=true) SlayerArts.Striker s) {
        SlayerChannels.track(s,s.caster(),s.instance(),s.mode(),Engine.SCHOOL_SHOT);
    }
    @ModifyExpressionValue(method="tickShots",at=@At(value="FIELD",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts$Shot;striker:Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;",
        opcode=org.objectweb.asm.Opcodes.GETFIELD,ordinal=0))
    private static SlayerArts.Striker aci$shotFlightScope(SlayerArts.Striker s,@Share("aciShot") LocalRef<Object> ref) {
        ref.set(s);return s;
    }
    @ModifyExpressionValue(method="tickShots",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$shotCollision(List<LivingEntity> candidates,@Share("aciShot") LocalRef<Object> ref) {
        return SlayerChannels.restrict(ref.get(),candidates,Engine.SCHOOL_SHOT);
    }
    @ModifyExpressionValue(method="finish",at=@At(value="FIELD",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts$Shot;striker:Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;",
        opcode=org.objectweb.asm.Opcodes.GETFIELD,ordinal=0))
    private static SlayerArts.Striker aci$shotTerminalScope(SlayerArts.Striker s,@Share("aciShot") LocalRef<Object> ref) {
        ref.set(s);return s;
    }
    @ModifyExpressionValue(method="finish",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$shotSplash(List<LivingEntity> candidates,@Share("aciShot") LocalRef<Object> ref) {
        return SlayerChannels.restrict(ref.get(),candidates,Engine.SCHOOL_SHOT);
    }
}
