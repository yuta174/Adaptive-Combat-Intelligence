package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAspectualJails;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets={ScopedAspectualJails.WATER_SKILL,ScopedAspectualJails.AIR_SKILL},remap=false)
abstract class ScopedAspectualJailInputMixin implements ScopedAspectualJails.InputHook {
    @WrapMethod(method="onPressed")
    private void aci$jailPress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(ScopedAspectualJails.nativePress(a,i,key,mode))original.call(i,a,key,mode);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$jailHold(ManasSkillInstance i,LivingEntity a,int ticks,int mode,Operation<Boolean> original){
        return ScopedAspectualJails.nativeHold(a,i,ticks,mode)&&original.call(i,a,ticks,mode);
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$originalRay(LivingEntity a,double range,boolean fluid,boolean living,Operation<LivingEntity> original,
            ManasSkillInstance i,LivingEntity caster,int key,int mode){
        return ScopedAspectualJails.selected(a,i,original.call(a,range,fluid,living));
    }
}
