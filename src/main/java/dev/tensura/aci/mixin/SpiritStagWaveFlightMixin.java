package dev.tensura.aci.mixin;

import dev.tensura.aci.SpiritStagSolarWave;
import io.github.manasmods.manascore.skill.api.EntityEvents;
import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=TensuraFlyingProjectile.class,remap=false)
abstract class SpiritStagWaveFlightMixin {
    @Unique private Entity aci$wave(){return (Entity)(Object)this;}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$lease(CallbackInfo c){
        if(!SpiritStagSolarWave.flight(aci$wave())){aci$wave().discard();c.cancel();}
    }
    @Inject(method="canHitEntity",at=@At("HEAD"),cancellable=true)
    private void aci$lockedCollision(Entity target,CallbackInfoReturnable<Boolean> c){
        if(!SpiritStagSolarWave.contact(aci$wave(),target))c.setReturnValue(false);
    }
    @Inject(method="applyHitEntity",at=@At("HEAD"),cancellable=true)
    private void aci$lockedImpact(Entity target,EntityHitResult hit,EntityEvents.ProjectileHitResult kind,CallbackInfo c){
        if(!SpiritStagSolarWave.startImpact(aci$wave(),target)){aci$wave().discard();c.cancel();}
    }
    @Inject(method="onHitBlock",at=@At("HEAD"),cancellable=true)
    private void aci$noBlockInteraction(BlockHitResult hit,CallbackInfo c){
        if(SpiritStagSolarWave.marked(aci$wave())){aci$wave().discard();c.cancel();}
    }
}
