package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedGracePulses;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedGracePulses.COMMON,remap=false)
abstract class ScopedGraceCommonMixin {
    @WrapOperation(method="pay",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private static boolean aci$nativePay(LivingEntity actor,double aura,double mp,Operation<Boolean> stock) {
        return ScopedGracePulses.debit(actor,aura,mp,()->ScopedGraceZones.debit(actor,aura,mp,()->stock.call(actor,aura,mp)));
    }
    @WrapMethod(method="strike")
    private static void aci$nativeStrike(LivingEntity t,DamageSource s,double amount,Operation<Void> stock) {
        if(ScopedGracePulses.strike(t,s,amount)&&ScopedGraceZones.strike(t,s,amount))stock.call(t,s,amount);
    }
}
