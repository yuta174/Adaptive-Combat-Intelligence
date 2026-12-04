package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmaresHammers;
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
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets=NightmaresLances.MAKER,remap=false)
public abstract class NightmaresHammerMixin {
    @Inject(method="startHammer",at=@At("HEAD"))
    private static void aci$rememberHammer(ServerLevel level,LivingEntity caster,MakeElement element,DamageSource source,Vec3 point,float damage,CallbackInfo ci){
        NightmaresHammers.observeStart(caster,source);
    }

    // Filter before the native area loop so no damage, knockback or elemental effect can reach a bystander.
    @Inject(method="lambda$tickHammers$2",at=@At("HEAD"),cancellable=true)
    private static void aci$guardHammer(@Coerce Object hammer,LivingEntity target,CallbackInfoReturnable<Boolean> cir){
        if(!NightmaresHammers.allowed(((NightmaresHammerAccess)hammer).aci$hammerSource(),target))cir.setReturnValue(false);
    }

    @WrapOperation(method="tickHammers",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$observeDamage(LivingEntity target,DamageSource source,float damage,Operation<Boolean> original){
        if(!NightmaresHammers.tracked(source))return original.call(target,source,damage);
        float health=target.getHealth();
        double spirit=NightmaresLances.spiritual(target);
        boolean result=original.call(target,source,damage);
        NightmaresHammers.outcome(source,target,health,spirit);
        return result;
    }
}
