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
import io.github.Memoires.mysticism.ability.skill.unique.RestrictedSkill;

@Pseudo @Mixin(targets="io.github.Memoires.mysticism.ability.skill.unique.RestrictedSkill",remap=false)
abstract class ScopedRestrictedGuardMixin {
    @WrapOperation(method="onEffectAdded",require=1,at=@At(value="INVOKE",
        target="Lio/github/Memoires/mysticism/ability/skill/unique/RestrictedSkill;isInSlot(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean aci$guardRestricted(RestrictedSkill self,LivingEntity actor,Operation<Boolean> nativeCheck,
            ManasSkillInstance learned,LivingEntity receiver,Entity from,Changeable<MobEffectInstance> incoming){
        if(actor!=receiver)return nativeCheck.call(self,actor);
        return ScopedNativeDebuffGuard.slot(self,learned,receiver,from,incoming==null?null:incoming.get(),
            ()->nativeCheck.call(self,actor));
    }
}
