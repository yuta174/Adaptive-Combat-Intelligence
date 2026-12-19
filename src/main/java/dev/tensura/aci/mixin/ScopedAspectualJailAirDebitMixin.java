package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAspectualJails;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import io.github.manasmods.tensura.ability.magic.aspectual.wind.AirflowShutMagic;
@Mixin(value=AirflowShutMagic.class,remap=false)
abstract class ScopedAspectualJailAirDebitMixin {
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/ability/magic/aspectual/wind/AirflowShutMagic;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;DD)Z"))
    private boolean aci$initialJailHoldDebit(AirflowShutMagic m,LivingEntity a,ManasSkillInstance i,double ap,double mp,Operation<Boolean> original){
        return ScopedAspectualJails.firstHoldDebit(a,i,ap,mp,()->original.call(m,a,i,ap,mp));
    }
}
