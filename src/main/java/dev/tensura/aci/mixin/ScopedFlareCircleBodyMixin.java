package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.tensura.aci.*;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.magic.barrier.FlareCircleEntity;
import io.github.manasmods.tensura.storage.Alignment;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=FlareCircleEntity.class,remap=false)
abstract class ScopedFlareCircleBodyMixin implements ScopedFlameJails.BodyHook {
    @Inject(method="canHitEntity",at=@At("RETURN"),cancellable=true,require=1)
    private void aci$originalPulse(Entity e,CallbackInfoReturnable<Boolean> cir) {
        var b=(FlareCircleEntity)(Object)this;
        if(ScopedFlameJails.marked(b)&&(!(e instanceof LivingEntity t)||!ScopedFlameJailBodyRules.pulse(b,t)))
            cir.setReturnValue(false);
    }

    @Inject(method="applyEffect",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$beforeInheritedPulse(LivingEntity t,CallbackInfo ci) {
        var b=(FlareCircleEntity)(Object)this;
        if(ScopedFlameJails.marked(b)&&!ScopedFlameJailBodyRules.pulse(b,t)) ci.cancel();
    }

    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/storage/Alignment;shouldConsumeAir(Lnet/minecraft/world/entity/LivingEntity;)Z"),require=1)
    private boolean aci$nativeAirSubject(LivingEntity t,Operation<Boolean> stock) {
        var b=(FlareCircleEntity)(Object)this;
        return (!ScopedFlameJails.marked(b)||ScopedFlameJailBodyRules.pulse(b,t)
            &&TensuraStorages.getExistenceFrom(t)!=null)&&stock.call(t);
    }

    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",ordinal=0,
        target="Lnet/minecraft/world/entity/LivingEntity;setAirSupply(I)V"),require=1)
    private void aci$decreaseByNativeThirty(LivingEntity t,int value,Operation<Void> stock,
            @Share("aci$flareAir") LocalBooleanRef decremented) {
        var b=(FlareCircleEntity)(Object)this;
        if(!ScopedFlameJails.marked(b)) {stock.call(t,value);return;}
        decremented.set(false);
        if(!ScopedFlameJailBodyRules.pulse(b,t)||TensuraStorages.getExistenceFrom(t)==null
            ||!Alignment.shouldConsumeAir(t)||t.getAirSupply()<Integer.MIN_VALUE+30||value!=t.getAirSupply()-30)
            return;
        stock.call(t,value);
        decremented.set(t.getAirSupply()==value);
    }

    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",ordinal=1,
        target="Lnet/minecraft/world/entity/LivingEntity;setAirSupply(I)V"),require=1)
    private void aci$exactMinusTwentyOnly(LivingEntity t,int value,Operation<Void> stock,
            @Share("aci$flareAir") LocalBooleanRef decremented,@Share("aci$flareReset") LocalBooleanRef reset) {
        var b=(FlareCircleEntity)(Object)this;
        if(!ScopedFlameJails.marked(b)) {stock.call(t,value);return;}
        reset.set(false);
        if(!decremented.get()||value!=0||t.getAirSupply()!=-20||!ScopedFlameJailBodyRules.pulse(b,t)) return;
        stock.call(t,0);reset.set(t.getAirSupply()==0);
    }

    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1)
    private boolean aci$nativeUncreditedSuffocation(LivingEntity t,DamageSource source,float damage,Operation<Boolean> stock,
            @Share("aci$flareReset") LocalBooleanRef reset) {
        var b=(FlareCircleEntity)(Object)this;
        if(!ScopedFlameJails.marked(b)) return stock.call(t,source,damage);
        return reset.get()&&damage==2f&&t.getAirSupply()==0&&ScopedFlameJailBodyRules.pulse(b,t)
            &&source.is(TensuraDamageTypes.SUFFOCATE)&&source.getDirectEntity()==null&&source.getEntity()==null
            &&stock.call(t,source,damage);
    }
}
