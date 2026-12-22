package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedMagiculeResponses;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.ultimate.YogSothothSkill",remap=false)
abstract class ScopedYogSothothContactMixin {
    @WrapOperation(method="onTouchEntity",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/YogSothothSkill;isInSlot(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;)Z"))
    private boolean aci$YogSothothSlot(@Coerce Object provider,LivingEntity actor,ManasSkillInstance i,Operation<Boolean> stock,
            ManasSkillInstance learned,LivingEntity attacker,LivingEntity target,DamageSource source,Changeable<Float> amount){
        if(i==null||i!=learned||i.getSkill()!=provider||actor!=attacker)return stock.call(provider,actor,i);
        return ScopedMagiculeResponses.touch(i,actor,target,source,amount==null?null:amount.get(),
            ()->stock.call(provider,actor,i));
    }
}
