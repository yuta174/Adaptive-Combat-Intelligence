package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeShields;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(targets=ScopedNativeShields.ART,remap=false)
abstract class ScopedNativeShieldAuraMixin implements ScopedNativeShields.Hook {
    @WrapMethod(method="onHeld")
    private boolean aci$claim(ManasSkillInstance i,LivingEntity a,int held,int mode,Operation<Boolean> call){
        return ScopedNativeShields.entry(ScopedNativeShields.AURA,a,i,held,mode)&&call.call(i,a,held,mode);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> call){
        return ScopedNativeShields.debit(ScopedNativeShields.AURA,a,i,mode,()->call.call(a,i,mode));
    }
}
