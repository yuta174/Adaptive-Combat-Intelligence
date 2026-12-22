package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.FlameBreathChannel;
import dev.tensura.aci.ScopedSharedFlameBreath;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.extra.FlameDominationSkill;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=FlameDominationSkill.class,remap=false)
abstract class ScopedSharedFlameBreathInputMixin implements ScopedSharedFlameBreath.HeldHook {
    @WrapMethod(method="onHeld")
    private boolean aci$exactPlainHeld(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
        return FlameBreathChannel.enterSharedFlameHeld(a,i,tick,mode)&&stock.call(i,a,tick,mode);
    }
    @WrapMethod(method="onTouchEntity")
    private boolean aci$noTemporarySlotPassive(ManasSkillInstance i,LivingEntity a,LivingEntity t,
            DamageSource src,Changeable<Float> amount,Operation<Boolean> stock){
        return FlameBreathChannel.sharedFlameInput(a,i)||stock.call(i,a,t,src,amount);
    }
}
