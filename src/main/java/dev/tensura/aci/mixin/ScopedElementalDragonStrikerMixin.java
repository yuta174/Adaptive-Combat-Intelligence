package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit$Striker",remap=false)
public abstract class ScopedElementalDragonStrikerMixin {
    @WrapOperation(method="hit",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/DualDragon;strikeBonus(Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit$Striker;)F"))
    private float aci$oneStrikeBonus(DragonSlayerKit.Striker c,Operation<Float> stock,LivingEntity t,float d){
        return dev.tensura.aci.ScopedDualDragonForms.outgoing(c,t)?stock.call(c):1F;
    }
    @WrapOperation(method="hit",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/dualdragon/DualDragon;afterStrike(Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit$Striker;Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private void aci$guardNewDualMode(DragonSlayerKit.Striker c,LivingEntity t,float d,Operation<Void> stock){
        if(GrimoireBursts.elementalAfterStrike(c,t)&&dev.tensura.aci.ScopedDualDragonForms.outgoing(c,t))stock.call(c,t,d);
    }
}
