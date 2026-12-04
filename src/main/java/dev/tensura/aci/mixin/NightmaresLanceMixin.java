package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareMakerMagicConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmaresLances;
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

@Pseudo
@Mixin(targets=NightmaresLances.MAKER,remap=false)
public abstract class NightmaresLanceMixin {
    @Inject(method="startVolley",at=@At("HEAD"))
    private static void aci$rememberVolley(ServerLevel level,LivingEntity caster,MakeElement element,DamageSource source,float damage,CallbackInfo ci){
        NightmaresLances.observeStart(caster,source);
    }

    @Redirect(method="fireLance",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getLookAngle()Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 aci$lockedDirection(LivingEntity caster,@Coerce Object volley,int index,NightmareMakerMagicConfig.Lance settings){
        return NightmaresLances.direction(caster,(NightmaresLances.SourceAccess)volley);
    }

    @Redirect(method="tickLances",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic$Lance;target()Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$guardImpact(@Coerce Object shot){
        return NightmaresLances.impactTarget((NightmaresLances.ImpactAccess)shot);
    }

    @WrapOperation(method="tickLances",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$observeDamage(LivingEntity target,DamageSource source,float damage,Operation<Boolean> original){
        if(!NightmaresLances.tracked(source))return original.call(target,source,damage);
        float before=target.getHealth();
        double spirit=NightmaresLances.spiritual(target);
        boolean hit=original.call(target,source,damage);
        NightmaresLances.outcome(source,target,before,spirit);
        return hit;
    }
}
