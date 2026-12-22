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

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.unique.SoulShrineSkill",remap=false)
public abstract class ScopedShrineImmunityMixin {
    @WrapMethod(method="onEffectAdded")
    private boolean aci$shrineImmunity(ManasSkillInstance i,LivingEntity actor,Entity src,
                                    Changeable<MobEffectInstance> effect,Operation<Boolean> stock){
        return ScopedFortunePurge.response(this,i,actor,src,effect,()->stock.call(i,actor,src,effect));
    }
}
