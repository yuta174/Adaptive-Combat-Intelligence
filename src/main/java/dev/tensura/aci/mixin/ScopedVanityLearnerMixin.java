package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedVanityLearner;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.unique.vanity.AbstractVanitySkill",remap=false)
public abstract class ScopedVanityLearnerMixin {
    @WrapMethod(method="onTakenDamage")
    private boolean aci$borrowLearner(ManasSkillInstance i,LivingEntity actor,DamageSource d,
                                      Changeable<Float> amount,Operation<Boolean> body){
        return ScopedVanityLearner.damage(this,i,actor,d,amount,()->body.call(i,actor,d,amount));
    }
    @WrapOperation(method="onTakenDamage",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;isToggled()Z"))
    private boolean aci$afterMirror(ManasSkillInstance i,Operation<Boolean> stock,ManasSkillInstance expected,
                                    LivingEntity actor,DamageSource d){
        return i==expected?ScopedVanityLearner.gate(i,d,()->stock.call(i)):stock.call(i);
    }
    @Inject(method="onTakenDamage",require=1,at=@At(value="INVOKE",shift=At.Shift.AFTER,
        target="Lcom/github/hvnbael/trnightmare/ability/skill/unique/vanity/VanityLearner;onHit(Lcom/github/hvnbael/trnightmare/ability/skill/unique/vanity/AbstractVanitySkill;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private void aci$beforePassives(ManasSkillInstance i,LivingEntity a,DamageSource d,Changeable<Float> amount,
                                     CallbackInfoReturnable<Boolean> ci){
        ScopedVanityLearner.after(i,d);
    }
    @WrapOperation(method={"onEffectAdded","onTouchEntity"},require=2,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;isToggled()Z"))
    private boolean aci$noSecondaryLearning(ManasSkillInstance i,Operation<Boolean> stock){
        return ScopedVanityLearner.effectGate(i,()->stock.call(i));
    }
}
