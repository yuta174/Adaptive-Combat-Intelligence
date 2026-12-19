package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSkySupport;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.event.DragonSlayerMagicHandler",remap=false)
public abstract class ScopedSkyIncomingMixin {
    @WrapOperation(method="onSkyEnchantDamage",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/wind/skydragon/SkyDragonMagic;takenMultiplier(Lnet/minecraft/world/entity/LivingEntity;)F"))
    private static float aci$scopeArmor(LivingEntity t,Operation<Float> stock,LivingIncomingDamageEvent event){
        return ScopedSkySupport.damageFactor(t,event.getSource(),()->stock.call(t));
    }
}
