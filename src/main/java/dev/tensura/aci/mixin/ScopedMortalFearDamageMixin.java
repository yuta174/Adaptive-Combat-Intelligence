package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNightmareHybridStatus;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets="io.github.manasmods.tensura.effect.FearEffect",remap=false)
abstract class ScopedMortalFearDamageMixin {
    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$originalSourcedFear(LivingEntity t,DamageSource source,float amount,Operation<Boolean> original){
        var nativeEffect=t.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.FEAR));
        var m=ScopedNightmareHybridStatus.capture(t,nativeEffect);
        return ScopedNightmareHybridStatus.mayFearDamage(m,t,source,amount)&&original.call(t,source,amount);
    }
}