package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.SlayerCoatings;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts",remap=false)
abstract class SlayerCoatingPendingMixin {
    @WrapOperation(method="tickPending",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$stillOriginal(SlayerArts.Striker k,LivingEntity t,float amount,Operation<Boolean> stock){
        return SlayerCoatings.pending(k,t,()->stock.call(k,t,amount));
    }
}
