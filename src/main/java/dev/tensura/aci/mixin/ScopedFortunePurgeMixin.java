package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedFortunePurge;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={"com.github.hvnbael.trnightmare.ability.skill.ultimate.LeviathanSkill",
    "com.github.hvnbael.trnightmare.ability.skill.ultimate.CthulhuSkill"},remap=false)
public abstract class ScopedFortunePurgeMixin {
    @WrapMethod(method="onEffectAdded")
    private boolean aci$fortunePurge(ManasSkillInstance i,LivingEntity actor,Entity src,
                                    Changeable<MobEffectInstance> effect,Operation<Boolean> stock){
        return ScopedFortunePurge.response(this,i,actor,src,effect,()->stock.call(i,actor,src,effect));
    }
    @WrapOperation(method="onEffectAdded",require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/util/EnergyHelper;drainEnergy(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;DZLio/github/manasmods/tensura/util/EnergyHelper$DrainType;Lio/github/manasmods/tensura/util/EnergyHelper$GainType;)Z"))
    private boolean aci$fortunePayment(LivingEntity a,Entity b,double amount,boolean simulate,
                                      EnergyHelper.DrainType drain,EnergyHelper.GainType gain,Operation<Boolean> stock){
        return ScopedFortunePurge.payment(a,b,amount,simulate,drain,gain,()->stock.call(a,b,amount,simulate,drain,gain));
    }
}
