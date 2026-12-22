package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedSpellImpact;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;

@Pseudo @Mixin(targets={"com.github.hvnbael.trnightmare.ability.skill.unique.InfinitySkill",
    "com.github.hvnbael.trnightmare.ability.skill.ultimate.LivyatanSkill"},remap=false)
public abstract class ScopedSpellImpactMixin {
    @WrapMethod(method="onDamageEntity")
    private boolean aci$spellImpact(ManasSkillInstance i,LivingEntity actor,LivingEntity victim,DamageSource d,
                                    Changeable<Float> value,Operation<Boolean> body){
        return ScopedSpellImpact.apply(this,i,actor,victim,d,value,()->body.call(i,actor,victim,d,value));
    }
}
