package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.SlayerBursts;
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
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
abstract class SlayerFormsBurstMixin {
    @Shadow @Final private static List<?> BURSTS;
    @WrapOperation(method="burst",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$nativeQueue(List<?> q,Object o,Operation<Boolean> stock,@Local(argsOnly=true) SlayerArts.Striker k,
            @Local(ordinal=0) Vec3 center,@Local(ordinal=0) int delay){
        return SlayerBursts.enqueue(k,o,center,delay,()->stock.call(q,o));
    }
    @Inject(method="tickBursts",at=@At("HEAD"))
    private static void aci$prune(MinecraftServer server,CallbackInfo ci){SlayerBursts.sweep(BURSTS,server);}
    @ModifyExpressionValue(method="tickBursts",at=@At(value="INVOKE",ordinal=0,
        target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms$Burst;striker()Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;"))
    private static SlayerArts.Striker aci$key(SlayerArts.Striker k,@Share("burst") LocalRef<Object> ref){ref.set(k);return k;}
    @WrapOperation(method="tickBursts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;pullToward(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DD)V"))
    private static void aci$pull(ServerLevel l,LivingEntity a,Vec3 center,double size,double amount,Operation<Void> stock,@Share("burst") LocalRef<Object> ref){
        SlayerBursts.pull(ref.get(),()->stock.call(l,a,center,size,amount));
    }
    @ModifyExpressionValue(method="pullToward",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$pullOnlyOriginal(List<LivingEntity> found){return SlayerBursts.pulled(found);}
    @ModifyExpressionValue(method="tickBursts",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$impactOnlyOriginal(List<LivingEntity> found,@Share("burst") LocalRef<Object> ref){
        return SlayerBursts.recipients(ref.get(),found);
    }
    @WrapOperation(method="tickBursts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;pushFrom(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$impactPush(LivingEntity t,Vec3 point,double force,Operation<Void> stock,@Share("burst") LocalRef<Object> ref){
        if(SlayerBursts.push(ref.get(),t))stock.call(t,point,force);
    }
}
