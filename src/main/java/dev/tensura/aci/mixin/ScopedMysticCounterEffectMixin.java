package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMysticCounter;
import io.github.manasmods.manascore.network.api.util.Changeable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="io.github.Memoires.mysticism.effect.ability.CounteringEffect",remap=false)
abstract class ScopedMysticCounterEffectMixin implements ScopedMysticCounter.Guard {
    @WrapMethod(method="onBeingDamaged")
    private boolean aci$counter(LivingEntity a,DamageSource hit,Changeable<Float> damage,Operation<Boolean> original){
        return ScopedMysticCounter.react(a,hit,()->original.call(a,hit,damage));
    }
    @WrapOperation(method="onBeingDamaged",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$recipient(LivingEntity target,MobEffectInstance proposed,Entity source,Operation<Boolean> original){
        return ScopedMysticCounter.apply(target,proposed,source,()->original.call(target,proposed,source));
    }
}
