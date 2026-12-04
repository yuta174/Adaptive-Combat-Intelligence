package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmaresSaucers;
import dev.tensura.aci.NightmaresGeysers;
import dev.tensura.aci.NightmaresLances;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets=NightmaresGeysers.FORMS,remap=false)
public abstract class NightmaresSaucerMixin {
    @Inject(method="startSaucer",at=@At("HEAD"))
    private static void aci$rememberSaucer(ServerLevel level,LivingEntity caster,MakeElement element,DamageSource source,float damage,CallbackInfoReturnable<Boolean> ci){
        NightmaresSaucers.observeStart(caster,source);
    }

    @WrapOperation(method="tickSaucers",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerForms;strike(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakeElement;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/entity/LivingEntity;FF)V"))
    private static void aci$guardSaucer(ServerLevel level,LivingEntity caster,MakeElement element,DamageSource source,LivingEntity target,float damage,float strength,Operation<Void> strike){
        if(!NightmaresSaucers.tracked(source)){
            strike.call(level,caster,element,source,target,damage,strength);
            return;
        }
        if(!NightmaresSaucers.allowed(source,target))return;
        float health=target.getHealth();
        double spirit=NightmaresLances.spiritual(target);
        strike.call(level,caster,element,source,target,damage,strength);
        NightmaresSaucers.outcome(source,target,health,spirit);
    }
}
