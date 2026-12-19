package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.FlameBreathChannel;
import io.github.manasmods.tensura.entity.magic.breath.BlackFlameBreathProjectile;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value=BlackFlameBreathProjectile.class,remap=false)
abstract class BlackFlameBreathBodyMixin {
    @Unique private BlackFlameBreathProjectile aci$blackFlame(){return (BlackFlameBreathProjectile)(Object)this;}
    @WrapMethod(method="applyMobEffects")
    private boolean aci$onlyOriginalBurn(LivingEntity target,Operation<Boolean> stock){
        return FlameBreathChannel.contact(aci$blackFlame(),target)&&stock.call(target);
    }
    @WrapMethod(method="handleBlockInteraction")
    private void aci$noPlayerTerrainTopology(Player player,Vec3 direction,Operation<Void> stock){
        if(!FlameBreathChannel.scoped(aci$blackFlame()))stock.call(player,direction);
    }
    @WrapMethod(method="applyBlockInteraction")
    private void aci$noTerrain(Vec3 hit,BlockPos pos,BlockState state,Operation<Void> stock){
        if(!FlameBreathChannel.scoped(aci$blackFlame()))stock.call(hit,pos,state);
    }
}
