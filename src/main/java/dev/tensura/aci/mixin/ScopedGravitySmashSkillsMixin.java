package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedGravitySmash;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={ScopedGravitySmash.MANIP,ScopedGravitySmash.DOM},remap=false)
abstract class ScopedGravitySmashSkillsMixin implements ScopedGravitySmash.Woven {
    @Unique private static final String ACI_SMASH="onDamageEntity(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;Lio/github/manasmods/manascore/network/api/util/Changeable;)Z";
    @WrapMethod(method=ACI_SMASH)
    private boolean aci$oneNativeLocalSmash(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource source,
            Changeable<Float> amount,Operation<Boolean> stock){
        return ScopedGravitySmash.smash(i,a,t,source,amount,local->stock.call(i,a,t,source,local));
    }
    @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",
      target="Lio/github/manasmods/tensura/util/AttributeHelper;multiplyElementalBoost(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;D)V"))
    private void aci$claimNativeGravityBoost(LivingEntity a,Holder<Attribute> attr,double factor,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity actor){
        ScopedGravitySmash.nativeBoost(a,attr,factor,i,()->stock.call(a,attr,factor));
    }
}
