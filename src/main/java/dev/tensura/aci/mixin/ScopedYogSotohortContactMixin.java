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

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.ultimate.YogSotohortSkill",remap=false)
abstract class ScopedYogSotohortContactMixin {
    @WrapOperation(method="onTouchEntity",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/YogSotohortSkill;isInSlot(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$YogSotohortSlot(@Coerce Object provider,LivingEntity actor,ManasSkillInstance i,int mode,Operation<Boolean> stock,
            ManasSkillInstance learned,LivingEntity attacker,LivingEntity target,DamageSource source,Changeable<Float> amount){
        if(mode!=0||i==null||i!=learned||i.getSkill()!=provider||actor!=attacker)return stock.call(provider,actor,i,mode);
        return ScopedMagiculeResponses.touch(i,actor,target,source,amount==null?null:amount.get(),
            ()->stock.call(provider,actor,i,mode));
    }
}
