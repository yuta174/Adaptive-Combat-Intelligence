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

public final class ScopedRetainedTouchMixins {
    private ScopedRetainedTouchMixins(){}

    @Pseudo @Mixin(targets="io.github.manasmods.tensura.ability.skill.unique.PrideSkill",remap=false)
    public abstract static class Pride {
        @WrapMethod(method="onDamageEntity")
        private boolean aci$hitPride(ManasSkillInstance i,LivingEntity a,LivingEntity victim,
                DamageSource d,Changeable<Float> amount,Operation<Boolean> original){
            return ScopedRetainedTouch.contact(true,this,i,a,victim,d,amount==null?null:amount.get(),
                ()->original.call(i,a,victim,d,amount));
        }
        @WrapMethod(method="onTouchEntity")
        private boolean aci$retainedPride(ManasSkillInstance i,LivingEntity a,LivingEntity victim,
                DamageSource d,Changeable<Float> amount,Operation<Boolean> original){
            return ScopedRetainedTouch.contact(false,this,i,a,victim,d,amount==null?null:amount.get(),
                ()->original.call(i,a,victim,d,amount));
        }
    }

    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.ultimate.LuciferSkill",remap=false)
    public abstract static class Lucifer {
        @WrapMethod(method="onDamageEntity")
        private boolean aci$hitLucifer(ManasSkillInstance i,LivingEntity a,LivingEntity victim,
                DamageSource d,Changeable<Float> amount,Operation<Boolean> original){
            return ScopedRetainedTouch.contact(true,this,i,a,victim,d,amount==null?null:amount.get(),
                ()->original.call(i,a,victim,d,amount));
        }
        @WrapMethod(method="onTouchEntity")
        private boolean aci$retainedLucifer(ManasSkillInstance i,LivingEntity a,LivingEntity victim,
                DamageSource d,Changeable<Float> amount,Operation<Boolean> original){
            return ScopedRetainedTouch.contact(false,this,i,a,victim,d,amount==null?null:amount.get(),
                ()->original.call(i,a,victim,d,amount));
        }
    }

    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.ultimate.SecretiveManasSkill",remap=false)
    public abstract static class Memorial {
        @WrapMethod(method="onDamageEntity")
        private boolean aci$hitMemorial(ManasSkillInstance i,LivingEntity a,LivingEntity victim,
                DamageSource d,Changeable<Float> amount,Operation<Boolean> original){
            return ScopedRetainedTouch.contact(true,this,i,a,victim,d,amount==null?null:amount.get(),
                ()->original.call(i,a,victim,d,amount));
        }
        @WrapMethod(method="onTouchEntity")
        private boolean aci$retainedMemorial(ManasSkillInstance i,LivingEntity a,LivingEntity victim,
                DamageSource d,Changeable<Float> amount,Operation<Boolean> original){
            return ScopedRetainedTouch.contact(false,this,i,a,victim,d,amount==null?null:amount.get(),
                ()->original.call(i,a,victim,d,amount));
        }
    }
}
