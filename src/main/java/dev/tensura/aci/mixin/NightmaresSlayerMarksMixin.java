package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.SlayerMarks;
import dev.tensura.aci.SlayerVolley;
import dev.tensura.aci.SlayerLines;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets=SlayerMarks.FORMS,remap=false)
public abstract class NightmaresSlayerMarksMixin {
    @WrapOperation(method="mark",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;lookTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$commitTarget(LivingEntity caster,double range,Operation<LivingEntity> original,
            @Local(argsOnly=true) SlayerArts.Striker striker) {
        return SlayerMarks.queueTarget(caster,original.call(caster,range),striker,striker.caster(),
            striker.instance(),striker.mode(),striker.scale());
    }

    @Inject(method="strike",at=@At("HEAD"),cancellable=true)
    private static void aci$permitStrike(SlayerArts.Striker striker,LivingEntity target,float damage,float seconds,CallbackInfo ci) {
        if(!SlayerMarks.permit(striker,target,damage,seconds))ci.cancel();
    }

    @Inject(method={"line","cone"},at=@At("HEAD"))
    private static void aci$launch(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> ci,
            @Local(argsOnly=true) SlayerArts.Striker striker){
        SlayerVolley.track(striker,striker.caster(),striker.instance(),striker.mode());
    }

    @ModifyExpressionValue(method="tickLines",at=@At(value="INVOKE",ordinal=0,
        target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms$Line;striker()Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;"))
    private static SlayerArts.Striker aci$captureLine(SlayerArts.Striker key,@Share("volley") LocalRef<Object> ref){
        ref.set(key);return key;
    }
    @ModifyExpressionValue(method="tickLines",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$filterLine(List<LivingEntity> list,@Share("volley") LocalRef<Object> ref){
        return SlayerLines.recipients(ref.get(),SlayerVolley.restrict(ref.get(),list));
    }
    @WrapOperation(method="tickLines",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private static void aci$validLinePush(LivingEntity t,double a,double b,double c,Operation<Void> original,@Share("volley") LocalRef<Object> ref){
        if(SlayerLines.push(ref.get(),t))original.call(t,a,b,c);
    }

    @ModifyExpressionValue(method="tickCones",at=@At(value="INVOKE",ordinal=0,
        target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms$Cone;striker()Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;"))
    private static SlayerArts.Striker aci$captureCone(SlayerArts.Striker key,@Share("volley") LocalRef<Object> ref){
        ref.set(key);return key;
    }
    @ModifyExpressionValue(method="tickCones",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$filterCone(List<LivingEntity> list,@Share("volley") LocalRef<Object> ref){
        return SlayerVolley.restrict(ref.get(),list);
    }
}
