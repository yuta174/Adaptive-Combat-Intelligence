package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GrimoireCoffin;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.AbstractGrimoireMagic",remap=false)
abstract class GrimoirePaymentMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$guardCoffinDebit(LivingEntity actor,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return GrimoireBursts.debit(actor,i,mode,()->GrimoireCoffin.debit(actor,i,mode,()->stock.call(actor,i,mode)));
    }
}
