package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedFoxHellSniper;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

final class ScopedFoxHellSniperMixins {
    private static final String INSERT="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z";
    private static final String FIRE="Lcom/foxablazeultimate/ability/skill/hellsniper/HellSniperSkill;releaseProjectile(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;)Z";

    @Pseudo @Mixin(targets=ScopedFoxHellSniper.SKILL,remap=false)
    abstract static class Skill implements ScopedFoxHellSniper.Woven {
        @WrapMethod(method="onPressed")
        private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedFoxHellSniper.nativePress(a,i,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapMethod(method="onHeld")
        private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
            return ScopedFoxHellSniper.nativeHold(a,i,tick,mode,()->stock.call(i,a,tick,mode));
        }
        @WrapMethod(method="onRelease")
        private void aci$release(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> stock){
            ScopedFoxHellSniper.nativeRelease(a,i,ticks,key,mode,()->stock.call(i,a,ticks,key,mode));
        }
        @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lcom/foxablazeultimate/ability/skill/hellsniper/HellSniperSkill;acquireTarget(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/entity/LivingEntity;"))
        private LivingEntity aci$originalOnly(LivingEntity a,Operation<LivingEntity> stock){
            return ScopedFoxHellSniper.picked(a,()->stock.call(a));
        }
        @WrapOperation(method="onRelease",require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$once(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedFoxHellSniper.pay(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="beginCast",require=1,at=@At(value="INVOKE",target=INSERT))
        private static boolean aci$circle(ServerLevel world,Entity body,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,LivingEntity t,int mode){
            return ScopedFoxHellSniper.insertCircle(world,body,i,a,t,mode,()->stock.call(world,body));
        }
        @WrapOperation(method="releaseProjectile(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;IZ)Z",require=1,
            at=@At(value="INVOKE",target=INSERT))
        private static boolean aci$beam(ServerLevel world,Entity body,Operation<Boolean> stock,LivingEntity a,LivingEntity t,Vec3 point,int mode,boolean mastery){
            return ScopedFoxHellSniper.insertBeam(world,body,a,t,point,mode,mastery,()->stock.call(world,body));
        }
    }

    @Pseudo @Mixin(targets=ScopedFoxHellSniper.CIRCLE,remap=false)
    abstract static class Circle implements ScopedFoxHellSniper.Circle {
        @Unique private ScopedFoxHellSniper.Lease aci$lease;
        @Override public ScopedFoxHellSniper.Lease aci$sniper(){return aci$lease;}
        @Override public void aci$sniper(ScopedFoxHellSniper.Lease f){aci$lease=f;}
        @WrapMethod(method="tick")
        private void aci$ownedTick(Operation<Void> stock){
            ScopedFoxHellSniper.tick((Entity)(Object)this,true,()->stock.call());
        }
        @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target=FIRE))
        private boolean aci$onlyCommittedFire(LivingEntity a,LivingEntity t,Vec3 point,Operation<Boolean> stock){
            return ScopedFoxHellSniper.fire((Entity)(Object)this,a,t,point,()->stock.call(a,t,point));
        }
    }

    @Pseudo @Mixin(targets=ScopedFoxHellSniper.BEAM,remap=false)
    abstract static class Beam implements ScopedFoxHellSniper.Body {
        @Unique private ScopedFoxHellSniper.Lease aci$lease;
        @Override public ScopedFoxHellSniper.Lease aci$sniper(){return aci$lease;}
        @Override public void aci$sniper(ScopedFoxHellSniper.Lease f){aci$lease=f;}
        @WrapMethod(method="tick")
        private void aci$ownedTick(Operation<Void> stock){
            ScopedFoxHellSniper.tick((Entity)(Object)this,false,()->stock.call());
        }
        @WrapOperation(method="impactTarget",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$ownContact(LivingEntity victim,DamageSource source,float amount,Operation<Boolean> stock){
            return ScopedFoxHellSniper.hurt((Entity)(Object)this,victim,source,amount,()->stock.call(victim,source,amount));
        }
        @WrapMethod(method="explodeTerrain")
        private void aci$noOwnedTerrain(LivingEntity actor,Vec3 point,Operation<Void> stock){
            if(!ScopedFoxHellSniper.saving((Entity)(Object)this))stock.call(actor,point);
        }
    }

    @Mixin(Entity.class)
    abstract static class Save {
        @Inject(method="shouldBeSaved",at=@At("HEAD"),cancellable=true)
        private void aci$neverPersistPaidBeam(CallbackInfoReturnable<Boolean> cir){
            if(ScopedFoxHellSniper.saving((Entity)(Object)this))cir.setReturnValue(false);
        }
    }
}
