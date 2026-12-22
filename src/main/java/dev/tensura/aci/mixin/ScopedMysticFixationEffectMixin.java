package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMysticFixation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets="io.github.Memoires.mysticism.effect.ability.FixationEffect",remap=false)
abstract class ScopedMysticFixationEffectMixin {
    @WrapOperation(method="tryApply",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private static boolean aci$native(LivingEntity target,MobEffectInstance effect,Operation<Boolean> original){
        return ScopedMysticFixation.install(target,effect,()->original.call(target,effect));
    }
}
