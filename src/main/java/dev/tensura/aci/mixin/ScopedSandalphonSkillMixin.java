package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedSandalphonDispel;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo @Mixin(targets=ScopedSandalphonDispel.SKILL,remap=false)
abstract class ScopedSandalphonSkillMixin implements ScopedSandalphonDispel.Woven{
    @WrapMethod(method="onDamageEntity")
    private boolean aci$oneRealSelectedDispel(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,
                                             Changeable<Float> damage,Operation<Boolean> nativeHit){
        return ScopedSandalphonDispel.response(i,a,t,d,damage,()->nativeHit.call(i,a,t,d,damage));
    }
}
