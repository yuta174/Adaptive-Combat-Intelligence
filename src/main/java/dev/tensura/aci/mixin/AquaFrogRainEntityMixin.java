package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.AquaFrogRain;
import io.github.manasmods.tensura.entity.magic.barrier.AcidRainEntity;
import io.github.manasmods.tensura.entity.magic.barrier.BarrierEntity;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=AcidRainEntity.class,remap=false)
abstract class AquaFrogRainEntityMixin {
    @Inject(method="canHitEntity",at=@At("HEAD"),cancellable=true)
    private void aci$opponent(Entity e,CallbackInfoReturnable<Boolean> ci){
        if(!AquaFrogRain.hit((AcidRainEntity)(Object)this,e))ci.setReturnValue(false);
    }
    @WrapMethod(method="applyEffect")
    private void aci$impact(LivingEntity e,Operation<Void> old){
        AquaFrogRain.effect((AcidRainEntity)(Object)this,e,()->old.call(e));
    }
}
