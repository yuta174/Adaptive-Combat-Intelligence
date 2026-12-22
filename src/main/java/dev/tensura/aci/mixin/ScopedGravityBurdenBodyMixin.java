package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ProjectileSpells;
import dev.tensura.aci.ScopedCutShots;
import io.github.manasmods.tensura.entity.projectile.magic.GravitySphereProjectile;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=GravitySphereProjectile.class,remap=false)
abstract class ScopedGravityBurdenBodyMixin {
    @Inject(method="applyEffectAround",at=@At("HEAD"),cancellable=true)
    private void aci$noCollateral(double radius,CallbackInfo ci){if(ProjectileSpells.cutShot((Entity)(Object)this))ci.cancel();}
    @WrapOperation(method="applyMobEffects",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$nativeBurden(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill i,int mode,Operation<Boolean> stock){
        return ScopedCutShots.castContact((Entity)(Object)this,t)&&stock.call(t,e,a,i,mode);
    }
    @WrapOperation(method="applyMobEffects",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;markHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;)V"))
    private void aci$hurtMemory(LivingEntity t,Entity a,Operation<Void> stock){
        if(ScopedCutShots.castContact((Entity)(Object)this,t))stock.call(t,a);
    }
}
