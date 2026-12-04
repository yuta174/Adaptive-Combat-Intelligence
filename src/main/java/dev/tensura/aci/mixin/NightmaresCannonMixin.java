package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmaresCannons;
import dev.tensura.aci.NightmaresLances;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets=NightmaresLances.MAKER,remap=false)
public abstract class NightmaresCannonMixin {
    @Inject(method="startCannon",at=@At("TAIL"))
    private static void aci$rememberCannon(ServerLevel level,LivingEntity caster,ManasSkillInstance skill,int mode,MakeElement element,DamageSource source,float damage,CallbackInfo ci){
        NightmaresCannons.start(caster,skill,mode,source);
    }

    @Inject(method="fireCannon",at=@At("HEAD"),cancellable=true)
    private static void aci$guardFire(LivingEntity caster,CallbackInfoReturnable<Boolean> cir){
        if(!NightmaresCannons.armedValid(caster))cir.setReturnValue(false);
    }

    @Redirect(method="fireCannon",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getLookAngle()Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 aci$fireDirection(LivingEntity caster){return NightmaresCannons.direction(caster);}

    // ACI disarms through the same cleanup/cooldown branch used by native expiry.
    @Redirect(method="tickCannons",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;isAlive()Z"))
    private static boolean aci$checkCannon(LivingEntity caster){return caster.isAlive()&&NightmaresCannons.armedValid(caster);}

    @Redirect(method="finish",at=@At(value="FIELD",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic$Cannon;caster:Lnet/minecraft/world/entity/LivingEntity;",ordinal=0))
    private static LivingEntity aci$finishCannon(@Coerce Object cannon){
        // Accessor is separate because the record/class is private in the addon.
        var caster=((NightmaresCannonAccess)cannon).aci$cannonCaster();
        NightmaresCannons.forget(caster);
        return caster;
    }

    @Inject(method="lambda$tickShots$4",at=@At("HEAD"),cancellable=true)
    private static void aci$guardImpact(@Coerce Object shot,LivingEntity target,CallbackInfoReturnable<Boolean> cir){
        if(!NightmaresCannons.allowed(((NightmaresCannonShotAccess)shot).aci$cannonShotSource(),target))cir.setReturnValue(false);
    }

    @WrapOperation(method="tickShots",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$observeDamage(LivingEntity target,DamageSource source,float damage,Operation<Boolean> original){
        if(!NightmaresCannons.tracked(source))return original.call(target,source,damage);
        float health=target.getHealth();
        double spirit=NightmaresLances.spiritual(target);
        boolean result=original.call(target,source,damage);
        NightmaresCannons.observed(source,target,health,spirit);
        return result;
    }
}
