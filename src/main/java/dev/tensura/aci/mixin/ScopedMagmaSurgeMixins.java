package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMagmaSurge;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.EntityEvents.ProjectileHitEvent;
import io.github.manasmods.manascore.skill.api.EntityEvents.ProjectileHitResult;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;
import io.github.manasmods.tensura.entity.projectile.magic.MagmaShotProjectile;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public interface ScopedMagmaSurgeMixins {
    @Mixin(targets=ScopedMagmaSurge.TYPE,remap=false)
    abstract class Skill implements ScopedMagmaSurge.SkillHook {
        @WrapMethod(method="onRelease")
        private void aci$exactMagmaRelease(ManasSkillInstance i,LivingEntity a,int held,int key,int m,Operation<Void> stock){
            ScopedMagmaSurge.nativeRelease(i,a,held,key,m,()->stock.call(i,a,held,key,m));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$singleNativeDebit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedMagmaSurge.debit(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="shootMagmaBall",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$admitOriginalMagmaBody(Level w,Entity p,Operation<Boolean> stock){
            return ScopedMagmaSurge.spawn(w,p,()->stock.call(w,p));
        }
    }
    @Mixin(value=MagmaShotProjectile.class,remap=false)
    abstract class LegacyCallbacks implements ScopedMagmaSurge.BodyHook {
        @Inject(method={"onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;)V","onHitBlock(Lnet/minecraft/world/phys/BlockHitResult;)V"},
                at=@At("HEAD"),cancellable=true,require=2)
        private void aci$denyOutOfBandImpact(CallbackInfo ci){
            var p=(MagmaShotProjectile)(Object)this;
            if(ScopedMagmaSurge.marked(p)){p.discard();ci.cancel();}
        }
    }
    @Mixin(value=TensuraFlyingProjectile.class,remap=false)
    abstract class Flight {
        @Inject(method="tickHandler",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$safeMagmaFlight(CallbackInfo ci){
            var p=(TensuraFlyingProjectile)(Object)this;
            if(!ScopedMagmaSurge.flight(p)){p.discard();ci.cancel();}
        }
        @WrapOperation(method="tickHandler",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private List<Entity> aci$originalMagmaRoster(Level w,Entity p,AABB scan,Predicate<? super Entity> pred,Operation<List<Entity>> stock){
            if(!ScopedMagmaSurge.marked(p))return stock.call(w,p,scan,pred);
            Predicate<Entity> permitted=t->ScopedMagmaSurge.contact(p,t)&&pred.test(t);
            return stock.call(w,p,scan,permitted);
        }
        @WrapOperation(method="tickHandler",require=2,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/EntityEvents$ProjectileHitEvent;hit(Lnet/minecraft/world/phys/HitResult;Lnet/minecraft/world/entity/projectile/Projectile;Lio/github/manasmods/manascore/network/api/util/Changeable;Lio/github/manasmods/manascore/network/api/util/Changeable;)V"))
        private void aci$nativeMagmaOriginalCallbacks(ProjectileHitEvent event,HitResult hit,Projectile p,Changeable<ProjectileDeflection> deflection,Changeable<ProjectileHitResult> result,Operation<Void> stock){
            if(!ScopedMagmaSurge.marked(p)){stock.call(event,hit,p,deflection,result);return;}
            if(hit instanceof EntityHitResult h&&ScopedMagmaSurge.flight(p)&&ScopedMagmaSurge.contact(p,h.getEntity())){
                stock.call(event,hit,p,deflection,result);
                if(deflection.get()==ProjectileDeflection.NONE&&ScopedMagmaSurge.flight(p)&&ScopedMagmaSurge.contact(p,h.getEntity()))return;
            }
            p.discard();result.set(ProjectileHitResult.PASS);
        }
        @WrapMethod(method="onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;Lio/github/manasmods/manascore/skill/api/EntityEvents$ProjectileHitResult;)V")
        private void aci$nativeMagmaDirect(EntityHitResult hit,ProjectileHitResult r,Operation<Void> stock){
            var p=(TensuraFlyingProjectile)(Object)this;
            if(!ScopedMagmaSurge.marked(p)||r!=ProjectileHitResult.PASS)ScopedMagmaSurge.impact(p,hit.getEntity(),()->stock.call(hit,r));
        }
        @WrapOperation(method="tickHandler",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/projectile/TensuraFlyingProjectile;checkInsideBlocks()V"))
        private void aci$noUnexpectedMagmaBlockCallback(TensuraFlyingProjectile p,Operation<Void> stock){
            if(!ScopedMagmaSurge.marked(p))stock.call(p);
        }
        @WrapOperation(method="tickHandler",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;gameEvent(Lnet/minecraft/core/Holder;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/gameevent/GameEvent$Context;)V"))
        private void aci$noScopedMagmaWorldCue(Level w,Holder<GameEvent> event,Vec3 p,GameEvent.Context context,Operation<Void> stock){
            if(!ScopedMagmaSurge.marked((TensuraFlyingProjectile)(Object)this))stock.call(w,event,p,context);
        }
    }
    @Mixin(value=TensuraProjectile.class,remap=false)
    abstract class Late {
        @WrapOperation(method="hitEntity",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/TensuraProjectile;applyBurn(Lnet/minecraft/world/entity/Entity;)V"))
        private void aci$originalMagmaBurn(TensuraProjectile p,Entity t,Operation<Void> stock){
            if(ScopedMagmaSurge.write(p,t))stock.call(p,t);
        }
        @WrapOperation(method="dealDamage(Lnet/minecraft/world/entity/Entity;FF)Z",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$originalMagmaDamage(Entity t,DamageSource d,float n,Operation<Boolean> stock){
            return ScopedMagmaSurge.damage((TensuraProjectile)(Object)this,t,d,n)&&stock.call(t,d,n);
        }
    }
}
