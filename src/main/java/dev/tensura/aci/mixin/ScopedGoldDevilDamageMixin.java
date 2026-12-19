package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedGoldDevil;
import dev.tensura.aci.ScopedGravityGodOrbit;
import org.objectweb.asm.Opcodes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedGoldDevil.PKG+"SlayerArts$Striker",remap=false)
abstract class ScopedGoldDevilDamageMixin {
    private static final String H="Lnet/minecraft/world/damagesource/DamageSource;";
    @WrapOperation(method="pulse",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,
        target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"),require=1)
    private void aci$onlyExactOrbitPulse(LivingEntity t,int v,Operation<Void> stock){
        if(ScopedGravityGodOrbit.pulseWrite((SlayerArts.Striker)(Object)this,t,v))stock.call(t,v);
    }
    @WrapOperation(method="hit",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt("+H+"F)Z"),require=2)
    private boolean aci$goldDirect(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock){
        var k=(SlayerArts.Striker)(Object)this;
        return ScopedGoldDevil.direct(k,t,d,()->ScopedGravityGodOrbit.direct(k,t,d,n,()->stock.call(t,d,n)));
    }
    @WrapOperation(method="hit",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtDouble(Lnet/minecraft/world/entity/Entity;"+H+"F"+H+"F)Z"),require=1)
    private boolean aci$goldPair(Entity t,DamageSource p,float x,DamageSource q,float y,Operation<Boolean> stock){
        var k=(SlayerArts.Striker)(Object)this;
        return ScopedGoldDevil.split(k,t,p,q,()->ScopedGravityGodOrbit.split(k,t,p,x,q,y,()->stock.call(t,p,x,q,y)));
    }
}
