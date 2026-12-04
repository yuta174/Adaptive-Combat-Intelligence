package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmaresGeysers;
import dev.tensura.aci.NightmaresLances;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets=NightmaresGeysers.FORMS,remap=false)
public abstract class NightmaresGeyserMixin {
    @Inject(method="startGeyser",at=@At("HEAD"))
    private static void aci$rememberGeyser(ServerLevel level,LivingEntity caster,MakeElement element,DamageSource source,float damage,CallbackInfoReturnable<Boolean> ci){
        NightmaresGeysers.observeStart(caster,source);
    }

    // Preserve native ground sampling; only replace the aimed entity for this ACI-owned eruption.
    @WrapOperation(method="startGeyser",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerForms;aimed(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$aimGeyser(ServerLevel level,LivingEntity caster,double range,Operation<LivingEntity> original){
        var target=NightmaresGeysers.anchor(caster);
        return target==null?original.call(level,caster,range):target;
    }

    // Filter before the native area loop so no damage, knockback or elemental effect can reach a bystander.
    @Inject(method="lambda$tickGeysers$8",at=@At("HEAD"),cancellable=true)
    private static void aci$guardGeyser(@Coerce Object geyser,LivingEntity target,CallbackInfoReturnable<Boolean> cir){
        if(!NightmaresGeysers.allowed(((NightmaresGeyserAccess)geyser).aci$geyserSource(),target))cir.setReturnValue(false);
    }

    @WrapOperation(method="tickGeysers",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$observeDamage(LivingEntity target,DamageSource source,float damage,Operation<Boolean> original){
        if(!NightmaresGeysers.tracked(source))return original.call(target,source,damage);
        float health=target.getHealth();
        double spirit=NightmaresLances.spiritual(target);
        boolean result=original.call(target,source,damage);
        NightmaresGeysers.outcome(source,target,health,spirit);
        return result;
    }
}
