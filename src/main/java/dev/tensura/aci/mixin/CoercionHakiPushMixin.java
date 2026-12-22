package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.DirectCoercion;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="io.github.manasmods.tensura.ability.skill.extra.HakiSkill",remap=false)
abstract class CoercionHakiPushMixin {
    @Inject(method="hakiPush",at=@At("HEAD"),cancellable=true)
    private static void aci$claimHaki(LivingEntity victim,Entity source,ManasSkillInstance skill,int amp,CallbackInfo ci) {
        if(!DirectCoercion.claimNativePush(victim,source,skill,amp))ci.cancel();
    }

    @WrapOperation(method="hakiPush",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(Lnet/minecraft/world/phys/Vec3;)V"))
    private static void aci$afterForceMovement(LivingEntity victim,Vec3 vector,Operation<Void> original,
            LivingEntity expected,Entity source,ManasSkillInstance skill,int amp) {
        if(dev.tensura.aci.OriginsHeldFields.basePushWrite(victim,vector)&&DirectCoercion.allowNativePush(victim,source,skill,vector))original.call(victim,vector);
    }
}
