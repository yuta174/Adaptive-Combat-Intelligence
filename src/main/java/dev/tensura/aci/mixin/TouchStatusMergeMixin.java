package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.TouchStatusLease;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=MobEffectInstance.class,remap=false)
abstract class TouchStatusMergeMixin {
    @WrapMethod(method="update")
    private boolean aci$retainNativeVisibility(MobEffectInstance incoming,Operation<Boolean> original){
        var current=(MobEffectInstance)(Object)this;
        var before=TouchStatusLease.beforeMerge(current,incoming);
        boolean changed=original.call(incoming);
        TouchStatusLease.afterMerge(current,incoming,before);
        return changed;
    }
}
