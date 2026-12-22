package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ArcaneSenseToggles;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class ScopedNightmareSenseMixins {
    @Pseudo @Mixin(targets={ArcaneSenseToggles.NIGHT_INVESTIGATOR,ArcaneSenseToggles.NIGHT_FAUST},remap=false)
    abstract static class Direct implements ArcaneSenseToggles.NightmareSenseWoven {
        @WrapOperation(method="onToggleOn",require=4,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$nativeSense(AttributeInstance dest,AttributeModifier mod,Operation<Void> stock,
                                     ManasSkillInstance i,LivingEntity actor){
            if(!ArcaneSenseToggles.directNightSense(i,actor,dest,mod))stock.call(dest,mod);
        }
    }
    @Pseudo @Mixin(targets={ArcaneSenseToggles.NIGHT_FAUST,ArcaneSenseToggles.NIGHT_NYARLA},remap=false)
    abstract static class ProviderTick implements ArcaneSenseToggles.NightmareSenseWoven {
        @Inject(method="onTick",at=@At("HEAD"),require=1)
        private void aci$exactLease(ManasSkillInstance i,LivingEntity actor,CallbackInfo ci){
            ArcaneSenseToggles.nightSkillTick(i,actor);
        }
    }
    private ScopedNightmareSenseMixins(){}
}
