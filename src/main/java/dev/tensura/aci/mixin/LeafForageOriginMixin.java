package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.SlimeForage;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
/** Mark genuine vanilla decay while preserving the original drop method and NeoForge events. */
@Mixin(value=LeavesBlock.class,remap=false) abstract class LeafForageOriginMixin{
 @WrapOperation(method="randomTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/LeavesBlock;dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"),require=1)
 private void aci$fromDecay(BlockState state,Level world,BlockPos p,Operation<Void> original){SlimeForage.decay(state,world,p,()->original.call(state,world,p));}
}
