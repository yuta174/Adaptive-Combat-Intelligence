package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.SpiritStagSolarBeam;
import io.github.manasmods.manascore.skill.api.EntityEvents;
import io.github.manasmods.tensura.entity.magic.beam.BeamProjectile;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=BeamProjectile.class,remap=false)
abstract class StagBeamEntityMixin {
    private static final String SPAWN="spawnLastingBeam(Lnet/minecraft/world/entity/EntityType;FFFIFFLnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;Lcom/mojang/datafixers/util/Pair;I)V";
    @WrapOperation(method=SPAWN,at=@At(value="INVOKE",ordinal=0,target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private static boolean aci$nativeDebit(LivingEntity a,double ap,double mp,Operation<Boolean> original){
        return !SpiritStagSolarBeam.beforeDebit(a,ap,mp)||dev.tensura.aci.ScopedCoreBeams.bodyDebit(a,ap,mp,()->original.call(a,ap,mp));
    }
    @WrapOperation(method=SPAWN,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$scopedBody(Level l,Entity body,Operation<Boolean> original){
        return SpiritStagSolarBeam.spawn(l,body,()->dev.tensura.aci.ScopedCoreBeams.body(l,body,()->original.call(l,body)));
    }
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$lease(CallbackInfo c){Entity e=(Entity)(Object)this;if(!SpiritStagSolarBeam.live(e)||!dev.tensura.aci.ScopedCoreBeams.valid(e)){e.discard();c.cancel();}}
    @Inject(method="handleBlockInteraction",at=@At("HEAD"),cancellable=true)
    private void aci$noTerrain(CallbackInfo c){if(SpiritStagSolarBeam.marked((Entity)(Object)this)||dev.tensura.aci.ScopedCoreBeams.marked((Entity)(Object)this))c.cancel();}
    @Inject(method="explosion",at=@At("HEAD"),cancellable=true)
    private void aci$noBlast(double x,double y,double z,CallbackInfo c){if(SpiritStagSolarBeam.marked((Entity)(Object)this)||dev.tensura.aci.ScopedCoreBeams.marked((Entity)(Object)this))c.cancel();}
    @WrapOperation(method="tickHandler",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/beam/BeamProjectile;canHitEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$oneTarget(BeamProjectile b,Entity t,Operation<Boolean> original){return SpiritStagSolarBeam.contact(b,t)&&dev.tensura.aci.ScopedCoreBeams.allow(b,t)&&original.call(b,t);}
    @WrapOperation(method="tickHandler",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/beam/BeamProjectile;hitEntity(Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/EntityEvents$ProjectileHitResult;)Z"))
    private boolean aci$oneHit(BeamProjectile b,Entity t,EntityEvents.ProjectileHitResult kind,Operation<Boolean> original){
        return SpiritStagSolarBeam.hit(b,t,()->dev.tensura.aci.ScopedCoreBeams.contact(b,t,()->original.call(b,t,kind)));
    }
}
