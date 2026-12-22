package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeDebuffGuard;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import io.github.manasmods.tensura.ability.skill.unique.AntiSkill;

@Pseudo @Mixin(targets="io.github.manasmods.tensura.ability.skill.unique.AntiSkill",remap=false)
abstract class ScopedAntiGuardMixin {
    @WrapOperation(method="onEffectAdded",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/ability/skill/unique/AntiSkill;isInSlot(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;)Z"))
    private boolean aci$guardAnti(AntiSkill self,LivingEntity actor,ManasSkillInstance checked,Operation<Boolean> nativeCheck,
            ManasSkillInstance learned,LivingEntity receiver,Entity from,Changeable<MobEffectInstance> incoming){
        if(actor!=receiver||checked!=learned)return nativeCheck.call(self,actor,checked);
        return ScopedNativeDebuffGuard.slot(self,learned,receiver,from,incoming==null?null:incoming.get(),
            ()->nativeCheck.call(self,actor,checked));
    }
}
