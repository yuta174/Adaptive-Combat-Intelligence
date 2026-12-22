package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedVoidRoutes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets=ScopedVoidRoutes.PREFIX+"VoidRiftMagic",remap=false)
abstract class ScopedNightmareVoidRiftAimMixin implements ScopedVoidRoutes.SkillHook {
    @WrapOperation(method="cast",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/voidmagic/VoidRiftMagic;aimPoint(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 aci$originalAim(LivingEntity a,double n,Operation<Vec3> stock){
        return ScopedVoidRoutes.riftAim(a,n,()->stock.call(a,n));
    }
}
