package dev.tensura.aci.mixin;
import dev.tensura.aci.ProjectileSpells;
import dev.tensura.aci.HeatWavePress;
import dev.tensura.aci.RaphaelBodies;
import io.github.manasmods.manascore.skill.api.EntityEvents.ProjectileHitResult;
import net.minecraft.world.phys.EntityHitResult;
import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.phys.BlockHitResult;
@Mixin(targets="io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile",remap=false)
public abstract class FlyingProjectileMixin {
    @Inject(method="tickHandler",at=@At("HEAD"),cancellable=true)
    private void aci$validateCommonBlade(CallbackInfo ci) {
        Entity shot=(Entity)(Object)this;
        if (!ProjectileSpells.liveStockFlight(shot)||!HeatWavePress.mayRunFlight(shot)||!RaphaelBodies.flight(shot)||ProjectileSpells.isCommonBlade(shot)&&!ProjectileSpells.safeBladeTick(shot)) {
            shot.discard();
            ci.cancel();
        }
    }
    @Inject(method="onHitBlock",at=@At("HEAD"),cancellable=true)
    private void aci$discardCommonBlade(BlockHitResult hit,CallbackInfo ci) {
        Entity shot=(Entity)(Object)this;
        if (ProjectileSpells.isCommonBlade(shot)||HeatWavePress.marked(shot)||RaphaelBodies.marked(shot)) {
            shot.discard();
            ci.cancel();
        }
    }
    @WrapOperation(method="tickHandler",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/projectile/TensuraFlyingProjectile;checkInsideBlocks()V"))
    private void aci$noBlockContact(TensuraFlyingProjectile shot,Operation<Void> original) {
        if (!ProjectileSpells.isCommonBlade(shot)&&!HeatWavePress.marked(shot)&&!RaphaelBodies.marked(shot)) original.call(shot);
    }

    @Inject(method="onExplosion",at=@At("HEAD"),cancellable=true)
    private void aci$noBladeExplosion(double x,double y,double z,CallbackInfo ci) {
        if (ProjectileSpells.isCommonBlade((Entity)(Object)this)||HeatWavePress.marked((Entity)(Object)this)||RaphaelBodies.marked((Entity)(Object)this)) ci.cancel();
    }

    @WrapOperation(method="applyHitEntity",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/projectile/TensuraFlyingProjectile;getHitRadius()F"))
    private float aci$noExtraBladeRadius(TensuraFlyingProjectile shot,Operation<Float> original) {
        return ProjectileSpells.isCommonBlade(shot)||HeatWavePress.marked(shot)||RaphaelBodies.marked(shot) ? 0 : original.call(shot);
    }

    @WrapOperation(method="hitEntity",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/projectile/TensuraFlyingProjectile;getArmorHurt()I"))
    private int aci$noBladeArmorCallback(TensuraFlyingProjectile shot,Operation<Integer> original) {
        return ProjectileSpells.isCommonBlade(shot)||HeatWavePress.marked(shot)||RaphaelBodies.marked(shot) ? 0 : original.call(shot);
    }

    @WrapOperation(method="onHitEntity",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/projectile/TensuraFlyingProjectile;applyHitEntity(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/EntityHitResult;Lio/github/manasmods/manascore/skill/api/EntityEvents$ProjectileHitResult;)V"))
    private void aci$checkedHeatCollision(TensuraFlyingProjectile shot,Entity target,EntityHitResult hit,ProjectileHitResult result,Operation<Void> original){
        if(RaphaelBodies.scopedBarrier(shot,target)){shot.discard();return;}
        HeatWavePress.direct(shot,target,result,()->original.call(shot,target,hit,result));
    }

    @WrapOperation(method="applyBurn",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;setRemainingFireTicks(I)V"))
    private void aci$checkedHeatBurn(Entity target,int ticks,Operation<Void> original){
        if(HeatWavePress.burn((Entity)(Object)this,target))original.call(target,ticks);
    }

    @Inject(method="canHitEntity",at=@At("HEAD"),cancellable=true,remap=false)
    private void aci$guardCollision(Entity target,CallbackInfoReturnable<Boolean> cir){
        Entity shot=(Entity)(Object)this;
        if(RaphaelBodies.barrierIntercept(shot,target))return;
        if(!HeatWavePress.collision(shot,target)||!ProjectileSpells.allow(shot,target)
            ||!ProjectileSpells.physicalBladeContact(shot,target)||!RaphaelBodies.clearContact(shot,target))cir.setReturnValue(false);
    }
}
