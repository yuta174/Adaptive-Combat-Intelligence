package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeAuraVolleys;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(value=Explosion.class,remap=false)
abstract class ScopedExplosiveAuraRecipientsMixin implements ScopedNativeAuraVolleys.ExplosionView {
    @Accessor("damageSource") public abstract DamageSource aci$auraDamageSource();
    @WrapOperation(method="explode",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<Entity> aci$originalRecipient(Level w,Entity source,AABB b,Operation<List<Entity>> stock){
        return ScopedNativeAuraVolleys.roster((Explosion)(Object)this,stock.call(w,source,b));
    }
    @WrapOperation(method="explode",require=1,at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/event/EventHooks;onExplosionDetonate(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/Explosion;Ljava/util/List;D)V"))
    private void aci$postListenerFence(Level w,Explosion e,List<Entity> entities,double r,Operation<Void> stock){
        ScopedNativeAuraVolleys.isolateEvent(e,entities);
        if(ScopedNativeAuraVolleys.eventSafe(e))stock.call(w,e,entities,r);
        else{entities.clear();e.clearToBlow();}
        ScopedNativeAuraVolleys.isolateEvent(e,entities);
    }
    @WrapOperation(method="explode",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$lateOriginalDamage(Entity target,DamageSource source,float damage,Operation<Boolean> stock){
        return ScopedNativeAuraVolleys.blastWrite((Explosion)(Object)this,target,source)&&stock.call(target,source,damage);
    }
    @WrapOperation(method="explode",require=1,at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/event/EventHooks;getExplosionKnockback(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/Explosion;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 aci$nativeZeroKnockback(Level w,Explosion e,Entity target,Vec3 impulse,Operation<Vec3> stock){
        // These native AuraBullet bodies have knockForce=0 and the native calculator receives zero.
        return !ScopedNativeAuraVolleys.nativeImpulse(e,target)?Vec3.ZERO:stock.call(w,e,target,impulse);
    }
    @WrapOperation(method="explode",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void aci$skipZeroWrite(Entity target,Vec3 velocity,Operation<Void> stock){
        if(ScopedNativeAuraVolleys.nativeImpulse((Explosion)(Object)this,target))stock.call(target,velocity);
    }
    @WrapOperation(method="explode",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;onExplosionHit(Lnet/minecraft/world/entity/Entity;)V"))
    private void aci$lateOriginalContact(Entity target,Entity source,Operation<Void> stock){
        if(ScopedNativeAuraVolleys.blastCallback((Explosion)(Object)this,target,source))stock.call(target,source);
    }
    @WrapOperation(method="explode",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;gameEvent(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/world/phys/Vec3;)V"))
    private void aci$privateWorldCue(Level w,Entity source,Holder<GameEvent> cue,Vec3 point,Operation<Void> stock){
        if(!ScopedNativeAuraVolleys.scoped((Explosion)(Object)this))stock.call(w,source,cue,point);
    }
}
