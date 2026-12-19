package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ConeArt;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.SlayerGravityCones;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
abstract class SlayerFormsGravityConeMixin {
    @Shadow @Final private static List<?> CONES;
    @WrapOperation(method="cone",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$ownNativeCone(List<?> q,Object nativeTask,Operation<Boolean> stock,
        @Local(ordinal=0) SlayerArts.Striker k,@Local(argsOnly=true) ConeArt art){
        return SlayerGravityCones.enqueue(k,nativeTask,art,()->stock.call(q,nativeTask));
    }
    @Inject(method="tickCones",at=@At("HEAD"))
    private static void aci$prune(MinecraftServer s,CallbackInfo ci){SlayerGravityCones.sweep(CONES,s);}
    @ModifyExpressionValue(method="tickCones",at=@At(value="INVOKE",ordinal=0,target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms$Cone;striker()Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;"))
    private static SlayerArts.Striker aci$identity(SlayerArts.Striker k,@Share("gravityCone") LocalRef<Object> ref){ref.set(k);return k;}
    @ModifyExpressionValue(method="tickCones",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$original(List<LivingEntity> results,@Share("gravityCone") LocalRef<Object> ref){return SlayerGravityCones.recipients(ref.get(),results);}
    @WrapOperation(method="strike",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$onePulse(SlayerArts.Striker k,LivingEntity t,float power,Operation<Boolean> stock){return SlayerGravityCones.pulse(k,t,()->stock.call(k,t,power));}
    @WrapOperation(method="tickCones",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$onlyValidPush(LivingEntity t,Vec3 v,double power,Operation<Void> stock,@Share("gravityCone") LocalRef<Object> ref){
        if(SlayerGravityCones.shove(ref.get(),t))stock.call(t,v,power);
    }
}
