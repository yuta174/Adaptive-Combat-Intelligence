package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedNativeDominance;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.aspectual.mental.*;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value={DominateMagic.class,DemonDominateMagic.class},remap=false)
abstract class ScopedNativeDominanceInputMixin {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        ScopedNativeDominance.pressEntry(a,i,key,mode,()->original.call(i,a,key,mode));
    }
    @WrapMethod(method="onHeld")
    private boolean aci$keep(ManasSkillInstance i,LivingEntity a,int ticks,int mode,Operation<Boolean> original){
        return ScopedNativeDominance.nativeHold(a,i,ticks,mode,()->original.call(i,a,ticks,mode));
    }
    @WrapMethod(method="onRelease")
    private void aci$release(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> original){
        ScopedNativeDominance.nativeRelease(a,i,key,ticks,mode,()->original.call(i,a,ticks,key,mode));
    }
}
