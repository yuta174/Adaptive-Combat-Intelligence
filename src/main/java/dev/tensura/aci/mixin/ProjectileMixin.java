package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ProjectileSpells;
import dev.tensura.aci.ScopedPrismaticFracture;
import dev.tensura.aci.ScopedChargeLances;
import dev.tensura.aci.ScopedNativeLightVolley;
import dev.tensura.aci.ScopedWindTornado;
import dev.tensura.aci.ScopedPrideCopy;
import dev.tensura.aci.SerpentWindBlade;
import dev.tensura.aci.GnomeStorm;
import dev.tensura.aci.BloodWispBlade;
import dev.tensura.aci.HeatWavePress;
import dev.tensura.aci.RaphaelBodies;
import net.minecraft.world.damagesource.DamageSource;
import dev.tensura.aci.ScopedFields;
import dev.tensura.aci.ScopedAspectualJails;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import net.minecraft.world.effect.MobEffectInstance;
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
    @Inject(method="setSkill(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lio/github/manasmods/tensura/ability/TensuraSkill;IF)V",at=@At("RETURN"),remap=false,require=0)
    private void aci$markNativeScaledCut(LivingEntity caster,ManasSkillInstance instance,TensuraSkill skill,int mode,float factor,CallbackInfo ci){
        if(factor==1F&&dev.tensura.aci.ScopedCutShots.cannon(instance))ProjectileSpells.mark((Entity)(Object)this,caster,instance,mode);
    }
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,remap=false)
    private void aci$terminateCoreCloud(CallbackInfo ci){
        Entity e=(Entity)(Object)this;
        if(!dev.tensura.aci.ScopedCreationRocks.allow(e,null)||!ScopedPrismaticFracture.allow(e,null)||!dev.tensura.aci.ScopedCoreClouds.behavior(e)){e.discard();ci.cancel();}
    }
    @Inject(method="shouldGrief",at=@At("HEAD"),cancellable=true,remap=false)
    private void aci$noGrief(CallbackInfoReturnable<Boolean> cir){if(dev.tensura.aci.ScopedCreationRocks.marked((Entity)(Object)this)){cir.setReturnValue(false);return;}if(ScopedPrismaticFracture.marked((Entity)(Object)this)||dev.tensura.aci.ScopedNativeAuraVolleys.marked((Entity)(Object)this)||ScopedWindTornado.marked((Entity)(Object)this)||ScopedNativeLightVolley.marked((Entity)(Object)this)||ScopedChargeLances.marked((Entity)(Object)this)||dev.tensura.aci.ScopedCoreSpikes.marked((Entity)(Object)this)||dev.tensura.aci.ShizuHeatStorm.marked((Entity)(Object)this)||dev.tensura.aci.ScopedCoreBeams.marked((Entity)(Object)this)||dev.tensura.aci.ScopedCoreClouds.marked((Entity)(Object)this)||GnomeStorm.marked((Entity)(Object)this)||ProjectileSpells.marked((Entity)(Object)this)||HeatWavePress.marked((Entity)(Object)this)||RaphaelBodies.marked((Entity)(Object)this)||BloodWispBlade.marked((Entity)(Object)this)||ScopedAspectualJails.marked((Entity)(Object)this)||dev.tensura.aci.ScopedFlameJails.marked((Entity)(Object)this)||dev.tensura.aci.ScopedBlizzardFields.marked((Entity)(Object)this))cir.setReturnValue(false);}
    @Inject(method="hitEntity",at=@At("HEAD"),cancellable=true,remap=false)
    private void aci$guardHit(Entity target, ProjectileHitResult result, CallbackInfoReturnable<Boolean> cir,
                              @Share("aciImpact") LocalRef<ProjectileSpells.Impact> impact) {
        Entity projectile = (Entity)(Object)this;
        if (!dev.tensura.aci.ScopedCreationRocks.allow(projectile,target)||!ScopedPrismaticFracture.allow(projectile,target)||!ScopedWindTornado.ordinaryHit(projectile,target)||!ScopedNativeLightVolley.allow(projectile,target)||!ScopedChargeLances.allow(projectile,target)||!ScopedAspectualJails.allow(projectile,target)||!dev.tensura.aci.ScopedFlameJails.allow(projectile,target)||!dev.tensura.aci.ScopedBlizzardFields.allow(projectile,target)||!dev.tensura.aci.ScopedCoreSpikes.allow(projectile,target)||projectile instanceof io.github.manasmods.tensura.entity.magic.barrier.HeatStormEntity hs&&dev.tensura.aci.ShizuHeatStorm.marked(hs)&&!(target instanceof LivingEntity lt&&dev.tensura.aci.ShizuHeatStorm.mayContact(hs,lt))||!dev.tensura.aci.ScopedCoreBeams.allow(projectile,target)||!dev.tensura.aci.ScopedCoreClouds.allow(projectile,target)||!SerpentWindBlade.contact(projectile,target)||!GnomeStorm.shotContact(projectile,target)||!BloodWispBlade.contact(projectile,target) || !ScopedFields.allow(projectile, target) || !ProjectileSpells.allow(projectile, target) || !ProjectileSpells.physicalBladeContact(projectile,target)||!RaphaelBodies.clearContact(projectile,target)) {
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
        if(!ScopedWindTornado.ordinaryHit(projectile,target)||!ScopedNativeLightVolley.allow(projectile,target)||!ScopedAspectualJails.allow(projectile,target)||!dev.tensura.aci.ScopedFlameJails.allow(projectile,target)||!dev.tensura.aci.ScopedBlizzardFields.allow(projectile,target)||!dev.tensura.aci.ScopedCoreBeams.allow(projectile,target)||!dev.tensura.aci.ScopedCoreClouds.allow(projectile,target)||!dev.tensura.aci.ScopedCutShots.castContact(projectile,target)||!dev.tensura.aci.ScopedFireWalls.allow(projectile,target)||!BloodWispBlade.contact(projectile,target)||!ScopedFields.allow(projectile,target)||!RaphaelBodies.clearContact(projectile,target))return false;
        var before=ScopedFields.before(projectile,target,null);
        boolean result=original.call(projectile,target);
        ScopedFields.after(projectile,target,null,before);
        return result;
    }
    @WrapOperation(method="dealDamage(Lnet/minecraft/world/entity/Entity;FF)Z",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$nativeHeatHurt(Entity target,DamageSource source,float amount,Operation<Boolean> original){
        Entity body=(Entity)(Object)this;
        if(!dev.tensura.aci.ScopedCreationRocks.damage(body,target,source,amount)||!dev.tensura.aci.ScopedNativeAuraVolleys.directWrite(body,target,source,amount)||!ScopedWindTornado.write(source,target)||!ScopedNativeLightVolley.damage(body,target,source,amount)||!ScopedChargeLances.write(target,source)||!dev.tensura.aci.ScopedBlizzardFields.damage(target,source))return false;
        if(ScopedAspectualJails.marked(body)&&(!(target instanceof LivingEntity t)||!ScopedAspectualJails.damageSource(body,t,source))
            ||dev.tensura.aci.ScopedFlameJails.marked(body)&&(!(target instanceof LivingEntity u)||!dev.tensura.aci.ScopedFlameJails.damageSource(body,u,source)))return false;
        if(ScopedPrismaticFracture.marked(body))
            return ScopedPrismaticFracture.hurt(body,target,source,amount,()->original.call(target,source,amount));
        return dev.tensura.aci.ScopedCoreSpikes.allow((Entity)(Object)this,target)&&dev.tensura.aci.ShizuHeatStorm.allow((Entity)(Object)this,target)&&dev.tensura.aci.ScopedCoreBeams.allow((Entity)(Object)this,target)&&dev.tensura.aci.ScopedCoreClouds.allow((Entity)(Object)this,target)&&dev.tensura.aci.ScopedFireWalls.allow((Entity)(Object)this,target)&&dev.tensura.aci.ScopedCutShots.castContact((Entity)(Object)this,target)&&SerpentWindBlade.contact((Entity)(Object)this,target)&&GnomeStorm.shotContact((Entity)(Object)this,target)&&BloodWispBlade.contact((Entity)(Object)this,target)&&RaphaelBodies.clearContact((Entity)(Object)this,target)
            &&HeatWavePress.hurt((Entity)(Object)this,target,source,amount,
                ()->dev.tensura.aci.ScopedCutShots.auraSlashNativeHurt(body,target,source,()->original.call(target,source,amount)));
    }

    @WrapOperation(method="dealDamage(Lnet/minecraft/world/entity/Entity;FF)Z",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$noAddedHeatComponent(Entity target,DamageSource first,float amount,DamageSource second,float extra,Operation<Boolean> original){
        Entity body=(Entity)(Object)this;
        if(ScopedPrideCopy.marked(body))
            return ScopedPrideCopy.split(body,target,first,amount,second,extra,()->original.call(target,first,amount,second,extra));
        if(dev.tensura.aci.ScopedZombieBreath.marked(body))
            return dev.tensura.aci.ScopedZombieBreath.split(body,target,first,amount,second,extra,()->original.call(target,first,amount,second,extra));
        if(ScopedPrismaticFracture.marked(body)||!ScopedWindTornado.write(first,target)||!ScopedWindTornado.write(second,target)||ScopedNativeLightVolley.marked(body)||!ScopedChargeLances.write(target,first)||!ScopedChargeLances.write(target,second)||!dev.tensura.aci.ScopedBlizzardFields.damage(target,first)||!dev.tensura.aci.ScopedBlizzardFields.damage(target,second))return false;
        if(ScopedAspectualJails.marked(body)&&(!(target instanceof LivingEntity t)||!ScopedAspectualJails.damageSource(body,t,first)
            ||!ScopedAspectualJails.damageSource(body,t,second))
            ||dev.tensura.aci.ScopedFlameJails.marked(body)&&(!(target instanceof LivingEntity u)||!dev.tensura.aci.ScopedFlameJails.damageSource(body,u,first)
                ||!dev.tensura.aci.ScopedFlameJails.damageSource(body,u,second)))return false;
        return dev.tensura.aci.ScopedCoreSpikes.allow((Entity)(Object)this,target)&&dev.tensura.aci.ShizuHeatStorm.allow((Entity)(Object)this,target)&&dev.tensura.aci.ScopedCoreBeams.allow((Entity)(Object)this,target)&&dev.tensura.aci.ScopedCoreClouds.allow((Entity)(Object)this,target)&&dev.tensura.aci.ScopedFireWalls.allow((Entity)(Object)this,target)&&dev.tensura.aci.ScopedCutShots.castContact((Entity)(Object)this,target)&&!BloodWispBlade.marked((Entity)(Object)this)&&!HeatWavePress.marked((Entity)(Object)this)&&!RaphaelBodies.marked((Entity)(Object)this)&&dev.tensura.aci.ScopedCurrentUnbroken.projectile(body,target,second,extra,()->original.call(target,first,amount,second,extra));
    }

    @Inject(method="applyEffectAround",at=@At("HEAD"),cancellable=true)
    private void aci$noBladeAura(double radius,CallbackInfo ci) {
        if (ScopedChargeLances.marked((Entity)(Object)this)||ProjectileSpells.cutShot((Entity)(Object)this)||SerpentWindBlade.marked((Entity)(Object)this)||GnomeStorm.marked((Entity)(Object)this)||ProjectileSpells.isCommonBlade((Entity)(Object)this)||RaphaelBodies.marked((Entity)(Object)this)||ProjectileSpells.isExpandedLance((Entity)(Object)this)||dev.tensura.aci.SpiritStagSolarWave.marked((Entity)(Object)this)||BloodWispBlade.marked((Entity)(Object)this)||ScopedAspectualJails.marked((Entity)(Object)this)||dev.tensura.aci.ScopedFlameJails.marked((Entity)(Object)this)||dev.tensura.aci.ScopedBlizzardFields.marked((Entity)(Object)this)) ci.cancel();
    }

    @WrapOperation(method="hitEntity",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/TensuraProjectile;knockBack(Lnet/minecraft/world/entity/Entity;)V"))
    private void aci$noBladeExtraKnockback(TensuraProjectile projectile,Entity target,Operation<Void> original) {
        if(ScopedPrideCopy.marked(projectile)){
            ScopedPrideCopy.impulse(projectile,target,()->original.call(projectile,target));return;
        }
        if (!ProjectileSpells.isCommonBlade(projectile)&&!HeatWavePress.marked(projectile)&&!RaphaelBodies.marked(projectile)&&ScopedAspectualJails.allow(projectile,target)&&!dev.tensura.aci.ScopedFlameJails.marked(projectile)) original.call(projectile,target);
    }

    @WrapOperation(method="hitEntity",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/TensuraProjectile;applyBurn(Lnet/minecraft/world/entity/Entity;)V"),require=1)
    private void aci$noJailBurn(TensuraProjectile projectile,Entity target,Operation<Void> stock){
        if(!ScopedAspectualJails.marked(projectile))stock.call(projectile,target);
    }

    @WrapOperation(method="applyMobEffects",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"),require=1)
    private boolean aci$actualJailSilence(LivingEntity t,MobEffectInstance effect,Entity owner,ManasSkill ability,int mode,Operation<Boolean> stock){
        return ScopedAspectualJails.silence((Entity)(Object)this,t,effect,owner,ability,mode,()->stock.call(t,effect,owner,ability,mode));
    }

    @com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method="applyMobEffects")
    private boolean aci$ownedSleepRefresh(LivingEntity target,Operation<Boolean> original){
        return dev.tensura.aci.ScopedCoreClouds.sleepStatus((Entity)(Object)this,target,()->original.call(target));
    }

    @Inject(method="applyMobEffects",at=@At("HEAD"),cancellable=true,remap=false)
    private void aci$fieldEffect(LivingEntity target,CallbackInfoReturnable<Boolean> result){
        if(!ScopedAspectualJails.allow((Entity)(Object)this,target)||dev.tensura.aci.ScopedFlameJails.marked((Entity)(Object)this)||!dev.tensura.aci.ShizuHeatStorm.allow((Entity)(Object)this,target)||!dev.tensura.aci.ScopedCoreBeams.allow((Entity)(Object)this,target)||!dev.tensura.aci.ScopedCoreClouds.allow((Entity)(Object)this,target)||ProjectileSpells.isCommonBlade((Entity)(Object)this) || HeatWavePress.marked((Entity)(Object)this) ||RaphaelBodies.marked((Entity)(Object)this)|| BloodWispBlade.marked((Entity)(Object)this)|| !dev.tensura.aci.ScopedCutShots.castContact((Entity)(Object)this,target) || !ScopedFields.allow((Entity)(Object)this,target))result.setReturnValue(false);
    }
}
