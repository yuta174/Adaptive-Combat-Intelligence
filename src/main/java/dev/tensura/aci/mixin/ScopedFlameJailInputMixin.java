package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedFlameJails;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets={ScopedFlameJails.STORM_SKILL,ScopedFlameJails.FLARE_SKILL},remap=false)
abstract class ScopedFlameJailInputMixin implements ScopedFlameJails.InputHook {
    @WrapMethod(method="onPressed")
    private void aci$pinOriginalPress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(ScopedFlameJails.nativePress(a,i,key,mode))original.call(i,a,key,mode);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$exactNativeCharge(ManasSkillInstance i,LivingEntity a,int duration,int mode,Operation<Boolean> original){
        return ScopedFlameJails.nativeHold(a,i,duration,mode)&&original.call(i,a,duration,mode);
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$nativeOriginalOnly(LivingEntity a,double range,boolean fluid,boolean living,Operation<LivingEntity> original,
            ManasSkillInstance i,LivingEntity actor,int key,int mode){
        return ScopedFlameJails.picked(a,i,original.call(a,range,fluid,living));
    }
}
