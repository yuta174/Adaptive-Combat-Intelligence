package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedRetainedTouch;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo @Mixin(targets="io.github.Memoires.mysticism.ability.skill.unique.CultivatorSkill",remap=false)
abstract class ScopedCultivatorCoefficientMixin implements ScopedRetainedTouch.MysticHook {
        @WrapMethod(method="onDamageEntity")
        private boolean aci$hitCultivator(ManasSkillInstance i,LivingEntity a,LivingEntity victim,
                DamageSource d,Changeable<Float> amount,Operation<Boolean> original){
            return ScopedRetainedTouch.contact(true,this,i,a,victim,d,amount==null?null:amount.get(),
                ()->original.call(i,a,victim,d,amount));
        }
}
