package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedMysticHarden;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedMysticHarden.IMPL,remap=false)
abstract class ScopedMysticHardenMixin implements ScopedMysticHarden.Woven {
    @WrapMethod(method="onHeld")
    private boolean aci$realHardenTick(ManasSkillInstance i,LivingEntity a,int duration,int mode,Operation<Boolean> stock){
        return ScopedMysticHarden.heldBody(a,i,duration,mode,()->stock.call(i,a,duration,mode));
    }
    @WrapMethod(method="onRelease")
    private void aci$realHardenRelease(ManasSkillInstance i,LivingEntity a,int duration,int key,int mode,Operation<Void> stock){
        ScopedMysticHarden.releaseBody(a,i,duration,key,mode,()->stock.call(i,a,duration,key,mode));
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$realHardenCarrier(LivingEntity t,MobEffectInstance e,Entity source,ManasSkill skill,int mode,
            Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int key,int inputMode){
        return ScopedMysticHarden.status(a,t,e,source,skill,mode,()->stock.call(t,e,source,skill,mode));
    }
    @WrapOperation(method={"onHeld","onRelease"},require=4,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean aci$removeOnlyOwnedHarden(LivingEntity a,Holder<MobEffect> effect,Operation<Boolean> stock){
        return ScopedMysticHarden.remove(a,effect,()->stock.call(a,effect));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"))
    private void aci$nativeHardenCooldown(ManasSkillInstance i,int seconds,int mode,Operation<Void> stock,
            ManasSkillInstance input,LivingEntity a,int age,int key,int inputMode){
        ScopedMysticHarden.cooldown(a,i,seconds,mode,()->stock.call(i,seconds,mode));
    }
}
