package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ArcaneSenseToggles;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.extra.UniversalPerceptionSkill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=UniversalPerceptionSkill.class,remap=false)
abstract class ScopedCoreUniversalSenseMixin implements ArcaneSenseToggles.UniversalWoven {
    @WrapOperation(method="onTick",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$oneNativeUpkeep(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> nativeBill){
        return ArcaneSenseToggles.universalBill(a,i,mode,()->nativeBill.call(a,i,mode));
    }
}
