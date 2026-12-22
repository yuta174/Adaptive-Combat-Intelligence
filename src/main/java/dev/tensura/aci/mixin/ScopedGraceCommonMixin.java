package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedGracePulses;
import dev.tensura.aci.ScopedGraceZones;
import org.objectweb.asm.Opcodes;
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
    @WrapOperation(method="strike",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,
        target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private static void aci$waterIFrame(LivingEntity target,int timer,Operation<Void> stock,
                                        LivingEntity original,DamageSource source,double amount){
        ScopedGraceZones.waterIFrame(target,timer,source,()->stock.call(target,timer));
    }
    @WrapOperation(method="strike",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$waterNativeDamage(LivingEntity target,DamageSource source,float amount,Operation<Boolean> stock){
        return ScopedGraceZones.waterHurt(target,source,amount,()->stock.call(target,source,amount));
    }
    @WrapMethod(method="strike")
    private static void aci$nativeStrike(LivingEntity t,DamageSource s,double amount,Operation<Void> stock) {
        if(ScopedGracePulses.strike(t,s,amount)&&ScopedGraceZones.strike(t,s,amount))stock.call(t,s,amount);
    }
}
