package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCoreBeams;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(targets=ScopedCoreBeams.BLOOD_TYPE,remap=false)
abstract class ScopedCoreBloodBeamCostMixin {
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$start(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedCoreBeams.firstBloodFee(a,i,mode,()->original.call(a,i,mode));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$health(LivingEntity a,DamageSource src,float amount,Operation<Boolean> original){
        return ScopedCoreBeams.bloodHealth(a,src,amount,()->original.call(a,src,amount));
    }
}
