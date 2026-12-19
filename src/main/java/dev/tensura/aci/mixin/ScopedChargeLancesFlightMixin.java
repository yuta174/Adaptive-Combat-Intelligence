package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedChargeLances;
import dev.tensura.aci.ScopedThunderOrb;
import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=TensuraFlyingProjectile.class,remap=false)
abstract class ScopedChargeLancesFlightMixin {
    @WrapOperation(method="updateDelayPosition",require=1,at=@At(value="FIELD",opcode=Opcodes.GETFIELD,
        target="Lio/github/manasmods/tensura/entity/projectile/TensuraFlyingProjectile;noPhysics:Z"))
    private boolean aci$exactLivingOwnerFallback(TensuraFlyingProjectile p,Operation<Boolean> stock){
        return ScopedThunderOrb.ownerFallback(p,ScopedChargeLances.ownedNewPosition(p,stock.call(p)));
    }
    @WrapOperation(method="tickHandler",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;gameEvent(Lnet/minecraft/core/Holder;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/gameevent/GameEvent$Context;)V"))
    private void aci$noUnrelatedBlockVibration(Level l,Holder<GameEvent> e,Vec3 point,GameEvent.Context source,Operation<Void> stock){
        if(!ScopedThunderOrb.marked((TensuraFlyingProjectile)(Object)this)&&!ScopedChargeLances.marked((TensuraFlyingProjectile)(Object)this))stock.call(l,e,point,source);
    }
}
