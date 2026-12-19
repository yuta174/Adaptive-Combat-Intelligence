package dev.tensura.aci.mixin;
import dev.tensura.aci.ShizuArrowBarrier;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.manasmods.tensura.entity.magic.barrier.RangedBarrierEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
@Mixin(value=RangedBarrierEntity.class,remap=false)
abstract class ShizuBarrierEntityMixin {
    @WrapMethod(method="hurt")
    private boolean aci$exactNativeArrow(DamageSource damage,float power,Operation<Boolean> orig){
        return ShizuArrowBarrier.hurt((RangedBarrierEntity)(Object)this,damage,power,()->orig.call(damage,power));
    }
}
