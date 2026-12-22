package dev.tensura.aci.mixin;
import dev.tensura.aci.ProjectileSpells;
import dev.tensura.aci.ScopedPrismaticFracture;
import dev.tensura.aci.ScopedZombieBreath;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import dev.tensura.aci.ScopedNativeLightVolley;
import dev.tensura.aci.ScopedWindTornado;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import dev.tensura.aci.ScopedChargeLances;
import dev.tensura.aci.ScopedThunderOrb;
import dev.tensura.aci.GnomeStorm;
import dev.tensura.aci.BloodWispBlade;
import dev.tensura.aci.HeatWavePress;
import dev.tensura.aci.SpiritStagSolarWave;
import dev.tensura.aci.ScopedPrideCopy;
import dev.tensura.aci.SerpentWindBlade;
import io.github.manasmods.tensura.entity.projectile.magic.WindBladeProjectile;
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
        if (!dev.tensura.aci.ScopedCreationRocks.allow(shot,null)||!ScopedPrideCopy.flight(shot)||!ScopedZombieBreath.flight(shot)||!ScopedPrismaticFracture.allow(shot,null)||!ScopedNativeLightVolley.allow(shot,null)||!SerpentWindBlade.flight(shot)||!GnomeStorm.shotTick(shot)||!BloodWispBlade.flight(shot)||!dev.tensura.aci.WaterOrb.validFlight(shot)||!ProjectileSpells.liveStockFlight(shot)||!HeatWavePress.mayRunFlight(shot)||!RaphaelBodies.flight(shot)||!ProjectileSpells.expandedLanceFlight(shot)||ProjectileSpells.isCommonBlade(shot)&&!ProjectileSpells.safeBladeTick(shot)) {
            shot.discard();
            ci.cancel();
        }
    }
    @Inject(method="onHitBlock",at=@At("HEAD"),cancellable=true)
    private void aci$discardCommonBlade(BlockHitResult hit,CallbackInfo ci) {
        Entity shot=(Entity)(Object)this;
        if (dev.tensura.aci.ScopedCreationRocks.marked(shot)||ScopedPrideCopy.marked(shot)||ScopedZombieBreath.marked(shot)||ScopedPrismaticFracture.marked(shot)||ScopedWindTornado.marked(shot)||ScopedNativeLightVolley.marked(shot)||ProjectileSpells.cutShot(shot)||ProjectileSpells.scopedAuraBullet(shot)||SerpentWindBlade.marked(shot)||GnomeStorm.marked(shot)||ProjectileSpells.isCommonBlade(shot)||HeatWavePress.marked(shot)||RaphaelBodies.marked(shot)||BloodWispBlade.marked(shot)) {
            shot.discard();
            ci.cancel();
        }
    }
    @WrapOperation(method="tickHandler",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/projectile/TensuraFlyingProjectile;checkInsideBlocks()V"))
    private void aci$noBlockContact(TensuraFlyingProjectile shot,Operation<Void> original) {
        if (!dev.tensura.aci.ScopedCreationRocks.marked(shot)&&!ScopedPrismaticFracture.marked(shot)&&!ScopedWindTornado.marked(shot)&&!ScopedNativeLightVolley.marked(shot)&&!ScopedThunderOrb.marked(shot)&&!ScopedChargeLances.marked(shot)&&!ProjectileSpells.cutShot(shot)&&!ProjectileSpells.scopedAuraBullet(shot)&&!SerpentWindBlade.marked(shot)&&!GnomeStorm.marked(shot)&&!ProjectileSpells.isCommonBlade(shot)&&!HeatWavePress.marked(shot)&&!RaphaelBodies.marked(shot)&&!SpiritStagSolarWave.marked(shot)&&!BloodWispBlade.marked(shot)) original.call(shot);
    }

    @Inject(method="shakeScreenOnExplosion",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$noMatterCamera(CallbackInfo ci){
        if(dev.tensura.aci.ScopedCutShots.round((Entity)(Object)this))ci.cancel();
    }
    @Inject(method="onExplosion",at=@At("HEAD"),cancellable=true)
    private void aci$noBladeExplosion(double x,double y,double z,CallbackInfo ci) {
        if(dev.tensura.aci.ScopedCreationRocks.marked((Entity)(Object)this)){ci.cancel();return;}
        if(dev.tensura.aci.ScopedCutShots.round((Entity)(Object)this))return;
        if (ScopedPrismaticFracture.marked((Entity)(Object)this)||ScopedWindTornado.marked((Entity)(Object)this)||ScopedNativeLightVolley.marked((Entity)(Object)this)||ScopedThunderOrb.marked((Entity)(Object)this)||ScopedChargeLances.marked((Entity)(Object)this)||ProjectileSpells.cutShot((Entity)(Object)this)||ProjectileSpells.scopedAuraBullet((Entity)(Object)this)||SerpentWindBlade.marked((Entity)(Object)this)||GnomeStorm.marked((Entity)(Object)this)||ProjectileSpells.isCommonBlade((Entity)(Object)this)||HeatWavePress.marked((Entity)(Object)this)||RaphaelBodies.marked((Entity)(Object)this)||BloodWispBlade.marked((Entity)(Object)this)) ci.cancel();
    }

    @WrapOperation(method="applyHitEntity",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/projectile/TensuraFlyingProjectile;getHitRadius()F"))
    private float aci$noExtraBladeRadius(TensuraFlyingProjectile shot,Operation<Float> original) {
        return ScopedChargeLances.marked(shot)||ProjectileSpells.cutShot(shot)||ProjectileSpells.isCommonBlade(shot)||HeatWavePress.marked(shot)||RaphaelBodies.marked(shot) ? 0 : original.call(shot);
    }

    @WrapOperation(method="hitEntity",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/projectile/TensuraFlyingProjectile;getArmorHurt()I"))
    private int aci$noBladeArmorCallback(TensuraFlyingProjectile shot,Operation<Integer> original) {
        return ScopedChargeLances.marked(shot)||ProjectileSpells.cutShot(shot)||ProjectileSpells.isCommonBlade(shot)||HeatWavePress.marked(shot)||RaphaelBodies.marked(shot) ? 0 : original.call(shot);
    }

    @WrapOperation(method="hitEntity",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private void aci$prismaticNativeArmor(ItemStack stack,int amount,LivingEntity target,EquipmentSlot slot,Operation<Void> stock){
        if(ScopedPrismaticFracture.wear((Entity)(Object)this,target,stack,amount,slot))stock.call(stack,amount,target,slot);
    }

    @WrapOperation(method="onHitEntity",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/projectile/TensuraFlyingProjectile;applyHitEntity(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/EntityHitResult;Lio/github/manasmods/manascore/skill/api/EntityEvents$ProjectileHitResult;)V"))
    private void aci$checkedHeatCollision(TensuraFlyingProjectile shot,Entity target,EntityHitResult hit,ProjectileHitResult result,Operation<Void> original){
        if(dev.tensura.aci.ScopedCreationRocks.marked(shot)){
            if(result!=ProjectileHitResult.PASS)dev.tensura.aci.ScopedCreationRocks.contact(shot,target,()->original.call(shot,target,hit,result));
            return;
        }
        if(ScopedPrideCopy.marked(shot)){
            if(result!=ProjectileHitResult.PASS)ScopedPrideCopy.impact(shot,target,()->original.call(shot,target,hit,result));
            return;
        }
        if(ScopedZombieBreath.marked(shot)){
            if(result!=ProjectileHitResult.PASS)ScopedZombieBreath.contact(shot,target,()->original.call(shot,target,hit,result));
            return;
        }
        if(ScopedPrismaticFracture.marked(shot)){
            if(result!=ProjectileHitResult.PASS)ScopedPrismaticFracture.impact(shot,target,()->original.call(shot,target,hit,result));
            return;
        }
        if(ScopedWindTornado.marked(shot)){
            if(result!=ProjectileHitResult.PASS)ScopedWindTornado.contact(shot,target,()->original.call(shot,target,hit,result));
            return;
        }
        if(ScopedNativeLightVolley.marked(shot)){
            if(result!=ProjectileHitResult.PASS)ScopedNativeLightVolley.impact(shot,target,()->original.call(shot,target,hit,result));
            return;
        }
        if(ScopedChargeLances.marked(shot)){
            if(result!=ProjectileHitResult.PASS)ScopedChargeLances.impact(shot,target,()->original.call(shot,target,hit,result));
            return;
        }
        if(ProjectileSpells.cutShot(shot)){
            if(dev.tensura.aci.ScopedCutShots.round(shot)&&result==ProjectileHitResult.PASS)return;
            dev.tensura.aci.ScopedCutShots.impact(shot,target,()->original.call(shot,target,hit,result));
            return;
        }
        if(!GnomeStorm.shotContact(shot,target)||ProjectileSpells.scopedAuraBullet(shot)&&!ProjectileSpells.allow(shot,target))return;
        if(RaphaelBodies.scopedBarrier(shot,target)||ProjectileSpells.isExpandedLance(shot) && target instanceof io.github.manasmods.tensura.entity.magic.barrier.BarrierPart){shot.discard();return;}
        if(!ProjectileSpells.expandedLanceContact(shot,target))return;
        if(shot instanceof WindBladeProjectile w&&SerpentWindBlade.marked(w)){SerpentWindBlade.impact(w,target,()->original.call(shot,target,hit,result));return;}
        if(BloodWispBlade.marked(shot)){
            BloodWispBlade.impact(shot,target,()->original.call(shot,target,hit,result));
            return;
        }
        HeatWavePress.direct(shot,target,result,()->original.call(shot,target,hit,result));
    }

    @WrapOperation(method="applyHitEntity",require=1,at=@At(value="FIELD",opcode=org.objectweb.asm.Opcodes.PUTFIELD,
                target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I"))
    private void aci$zombieInitialIframe(Entity e,int n,Operation<Void> stock){
        if(ScopedZombieBreath.initialIframe((Entity)(Object)this,e,n))stock.call(e,n);
    }
    @WrapOperation(method="applyBurn",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;setRemainingFireTicks(I)V"))
    private void aci$checkedHeatBurn(Entity target,int ticks,Operation<Void> original){
        if(dev.tensura.aci.ScopedCutShots.castContact((Entity)(Object)this,target)&&HeatWavePress.burn((Entity)(Object)this,target))original.call(target,ticks);
    }

    @WrapOperation(method="tickHandler",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private List<Entity> aci$volleyContactRoster(Level w,Entity p,AABB b,Predicate<? super Entity> nativeFilter,Operation<List<Entity>> original){
        if(ScopedPrismaticFracture.marked(p)){
            Predicate<Entity> scoped=e->ScopedPrismaticFracture.allow(p,e)&&nativeFilter.test(e);
            return original.call(w,p,b,scoped);
        }
        if(ScopedWindTornado.marked(p)){
            Predicate<Entity> scoped=e->ScopedWindTornado.flightContact(p,e)&&nativeFilter.test(e);
            return original.call(w,p,b,scoped);
        }
        if(!ScopedNativeLightVolley.marked(p))return original.call(w,p,b,nativeFilter);
        Predicate<Entity> originalOnly=e->ScopedNativeLightVolley.allow(p,e)&&nativeFilter.test(e);
        return original.call(w,p,b,originalOnly);
    }

    @WrapOperation(method="tickHandler",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;gameEvent(Lnet/minecraft/core/Holder;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/gameevent/GameEvent$Context;)V"),require=1)
    private void aci$noScopedVolleyWorldCue(Level w,Holder<GameEvent> type,Vec3 point,GameEvent.Context context,Operation<Void> original){
        if(!ScopedPrismaticFracture.marked((Entity)(Object)this)&&!ScopedWindTornado.marked((Entity)(Object)this)&&!ScopedNativeLightVolley.marked((Entity)(Object)this))original.call(w,type,point,context);
    }

    @WrapOperation(method="tickHandler",at=@At(value="INVOKE",ordinal=1,
        target="Lio/github/manasmods/manascore/skill/api/EntityEvents$ProjectileHitEvent;hit(Lnet/minecraft/world/phys/HitResult;Lnet/minecraft/world/entity/projectile/Projectile;Lio/github/manasmods/manascore/network/api/util/Changeable;Lio/github/manasmods/manascore/network/api/util/Changeable;)V"),require=1)
    private void aci$noOwnedTornadoTerrainEvent(io.github.manasmods.manascore.skill.api.EntityEvents.ProjectileHitEvent event,
            net.minecraft.world.phys.HitResult hit,net.minecraft.world.entity.projectile.Projectile p,
            io.github.manasmods.manascore.network.api.util.Changeable<net.minecraft.world.entity.projectile.ProjectileDeflection> deflect,
            io.github.manasmods.manascore.network.api.util.Changeable<ProjectileHitResult> result,Operation<Void> stock){
        if(!ScopedPrismaticFracture.marked(p)&&!ScopedWindTornado.marked(p))stock.call(event,hit,p,deflect,result);
    }
    @Inject(method="canHitEntity",at=@At("HEAD"),cancellable=true,remap=false)
    private void aci$guardCollision(Entity target,CallbackInfoReturnable<Boolean> cir){
        Entity shot=(Entity)(Object)this;
        if(!dev.tensura.aci.ScopedCreationRocks.allow(shot,target)||!ScopedPrideCopy.allow(shot,target)||!ScopedZombieBreath.canHit(shot,target)||!ScopedPrismaticFracture.allow(shot,target)||!ScopedWindTornado.allow(shot,target)||!ScopedNativeLightVolley.allow(shot,target)||!ScopedThunderOrb.overlap(shot,target)||!ScopedChargeLances.allow(shot,target)){cir.setReturnValue(false);return;}
        if(RaphaelBodies.barrierIntercept(shot,target))return;
        if(!SerpentWindBlade.contact(shot,target)||!GnomeStorm.shotContact(shot,target)||!BloodWispBlade.contact(shot,target)||!HeatWavePress.collision(shot,target)||!ProjectileSpells.allow(shot,target)
            ||!ProjectileSpells.expandedLanceContact(shot,target)||!ProjectileSpells.physicalBladeContact(shot,target)||!RaphaelBodies.clearContact(shot,target))cir.setReturnValue(false);
    }
}
