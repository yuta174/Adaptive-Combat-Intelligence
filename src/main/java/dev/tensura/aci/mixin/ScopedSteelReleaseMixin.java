package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedChantedSteel;
import dev.tensura.aci.ScopedIronDragonSword;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
@Pseudo
@Mixin(targets=ScopedChantedSteel.PKG+"ChantedSteelMagic",remap=false)
public abstract class ScopedSteelReleaseMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"),require=1)
    private boolean aci$beforeDebit(LivingEntity caster,ManasSkillInstance skill,int mode,Operation<Boolean> call){
        return ScopedIronDragonSword.debit(caster,skill,mode,()->ScopedChantedSteel.debit(caster,skill,mode,()->call.call(caster,skill,mode)));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/ChantedSteelMagic;cast(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;I)V"),require=1)
    private void aci$cast(@Coerce Object steel,ServerLevel level,ManasSkillInstance skill,LivingEntity caster,int mode,Operation<Void> call){
        ScopedChantedSteel.enter(caster,skill,mode,()->call.call(steel,level,skill,caster,mode));
    }
}
