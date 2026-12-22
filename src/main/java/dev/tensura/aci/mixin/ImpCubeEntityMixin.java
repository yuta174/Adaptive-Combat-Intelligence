package dev.tensura.aci.mixin;
import dev.tensura.aci.ShadowImpCube;
import dev.tensura.aci.ScopedCoreCube;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.manasmods.tensura.entity.magic.barrier.DarkCubeEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=DarkCubeEntity.class,remap=false)
abstract class ImpCubeEntityMixin {
    @WrapMethod(method="applyEffect")
    private void aci$onlyOriginalFoe(LivingEntity e,Operation<Void> orig){
        var q=(DarkCubeEntity)(Object)this;
        ScopedCoreCube.impact(q,e,()->ShadowImpCube.apply(q,e,()->orig.call(e)));
    }
    @Inject(method="canHitEntity",at=@At("HEAD"),cancellable=true)
    private void aci$hasLease(Entity e,CallbackInfoReturnable<Boolean> res){
        var q=(DarkCubeEntity)(Object)this;
        if(!ShadowImpCube.target(q,e)||!ScopedCoreCube.target(q,e))res.setReturnValue(false);
    }
    @Inject(method="hurt",at=@At("HEAD"),cancellable=true)
    private void aci$notAnObstacle(DamageSource d,float value,CallbackInfoReturnable<Boolean> res){
        if(ShadowImpCube.marked((DarkCubeEntity)(Object)this)||ScopedCoreCube.marked((DarkCubeEntity)(Object)this))res.setReturnValue(false);
    }
}
