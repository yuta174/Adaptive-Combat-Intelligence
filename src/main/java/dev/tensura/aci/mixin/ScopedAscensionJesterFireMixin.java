package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.FlameBreathChannel;
import io.github.manasmods.tensura.entity.magic.breath.BreathEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.simplygray.tensuraaddon.entity.ChaosSpadesProjectile",remap=false)
abstract class ScopedAscensionJesterFireMixin {
    @WrapOperation(method="hitEntity",at=@At(value="INVOKE",target="Lcom/simplygray/tensuraaddon/block/ChaosFireBlock;tryPlace(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean aci$noTerrain(Level w,BlockPos p,BlockState fire,Operation<Boolean> stock){
        return !FlameBreathChannel.scoped((BreathEntity)(Object)this)&&stock.call(w,p,fire);
    }
}
