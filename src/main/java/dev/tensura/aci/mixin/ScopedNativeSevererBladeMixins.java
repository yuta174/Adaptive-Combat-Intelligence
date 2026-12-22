package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeSevererBlade;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.EntityEvents;
import io.github.manasmods.tensura.entity.projectile.SevererBladeProjectile;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public interface ScopedNativeSevererBladeMixins {
    @Pseudo @Mixin(targets=ScopedNativeSevererBlade.SEVERER,remap=false)
    abstract class Storm implements ScopedNativeSevererBlade.StormSkillHook {
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$stormCost(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedNativeSevererBlade.debit(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="spawnSeveranceBlade",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$stormBlade(Level w,Entity e,Operation<Boolean> stock,LivingEntity a,ItemStack h,ManasSkillInstance i,int mode,int count){
            return ScopedNativeSevererBlade.spawn(w,e,a,i,()->stock.call(w,e));
        }
    }
    @Pseudo @Mixin(targets=ScopedNativeSevererBlade.CAMAEL,remap=false)
    abstract class WarpOwner implements ScopedNativeSevererBlade.WarpSkillHook {}
    @Pseudo @Mixin(targets=ScopedNativeSevererBlade.CAMAEL_COMBAT,remap=false)
    abstract class WarpCombat {
        @WrapOperation(method="bladeWarp",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private static boolean aci$warpCost(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedNativeSevererBlade.debit(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="bladeWarp",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$warpBlade(Level w,Entity body,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
            return ScopedNativeSevererBlade.spawn(w,body,a,i,()->stock.call(w,body));
        }
        @WrapOperation(method="onIncoming",require=1,at=@At(value="INVOKE",target=
            "Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/CamaelCombat;warpBehind(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V"))
        private static void aci$originalWarp(LivingEntity a,LivingEntity t,Operation<Void> nativeMove,LivingIncomingDamageEvent e){
            ScopedNativeSevererBlade.warp(e.getSource(),a,t,()->nativeMove.call(a,t));
        }
        @WrapOperation(method="warpBehind",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
        private static void aci$verifiedLanding(LivingEntity a,double x,double y,double z,Operation<Void> stock){
            ScopedNativeSevererBlade.teleport(a,x,y,z,()->stock.call(a,x,y,z));
        }
    }
    @Mixin(value=SevererBladeProjectile.class,remap=false)
    abstract class Flight implements ScopedNativeSevererBlade.ShapeHook {
        @Override @Accessor("sourceItem") public abstract ItemStack aci$sourceItem();
        @Override @Accessor("baseDamage") public abstract float aci$baseDamage();
        @Override @Accessor("ownerOffset") public abstract Vec3 aci$ownerOffset();
        @WrapMethod(method="tick")
        private void aci$tick(Operation<Void> stock){ScopedNativeSevererBlade.tick((SevererBladeProjectile)(Object)this,()->stock.call());}
        @WrapOperation(method="updateShootVector",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
        private LivingEntity aci$continueNativeRay(LivingEntity a,double range,boolean first,boolean second,Operation<LivingEntity> stock){
            return ScopedNativeSevererBlade.homing((SevererBladeProjectile)(Object)this,a,range,first,second,()->stock.call(a,range,first,second));
        }
        @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/api/EntityEvents$ProjectileHitEvent;hit(Lnet/minecraft/world/phys/HitResult;Lnet/minecraft/world/entity/projectile/Projectile;Lio/github/manasmods/manascore/network/api/util/Changeable;Lio/github/manasmods/manascore/network/api/util/Changeable;)V"))
        private void aci$beforeContactEvent(EntityEvents.ProjectileHitEvent call,HitResult h,Projectile b,
                Changeable<?> result,Changeable<?> deflect,Operation<Void> stock){
            if(ScopedNativeSevererBlade.impact((SevererBladeProjectile)(Object)this,h))stock.call(call,h,b,result,deflect);
        }
        @Inject(method="onHitEntity",require=1,at=@At("HEAD"),cancellable=true)
        private void aci$originalContact(EntityHitResult h,CallbackInfo ci){
            if(!ScopedNativeSevererBlade.permittedHit((SevererBladeProjectile)(Object)this,h))ci.cancel();
        }
        @WrapOperation(method="onHitEntity",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$actualHurt(Entity target,DamageSource src,float amount,Operation<Boolean> stock){
            return ScopedNativeSevererBlade.hurt((SevererBladeProjectile)(Object)this,target,src,amount,()->stock.call(target,src,amount));
        }
    }
}
