package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.SlayerChannels;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic",remap=false)
abstract class SlayerChannelDebitMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",
      target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$commitOnce(LivingEntity actor,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return SlayerChannels.debit(actor,i,mode,()->stock.call(actor,i,mode));
    }
}
