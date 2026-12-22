package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedArcaneBeams;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts$Striker",remap=false)
abstract class ScopedArcaneBeamImpactMixin {
    @WrapOperation(method="pulse",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"),require=1)
    private void aci$authorizedNativeReset(LivingEntity t,int v,Operation<Void> stock){
        if(ScopedArcaneBeams.late((SlayerArts.Striker)(Object)this,t))stock.call(t,v);
    }
    @WrapOperation(method="hit",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=2)
    private boolean aci$authorizedNativeHurt(LivingEntity t,DamageSource s,float v,Operation<Boolean> stock){
        return ScopedArcaneBeams.late((SlayerArts.Striker)(Object)this,t)&&ScopedArcaneBeams.write(t,s)&&stock.call(t,s,v);
    }
}
