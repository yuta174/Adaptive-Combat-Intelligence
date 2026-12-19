package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import dev.tensura.aci.ScopedNightmareHybridStatus;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.effect.BleedingEffect",remap=false)
abstract class ScopedBloodDeferredTickMixin {
    @Unique private static final ThreadLocal<ScopedNightmareHybridStatus.Mark> ACI_BLEED=new ThreadLocal<>();
    @WrapMethod(method="applyEffectTick")
    private boolean aci$holdExactBleedCarrier(LivingEntity t,int amp,Operation<Boolean> original){
        var owned=ScopedNightmareHybridStatus.capture(t,t.getEffect(NightmareMobEffects.BLEEDING));
        var old=ACI_BLEED.get();
        if(owned!=null&&!ScopedNightmareHybridStatus.mayTick(owned,t))return true;
        ACI_BLEED.set(owned);
        try{return original.call(t,amp);}finally{if(old==null)ACI_BLEED.remove();else ACI_BLEED.set(old);}
    }
    @WrapOperation(method="applyEffectTick",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I",opcode=Opcodes.PUTFIELD),require=1)
    private void aci$bleedIFrames(LivingEntity t,int value,Operation<Void> original){
        var x=ACI_BLEED.get();
        if(ScopedNightmareHybridStatus.mayTick(x,t))original.call(t,value);
    }
    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1)
    private boolean aci$scopedNativeDamage(LivingEntity t,DamageSource d,float amount,Operation<Boolean> original){
        var x=ACI_BLEED.get();
        return ScopedNightmareHybridStatus.mayBleedDamage(x,t,d,amount)&&original.call(t,d,amount);
    }
}
