package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAscensionSealer;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets=ScopedAscensionSealer.TYPE,remap=false)
abstract class ScopedAscensionSealerProviderMixin implements ScopedAscensionSealer.ProviderWoven {
    @WrapMethod(method="onToggleOn")
    private void aci$nativeOpen(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        ScopedAscensionSealer.nativeBody(a,i,true,()->stock.call(i,a));
    }
    @WrapMethod(method="onToggleOff")
    private void aci$nativeClose(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        ScopedAscensionSealer.nativeBody(a,i,false,()->stock.call(i,a));
    }
    @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
    private void aci$nativeTransientTemplate(AttributeInstance a,AttributeModifier mod,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity owner){
        ScopedAscensionSealer.nativeWrite(owner,i,a,mod,()->stock.call(a,mod));
    }
    @WrapOperation(method="onToggleOff",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
    private boolean aci$removeExactNative(AttributeInstance a,ResourceLocation id,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity owner){
        return ScopedAscensionSealer.nativeRemove(owner,i,a,id,()->stock.call(a,id));
    }
}

