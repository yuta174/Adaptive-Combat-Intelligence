package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.entity.maker.MoldBeastEntity.Species;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMoldings;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.maker.MoldTechnique",remap=false)
abstract class MoldingTechniqueMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/entity/maker/MoldBeastEntity;summon(Lnet/minecraft/world/entity/LivingEntity;Lcom/github/hvnbael/trnightmare/entity/maker/MoldBeastEntity$Species;Lnet/minecraft/world/damagesource/DamageSource;FF)Z"))
    private boolean aci$certifiedNativeSummon(LivingEntity a,Species species,DamageSource source,float hit,float spec,Operation<Boolean> stock){
        return ScopedMoldings.summon(a,species,source,()->stock.call(a,species,source,hit,spec));
    }
}
