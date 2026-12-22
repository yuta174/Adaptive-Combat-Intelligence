package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeAuraVolleys;
import io.github.manasmods.manascore.skill.api.EntityEvents.ProjectileHitResult;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.*;
import java.util.List;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.Mixin;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(value=TensuraFlyingProjectile.class,remap=false)
abstract class ScopedExplosiveAuraFlightMixin {
    @Inject(method="tickHandler",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$liveAuraBurst(CallbackInfo cb){
        var p=(TensuraFlyingProjectile)(Object)this;if(!ScopedNativeAuraVolleys.flight(p)){p.discard();cb.cancel();}
    }
    @Inject(method="canHitEntity",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$originalOnly(Entity t,CallbackInfoReturnable<Boolean> ci){
        if(!ScopedNativeAuraVolleys.contact((TensuraFlyingProjectile)(Object)this,t))ci.setReturnValue(false);
    }
    @WrapOperation(method="tickHandler",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<Entity> aci$auraRoster(Level w,Entity p,AABB box,Predicate<? super Entity> pred,Operation<List<Entity>> stock){
        if(!ScopedNativeAuraVolleys.marked(p))return stock.call(w,p,box,pred);
        Predicate<Entity> only=e->ScopedNativeAuraVolleys.contact(p,e)&&pred.test(e);
        return stock.call(w,p,box,only);
    }
    @WrapMethod(method="onHitEntity")
    private void aci$nativeEntityContact(EntityHitResult hit,ProjectileHitResult result,Operation<Void> stock){
        var p=(TensuraFlyingProjectile)(Object)this;
        if(!ScopedNativeAuraVolleys.marked(p)||result!=ProjectileHitResult.PASS)
            ScopedNativeAuraVolleys.impact(p,hit.getEntity(),()->stock.call(hit,result));
    }
    @WrapOperation(method="applyHitEntity",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I"))
    private void aci$lateNativeIFrames(Entity target,int ticks,Operation<Void> stock){
        if(ScopedNativeAuraVolleys.impactWrite((TensuraFlyingProjectile)(Object)this,target))stock.call(target,ticks);
    }
    @WrapMethod(method="onHitBlock")
    private void aci$nativeVisualAndBlast(BlockHitResult hit,Operation<Void> stock){
        var p=(TensuraFlyingProjectile)(Object)this;
        ScopedNativeAuraVolleys.impact(p,null,()->stock.call(hit));
    }
    @WrapMethod(method="onExplosion")
    private void aci$noSynchronousForeignBlast(double x,double y,double z,Operation<Void> stock){
        if(ScopedNativeAuraVolleys.keepNativeBlast((TensuraFlyingProjectile)(Object)this,new Vec3(x,y,z)))stock.call(x,y,z);
    }
    @WrapOperation(method="onHitBlock",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/TensuraProjectile;onHitBlock(Lnet/minecraft/world/phys/BlockHitResult;)V"))
    private void aci$skipBlockAction(TensuraProjectile p,BlockHitResult hit,Operation<Void> stock){
        if(!ScopedNativeAuraVolleys.marked(p))stock.call(p,hit);
    }
    @WrapOperation(method="tickHandler",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/projectile/TensuraFlyingProjectile;checkInsideBlocks()V"))
    private void aci$skipVolumeAction(TensuraFlyingProjectile p,Operation<Void> stock){
        if(!ScopedNativeAuraVolleys.marked(p))stock.call(p);
    }
    @WrapOperation(method="tickHandler",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;gameEvent(Lnet/minecraft/core/Holder;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/gameevent/GameEvent$Context;)V"))
    private void aci$skipWorldCue(Level w,Holder<GameEvent> event,Vec3 p,GameEvent.Context context,Operation<Void> stock){
        if(!ScopedNativeAuraVolleys.marked((TensuraFlyingProjectile)(Object)this))stock.call(w,event,p,context);
    }
}
