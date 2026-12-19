package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.SlayerChannels;
import dev.tensura.aci.SlayerChannels.Engine;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.GodSlayerArts",remap=false)
abstract class SlayerChannelGodSlayerArtsMixin {
    @Inject(method="startBeam",at=@At("HEAD"))
    private static void aci$startBeam(CallbackInfo ci,@Local(argsOnly=true) SlayerArts.Striker s) {
        SlayerChannels.track(s,s.caster(),s.instance(),s.mode(),Engine.GOD_BEAM);
    }
    @ModifyExpressionValue(method="tickBeams",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/GodSlayerArts$Beam;striker()Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;",ordinal=0))
    private static SlayerArts.Striker aci$captureBeam(SlayerArts.Striker s,@Share("aciChannel") LocalRef<Object> ref) {
        ref.set(s);return s;
    }
    @ModifyExpressionValue(method="tickBeams",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$filterBeam(List<LivingEntity> candidates,@Share("aciChannel") LocalRef<Object> ref) {
        return SlayerChannels.restrict(ref.get(),candidates,Engine.GOD_BEAM);
    }
    @Inject(method="startBreath",at=@At("HEAD"))
    private static void aci$startBreath(CallbackInfo ci,@Local(argsOnly=true) SlayerArts.Striker s) {
        SlayerChannels.track(s,s.caster(),s.instance(),s.mode(),Engine.GOD_BREATH);
    }
    @ModifyExpressionValue(method="tickBreaths",at=@At(value="FIELD",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/GodSlayerArts$Breath;striker:Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;",opcode=org.objectweb.asm.Opcodes.GETFIELD,ordinal=0))
    private static SlayerArts.Striker aci$captureBreath(SlayerArts.Striker s,@Share("aciChannel") LocalRef<Object> ref) {
        ref.set(s);return s;
    }
    @ModifyExpressionValue(method="tickBreaths",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$filterBreath(List<LivingEntity> candidates,@Share("aciChannel") LocalRef<Object> ref) {
        return SlayerChannels.restrict(ref.get(),candidates,Engine.GOD_BREATH);
    }

    @Inject(method="launchBall",at=@At("HEAD"))
    private static void aci$startShot(CallbackInfo ci,@Local(argsOnly=true) SlayerArts.Striker s) {
        SlayerChannels.track(s,s.caster(),s.instance(),s.mode(),Engine.GOD_SHOT);
    }
    @ModifyExpressionValue(method="tickBalls",at=@At(value="FIELD",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/GodSlayerArts$Ball;striker:Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;",
        opcode=org.objectweb.asm.Opcodes.GETFIELD,ordinal=0))
    private static SlayerArts.Striker aci$shotFlightScope(SlayerArts.Striker s,@Share("aciShot") LocalRef<Object> ref) {
        ref.set(s);return s;
    }
    @ModifyExpressionValue(method="tickBalls",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$shotCollision(List<LivingEntity> candidates,@Share("aciShot") LocalRef<Object> ref) {
        return SlayerChannels.restrict(ref.get(),candidates,Engine.GOD_SHOT);
    }
    @ModifyExpressionValue(method="explode",at=@At(value="FIELD",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/GodSlayerArts$Ball;striker:Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;",
        opcode=org.objectweb.asm.Opcodes.GETFIELD,ordinal=0))
    private static SlayerArts.Striker aci$shotTerminalScope(SlayerArts.Striker s,@Share("aciShot") LocalRef<Object> ref) {
        ref.set(s);return s;
    }
    @ModifyExpressionValue(method="explode",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$shotSplash(List<LivingEntity> candidates,@Share("aciShot") LocalRef<Object> ref) {
        return SlayerChannels.restrict(ref.get(),candidates,Engine.GOD_SHOT);
    }
    @WrapOperation(method="explode",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;hit(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$kagutsuchiDirect(SlayerArts.Striker k,LivingEntity t,float damage,Operation<Boolean> stock){
        return SlayerChannels.kagutsuchiHit(k,t,damage,true,()->stock.call(k,t,damage));
    }
    @WrapOperation(method="explode",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$kagutsuchiSplash(SlayerArts.Striker k,LivingEntity t,float damage,Operation<Boolean> stock){
        return SlayerChannels.kagutsuchiHit(k,t,damage,false,()->stock.call(k,t,damage));
    }
    @WrapOperation(method="explode",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts;blackBurn(Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;Lnet/minecraft/world/entity/LivingEntity;F)V"),require=2)
    private static void aci$kagutsuchiBurn(SlayerArts.Striker k,LivingEntity t,float seconds,Operation<Void> stock){
        if(SlayerChannels.kagutsuchiEffect(k,t))stock.call(k,t,seconds);
    }
    @WrapOperation(method="explode",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$kagutsuchiDirectPush(LivingEntity t,Vec3 dir,double power,Operation<Void> stock,@Share("aciShot") LocalRef<Object> ref){
        if(SlayerChannels.kagutsuchiEffect(ref.get(),t))stock.call(t,dir,power);
    }
    @WrapOperation(method="explode",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;pushFrom(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$kagutsuchiSplashPush(LivingEntity t,Vec3 center,double power,Operation<Void> stock,@Share("aciShot") LocalRef<Object> ref){
        if(SlayerChannels.kagutsuchiEffect(ref.get(),t))stock.call(t,center,power);
    }
}
