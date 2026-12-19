package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTime;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets=ScopedTime.PKG+"JuliusMagic",remap=false)
public abstract class ScopedTimeStealEffectsMixin {
    @WrapOperation(method="stealTouch",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private static boolean aci$touch(LivingEntity t,DamageSource d,float hit,boolean mode,Operation<Boolean> stock){
        return ScopedTime.damage(t,d,hit,()->stock.call(t,d,hit,mode));
    }
    @WrapOperation(method="stealTouch",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$slow(LivingEntity t,MobEffectInstance status,Entity a,Operation<Boolean> stock){
        return ScopedTime.slow(t,status,a)&&stock.call(t,status,a);
    }
    @WrapOperation(method="stealTouch",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/time/JuliusMagic;addReserve(Lnet/minecraft/world/entity/LivingEntity;F)F"))
    private static float aci$reserve(LivingEntity a,float amount,Operation<Float> stock){
        return ScopedTime.reserve(a,amount,()->stock.call(a,amount));
    }
}
