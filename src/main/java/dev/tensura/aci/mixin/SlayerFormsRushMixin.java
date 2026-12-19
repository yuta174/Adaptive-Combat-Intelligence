package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.SlayerRushes;
import dev.tensura.aci.SlayerSlams;
import dev.tensura.aci.SlayerLines;
import dev.tensura.aci.SlayerBursts;
import dev.tensura.aci.SlayerZones;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
abstract class SlayerFormsRushMixin {
    @ModifyExpressionValue(method="rush",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;dashEnd(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 aci$nativeEnd(Vec3 end,@Local(argsOnly=true) SlayerArts.Striker k){return SlayerRushes.endpoint(k,end);}
    @ModifyExpressionValue(method="rush",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$nativeTargets(List<LivingEntity> nativeTargets,@Local(argsOnly=true) SlayerArts.Striker k){
        return SlayerRushes.recipients(k,nativeTargets);
    }
    @WrapOperation(method="strike",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$singleRushHit(SlayerArts.Striker k,LivingEntity t,float damage,Operation<Boolean> stock){
        return SlayerZones.strike(k,t,()->SlayerBursts.strike(k,t,()->SlayerLines.strike(k,t,()->SlayerSlams.strike(k,t,()->SlayerRushes.strike(k,t,()->stock.call(k,t,damage))))));
    }
    @WrapOperation(method="rush",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$originalPush(LivingEntity t,Vec3 v,double amount,Operation<Void> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        if(SlayerRushes.push(k,t))stock.call(t,v,amount);
    }
    @WrapOperation(method="rush",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
    private static void aci$onlyVerifiedArrival(LivingEntity a,double x,double y,double z,Operation<Void> stock){
        SlayerRushes.move(a,x,y,z,()->stock.call(a,x,y,z));
    }
}
