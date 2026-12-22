package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedBlizzardFields;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets={ScopedBlizzardFields.ICE_SKILL,ScopedBlizzardFields.SPIRIT_SKILL},remap=false)
abstract class ScopedBlizzardFieldInputMixin implements ScopedBlizzardFields.InputHook {
    @WrapMethod(method="onPressed")
    private void aci$ownedNativePress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(ScopedBlizzardFields.nativePress(a,i,key,mode))original.call(i,a,key,mode);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$exactNativeCharge(ManasSkillInstance i,LivingEntity a,int ticks,int mode,Operation<Boolean> original){
        return ScopedBlizzardFields.nativeHold(a,i,ticks,mode)&&original.call(i,a,ticks,mode);
    }
    @WrapMethod(method="onRelease")
    private void aci$ownedNativeRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> original){
        if(ScopedBlizzardFields.nativeRelease(a,i,ticks,key,mode))original.call(i,a,ticks,key,mode);
    }
}
