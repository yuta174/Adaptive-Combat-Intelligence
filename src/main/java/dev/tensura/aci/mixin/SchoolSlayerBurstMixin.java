package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.SchoolBursts;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SchoolSlayerArts",remap=false)
abstract class SchoolSlayerBurstMixin {
    @Shadow @Final private static List<?> BURSTS;
    @WrapOperation(method="startBurst",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$queueBurst(List<?> q,Object task,Operation<Boolean> stock,@Local(argsOnly=true) SlayerArts.Striker k,
            @Local Vec3 center,@Local(argsOnly=true,ordinal=0) int fx,@Local(argsOnly=true,ordinal=1) int delay,
            @Local(argsOnly=true,ordinal=0) double range,@Local(argsOnly=true,ordinal=1) double radius){
        return SchoolBursts.enqueue(k,task,center,delay,radius,range,fx,()->stock.call(q,task));
    }
    @Inject(method="tickBursts",at=@At("HEAD"))
    private static void aci$pruneBursts(MinecraftServer server,CallbackInfo ci){SchoolBursts.sweep(BURSTS,server);}
    @ModifyExpressionValue(method="tickBursts",at=@At(value="INVOKE",ordinal=0,
        target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts$Burst;striker()Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;"))
    private static SlayerArts.Striker aci$key(SlayerArts.Striker k,@Share("aciSchoolBurst") LocalRef<Object> ref){ref.set(k);return k;}
    @ModifyExpressionValue(method="tickBursts",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$burstRecipients(List<LivingEntity> stock,@Share("aciSchoolBurst") LocalRef<Object> ref){return SchoolBursts.recipients(ref.get(),stock);}
    @WrapOperation(method="tickBursts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$burstPulse(SlayerArts.Striker k,LivingEntity t,float n,Operation<Boolean> stock){return SchoolBursts.strike(k,t,()->stock.call(k,t,n));}
    @WrapOperation(method="tickBursts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;pushFrom(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$pushFrom(LivingEntity t,Vec3 at,double n,Operation<Void> stock,@Share("aciSchoolBurst") LocalRef<Object> ref){
        if(SchoolBursts.recipient(ref.get(),t))stock.call(t,at,n);
    }
    @WrapOperation(method="tickBursts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts;flash(Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private static void aci$flash(LivingEntity t,float n,Operation<Void> stock,@Share("aciSchoolBurst") LocalRef<Object> ref){
        if(SchoolBursts.recipient(ref.get(),t))stock.call(t,n);
    }
    @WrapOperation(method="tickBursts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts;sanctify(Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private static void aci$sanctify(LivingEntity t,float n,Operation<Void> stock,@Share("aciSchoolBurst") LocalRef<Object> ref){
        if(SchoolBursts.recipient(ref.get(),t))stock.call(t,n);
    }
    @WrapOperation(method="tickBursts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts;sealHealing(Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private static void aci$sealHealing(LivingEntity t,int n,Operation<Void> stock,@Share("aciSchoolBurst") LocalRef<Object> ref){
        if(SchoolBursts.recipient(ref.get(),t))stock.call(t,n);
    }
    @WrapOperation(method="tickBursts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts;encase(Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private static void aci$encase(LivingEntity t,int n,Operation<Void> stock,@Share("aciSchoolBurst") LocalRef<Object> ref){
        if(SchoolBursts.recipient(ref.get(),t))stock.call(t,n);
    }
}
