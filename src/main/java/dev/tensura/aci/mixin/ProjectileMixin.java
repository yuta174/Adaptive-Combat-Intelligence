package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ProjectileSpells;
import dev.tensura.aci.HeatWavePress;
import dev.tensura.aci.RaphaelBodies;
import net.minecraft.world.damagesource.DamageSource;
import dev.tensura.aci.ScopedFields;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.EntityEvents.ProjectileHitResult;
import io.github.manasmods.tensura.ability.TensuraSkill;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(targets="io.github.manasmods.tensura.entity.TensuraProjectile",remap=false)
public abstract class ProjectileMixin {
    @Inject(method="setSkill(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lio/github/manasmods/tensura/ability/TensuraSkill;I)V",at=@At("RETURN"),remap=false)
    private void aci$mark(LivingEntity caster,ManasSkillInstance instance,TensuraSkill skill,int mode,CallbackInfo ci){ProjectileSpells.mark((Entity)(Object)this,caster,instance,mode);}
    @Inject(method="shouldGrief",at=@At("HEAD"),cancellable=true,remap=false)
    private void aci$noGrief(CallbackInfoReturnable<Boolean> cir){if(ProjectileSpells.marked((Entity)(Object)this)||HeatWavePress.marked((Entity)(Object)this)||RaphaelBodies.marked((Entity)(Object)this))cir.setReturnValue(false);}
    @Inject(method="hitEntity",at=@At("HEAD"),cancellable=true,remap=false)
    private void aci$guardHit(Entity target, ProjectileHitResult result, CallbackInfoReturnable<Boolean> cir,
                              @Share("aciImpact") LocalRef<ProjectileSpells.Impact> impact) {
        Entity projectile = (Entity)(Object)this;
        if (!ScopedFields.allow(projectile, target) || !ProjectileSpells.allow(projectile, target) || !ProjectileSpells.physicalBladeContact(projectile,target)||!RaphaelBodies.clearContact(projectile,target)) {
            cir.setReturnValue(false);
        } else if (result != ProjectileHitResult.PASS) {
            impact.set(ProjectileSpells.beforeHit(projectile, target));
        }
    }
    @Inject(method="hitEntity",at=@At("RETURN"),remap=false)
    private void aci$observe(Entity target, ProjectileHitResult result, CallbackInfoReturnable<Boolean> cir,
                             @Share("aciImpact") LocalRef<ProjectileSpells.Impact> impact) {
        ProjectileSpells.hit((Entity)(Object)this, target, impact.get());
    }
    @WrapOperation(method="hitEntity",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/TensuraProjectile;dealDamage(Lnet/minecraft/world/entity/Entity;)Z"),remap=false)
    private boolean aci$fieldDamage(TensuraProjectile projectile,Entity target,Operation<Boolean> original){
        if(!ScopedFields.allow(projectile,target)||!RaphaelBodies.clearContact(projectile,target))return false;
        var before=ScopedFields.before(projectile,target,null);
        boolean result=original.call(projectile,target);
        ScopedFields.after(projectile,target,null,before);
        return result;
    }
    @WrapOperation(method="dealDamage(Lnet/minecraft/world/entity/Entity;FF)Z",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$nativeHeatHurt(Entity target,DamageSource source,float amount,Operation<Boolean> original){
        return RaphaelBodies.clearContact((Entity)(Object)this,target)
            &&HeatWavePress.hurt((Entity)(Object)this,target,source,amount,()->original.call(target,source,amount));
    }

    @WrapOperation(method="dealDamage(Lnet/minecraft/world/entity/Entity;FF)Z",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$noAddedHeatComponent(Entity target,DamageSource first,float amount,DamageSource second,float extra,Operation<Boolean> original){
        return !HeatWavePress.marked((Entity)(Object)this)&&!RaphaelBodies.marked((Entity)(Object)this)&&original.call(target,first,amount,second,extra);
    }

    @Inject(method="applyEffectAround",at=@At("HEAD"),cancellable=true)
    private void aci$noBladeAura(double radius,CallbackInfo ci) {
        if (ProjectileSpells.isCommonBlade((Entity)(Object)this)||RaphaelBodies.marked((Entity)(Object)this)) ci.cancel();
    }

    @WrapOperation(method="hitEntity",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/TensuraProjectile;knockBack(Lnet/minecraft/world/entity/Entity;)V"))
    private void aci$noBladeExtraKnockback(TensuraProjectile projectile,Entity target,Operation<Void> original) {
        if (!ProjectileSpells.isCommonBlade(projectile)&&!HeatWavePress.marked(projectile)&&!RaphaelBodies.marked(projectile)) original.call(projectile,target);
    }

    @Inject(method="applyMobEffects",at=@At("HEAD"),cancellable=true,remap=false)
    private void aci$fieldEffect(LivingEntity target,CallbackInfoReturnable<Boolean> result){
        if(ProjectileSpells.isCommonBlade((Entity)(Object)this) || HeatWavePress.marked((Entity)(Object)this) ||RaphaelBodies.marked((Entity)(Object)this)|| !ScopedFields.allow((Entity)(Object)this,target))result.setReturnValue(false);
    }
}
