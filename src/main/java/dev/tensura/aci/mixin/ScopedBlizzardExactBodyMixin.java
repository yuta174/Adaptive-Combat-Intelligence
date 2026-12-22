package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedBlizzardFields;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.tensura.entity.magic.barrier.BlizzardEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=BlizzardEntity.class,remap=false)
abstract class ScopedBlizzardExactBodyMixin implements ScopedBlizzardFields.BodyHook {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$pruneExactRetargetedField(CallbackInfo ci){
        if(ScopedBlizzardFields.retireIfInvalid((Entity)(Object)this))ci.cancel();
    }
    @WrapMethod(method="applyEffect")
    private void aci$originalOnlyNativePulse(LivingEntity t,Operation<Void> original){
        ScopedBlizzardFields.apply((Entity)(Object)this,t,()->original.call(t));
    }
    @WrapOperation(method="applyEffect",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/magic/barrier/BlizzardEntity;dealDamage(Lnet/minecraft/world/entity/Entity;FF)Z"))
    private boolean aci$trueNativeDamageOnly(BlizzardEntity b,Entity t,float damage,float scale,Operation<Boolean> original){
        return ScopedBlizzardFields.withContact(b,t,damage,scale,()->original.call(b,t,damage,scale));
    }
    @WrapOperation(method="applyEffect",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$neverInventOrShiftChill(LivingEntity t,MobEffectInstance status,Entity a,ManasSkill skill,int mode,Operation<Boolean> original){
        return ScopedBlizzardFields.admitStatus((Entity)(Object)this,()->original.call(t,status,a,skill,mode));
    }
    @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/magic/barrier/BlizzardEntity;shouldGrief()Z"))
    private boolean aci$neverNativeTerrainEffect(BlizzardEntity b,Operation<Boolean> original){
        return !ScopedBlizzardFields.marked(b)&&original.call(b);
    }
    @Inject(method="lambda$tick$0",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$noDeferredBlockChange(BlockPos p,CallbackInfo ci){
        if(ScopedBlizzardFields.marked((Entity)(Object)this))ci.cancel();
    }
}
