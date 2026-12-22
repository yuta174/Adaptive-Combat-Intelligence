package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.SlayerHolds;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SchoolSlayerArts",remap=false)
abstract class SchoolDarkHoldMixin {
    @Shadow @Final private static List<?> HOLDS;
    @WrapOperation(method="grasp",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;lookTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$chosen(LivingEntity a,double range,Operation<LivingEntity> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        return SlayerHolds.nativePick(k,stock.call(a,range),true);
    }
    @WrapOperation(method="grasp",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$queue(List<?> queue,Object hold,Operation<Boolean> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        return SlayerHolds.enqueue(k,hold,true,()->stock.call(queue,hold));
    }
    @Inject(method="tickHolds",at=@At("HEAD"))
    private static void aci$prune(MinecraftServer server,CallbackInfo ci){SlayerHolds.sweep(HOLDS,server,true);}
    @WrapOperation(method="tickHolds",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$authorizedPulse(SlayerArts.Striker k,LivingEntity t,float amt,Operation<Boolean> stock){
        return SlayerHolds.beginPulse(k,t)&&stock.call(k,t,amt)&&SlayerHolds.pulse(k,t);
    }
}
