package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedCommandment;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets=ScopedCommandment.PKG+"PurityDomain",remap=false)
abstract class ScopedCommandmentPurityMixin {
    @WrapMethod(method="absolutePurification")
    private static void aci$purity(LivingEntity a,Operation<Void> original){ScopedCommandment.effect(a,false,()->original.call(a));}
}