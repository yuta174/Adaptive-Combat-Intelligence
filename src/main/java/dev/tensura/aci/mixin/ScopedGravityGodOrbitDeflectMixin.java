package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedGravityGodOrbit;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.event.GodSlayerPassives",remap=false)
abstract class ScopedGravityGodOrbitDeflectMixin {
    @WrapOperation(method="onProjectileImpact",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;deflect(Lnet/minecraft/world/entity/LivingEntity;)Z"),require=1)
    private static boolean aci$originalSkeletonArrow(LivingEntity actor,Operation<Boolean> stock,ProjectileImpactEvent event){
        return ScopedGravityGodOrbit.deflect(actor,event,()->stock.call(actor));
    }
}
