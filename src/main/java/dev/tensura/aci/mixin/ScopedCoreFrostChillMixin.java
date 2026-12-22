package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedFrostBlizzard;
import io.github.manasmods.tensura.effect.ChillEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
@Mixin(value=ChillEffect.class,remap=false)
abstract class ScopedCoreFrostChillMixin {
    @WrapMethod(method="applyEffectTick")
    private boolean aci$nativeChill(LivingEntity a,int amp,Operation<Boolean> stock){
        return ScopedFrostBlizzard.tickChill(a,amp,()->stock.call(a,amp));
    }
}
