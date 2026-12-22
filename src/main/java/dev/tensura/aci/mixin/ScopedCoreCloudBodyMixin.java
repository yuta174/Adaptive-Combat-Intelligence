package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedCoreClouds;
import io.github.manasmods.tensura.entity.magic.barrier.HealingRainEntity;
import io.github.manasmods.tensura.entity.magic.field.cloud.MiasmicMistCloud;
import io.github.manasmods.tensura.entity.magic.field.cloud.SleepMistCloud;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
@Mixin(value={HealingRainEntity.class,MiasmicMistCloud.class,SleepMistCloud.class},remap=false)
abstract class ScopedCoreCloudBodyMixin {
    @WrapMethod(method="canHitEntity")
    private boolean aci$originalOnly(Entity target,Operation<Boolean> original){
        return ScopedCoreClouds.allow((Entity)(Object)this,target)&&original.call(target);
    }
}
