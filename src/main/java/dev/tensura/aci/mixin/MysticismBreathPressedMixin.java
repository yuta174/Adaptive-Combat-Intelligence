package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.FlameBreathChannel;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets={
    "io.github.Memoires.mysticism.ability.skill.extra.CryogenicCessationSkill",
    "io.github.Memoires.mysticism.ability.skill.extra.ProfanedProminenceSkill",
    "io.github.Memoires.mysticism.ability.skill.unique.ReshiramSkill"
},remap=false)
abstract class MysticismBreathPressedMixin {
    @WrapMethod(method="onPressed")
    private void aci$guardPress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(!FlameBreathChannel.mysticismScope(a)||FlameBreathChannel.enterPressed(a,i,key,mode))
            original.call(i,a,key,mode);
    }
}
