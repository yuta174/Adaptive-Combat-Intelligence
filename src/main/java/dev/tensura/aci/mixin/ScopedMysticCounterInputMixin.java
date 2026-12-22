package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMysticCounter;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedMysticCounter.SKILL,remap=false)
abstract class ScopedMysticCounterInputMixin implements ScopedMysticCounter.Woven {
    @WrapMethod(method="onPressed")
    private void aci$claim(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(ScopedMysticCounter.enter(a,i,key,mode))original.call(i,a,key,mode);
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedMysticCounter.debit(a,i,mode,()->original.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$install(LivingEntity actor,MobEffectInstance effect,Operation<Boolean> original){
        return ScopedMysticCounter.install(actor,effect,()->original.call(actor,effect));
    }
}
