package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCaptivator;
import io.github.manasmods.manascore.skill.api.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedCaptivator.TYPE,remap=false)
abstract class ScopedCaptivatorMixin implements ScopedCaptivator.Woven {
    @WrapMethod(method="onPressed")
    private void aci$paidUnveil(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(ScopedCaptivator.enter(this,a,i,key,mode))original.call(i,a,key,mode);
    }
    @WrapOperation(method="unveil",require=3,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$originalUnveilTarget(LivingEntity target,MobEffectInstance effect,Entity caster,ManasSkill skill,int mode,Operation<Boolean> original){
        return ScopedCaptivator.apply(target,effect,caster,skill,mode,()->original.call(target,effect,caster,skill,mode));
    }
}
