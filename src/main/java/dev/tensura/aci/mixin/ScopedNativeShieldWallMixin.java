package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeShields;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(targets=ScopedNativeShields.WALL,remap=false)
abstract class ScopedNativeShieldWallMixin implements ScopedNativeShields.Hook {
    @WrapMethod(method="onRelease")
    private void aci$claim(ManasSkillInstance i,LivingEntity a,int held,int key,int mode,Operation<Void> call){
        if(ScopedNativeShields.entry(ScopedNativeShields.MAGIC,a,i,held,mode))call.call(i,a,held,key,mode);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> call){
        return ScopedNativeShields.debit(ScopedNativeShields.MAGIC,a,i,mode,()->call.call(a,i,mode));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$insert(Level w,Entity b,Operation<Boolean> call){
        return ScopedNativeShields.insert(ScopedNativeShields.MAGIC,w,b,()->call.call(w,b));
    }
}
