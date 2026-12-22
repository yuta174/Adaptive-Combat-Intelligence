package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.skill.ultimate.ManasCompanionSkill;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedManasCompanionFocus;
import static dev.tensura.aci.ScopedManasCompanionFocus.Event.*;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

public interface ScopedManasCompanionFocusMixins {
    @Mixin(value=ManasSkillInstance.class,remap=false)
    abstract class Events {
        @WrapMethod(method="onTick")
        private void aci$focusTick(LivingEntity a,Operation<Void> stock){
            ScopedManasCompanionFocus.around(TICK,(ManasSkillInstance)(Object)this,a,null,null,()->{stock.call(a);return true;});
        }
        @WrapMethod(method="onTakenDamage")
        private boolean aci$focusTaken(LivingEntity a,DamageSource d,Changeable<Float> amount,Operation<Boolean> stock){
            return ScopedManasCompanionFocus.around(TAKEN,(ManasSkillInstance)(Object)this,a,null,d,()->stock.call(a,d,amount));
        }
        @WrapMethod(method="onDamageEntity")
        private boolean aci$focusHit(LivingEntity a,LivingEntity t,DamageSource d,Changeable<Float> amount,Operation<Boolean> stock){
            return ScopedManasCompanionFocus.around(HIT,(ManasSkillInstance)(Object)this,a,t,d,()->stock.call(a,t,d,amount));
        }
        @WrapMethod(method="onDeath")
        private boolean aci$focusDeath(LivingEntity a,DamageSource d,Operation<Boolean> stock){
            return ScopedManasCompanionFocus.around(DEATH,(ManasSkillInstance)(Object)this,a,null,d,()->stock.call(a,d));
        }
    }
    @Mixin(value=ManasCompanionSkill.class,remap=false)
    abstract class Gate {
        @Shadow protected abstract ResourceLocation egoId();
        @WrapOperation(method="isBonusActive(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;)Z",
            require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/TensuraSkill;isInSlot(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;)Z"))
        private boolean aci$realBaseSlot(TensuraSkill baseSkill,LivingEntity a,ManasSkillInstance base,Operation<Boolean> stock){
            return ScopedManasCompanionFocus.read((ManasCompanionSkill)(Object)this,egoId(),baseSkill,a,base,()->stock.call(baseSkill,a,base));
        }
    }
}
