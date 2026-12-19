package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCutShots;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(targets=ScopedCutShots.CANNON,remap=false)
public abstract class ScopedCannonLaunchMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IF)Z"))
    private boolean aci$cost(LivingEntity a,ManasSkillInstance i,int mode,float multiplier,Operation<Boolean> stock){
        return ScopedCutShots.scaledPayment(a,i,mode,multiplier,()->stock.call(a,i,mode,multiplier));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$insert(Level l,Entity p,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode){
        return ScopedCutShots.insert(l,p,a,()->stock.call(l,p));
    }
}
