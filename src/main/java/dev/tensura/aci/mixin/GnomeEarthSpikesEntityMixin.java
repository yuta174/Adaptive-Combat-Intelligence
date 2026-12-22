package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GnomeEarthSpikes;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.spike.SpikeEntity;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=SpikeEntity.class,remap=false)
abstract class GnomeEarthSpikesEntityMixin extends TensuraProjectile {
    protected GnomeEarthSpikesEntityMixin(EntityType<? extends net.minecraft.world.entity.projectile.Projectile> type,Level level){super(type,level);}
    @Override public boolean shouldBeSaved(){return !GnomeEarthSpikes.marked(this)&&!dev.tensura.aci.ScopedFireWalls.marked(this)&&!dev.tensura.aci.ScopedCoreSpikes.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag tag){return !GnomeEarthSpikes.marked(this)&&!dev.tensura.aci.ScopedFireWalls.marked(this)&&!dev.tensura.aci.ScopedCoreSpikes.marked(this)&&super.saveAsPassenger(tag);}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$alive(CallbackInfo ci){if(!GnomeEarthSpikes.live((SpikeEntity)(Object)this)||!dev.tensura.aci.ScopedFireWalls.live(this)||!dev.tensura.aci.ScopedCoreSpikes.live(this)){discard();ci.cancel();}}
    @Inject(method={"canBeCollidedWith","isPickable"},at=@At("HEAD"),cancellable=true)
    private void aci$notAWorldBarrier(CallbackInfoReturnable<Boolean> ci){if(GnomeEarthSpikes.marked(this)||dev.tensura.aci.ScopedFireWalls.marked(this)||dev.tensura.aci.ScopedCoreSpikes.marked(this))ci.setReturnValue(false);}
    @Inject(method="canCollideWith",at=@At("HEAD"),cancellable=true)
    private void aci$noCollision(Entity e,CallbackInfoReturnable<Boolean> ci){if(GnomeEarthSpikes.marked(this)||dev.tensura.aci.ScopedFireWalls.marked(this)||dev.tensura.aci.ScopedCoreSpikes.marked(this))ci.setReturnValue(false);}
    @Inject(method={"canHitEntity","hitEntityOnContact"},at=@At("HEAD"),cancellable=true)
    private void aci$singleOpponent(Entity e,CallbackInfoReturnable<Boolean> ci){
        if(!GnomeEarthSpikes.allowed((SpikeEntity)(Object)this,e)||!dev.tensura.aci.ScopedFireWalls.allow(this,e)||!dev.tensura.aci.ScopedCoreSpikes.allow(this,e))ci.setReturnValue(false);
    }
    @Inject(method="applyEffect",at=@At("HEAD"),cancellable=true)
    private void aci$singleEffect(LivingEntity e,CallbackInfo ci){
        if(!GnomeEarthSpikes.allowed((SpikeEntity)(Object)this,e)||!dev.tensura.aci.ScopedFireWalls.allow(this,e)||!dev.tensura.aci.ScopedCoreSpikes.allow(this,e))ci.cancel();
    }
    @WrapOperation(method={"tick","doRangedDamage","doExtendingEffect"},at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<Entity> aci$singlePulse(Level l,Entity e,AABB a,Predicate<? super Entity> p,Operation<List<Entity>> op){
        return dev.tensura.aci.ScopedCoreSpikes.filter(this,dev.tensura.aci.ScopedFireWalls.filter(this,GnomeEarthSpikes.occupants((SpikeEntity)(Object)this,op.call(l,e,a,p))));
    }
}
