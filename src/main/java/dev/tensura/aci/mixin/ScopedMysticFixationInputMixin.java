package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMysticFixation;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedMysticFixation.SKILL,remap=false)
abstract class ScopedMysticFixationInputMixin implements ScopedMysticFixation.Woven {
    @WrapMethod(method="onPressed")
    private void aci$claim(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(ScopedMysticFixation.enter(a,i,key,mode))original.call(i,a,key,mode);
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedMysticFixation.debit(a,i,mode,()->original.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$target(LivingEntity a,double range,boolean one,boolean two,Operation<LivingEntity> original){
        return ScopedMysticFixation.select(a,range,one,two,()->original.call(a,range,one,two));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/Memoires/mysticism/effect/ability/FixationEffect;tryApply(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$apply(LivingEntity recipient,MobEffectInstance e,Operation<Boolean> original){
        return ScopedMysticFixation.apply(recipient,e,()->original.call(recipient,e));
    }
}
