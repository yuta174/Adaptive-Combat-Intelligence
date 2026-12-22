package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedLionVessel;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=ManasSkillInstance.class,remap=false)
abstract class ScopedLionVesselSaveMixin {
    @Inject(method="serialize(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;",at=@At("RETURN"),require=1)
    private void aci$keepOnlyForeignVesselInSave(CompoundTag input,CallbackInfoReturnable<CompoundTag> ci){
        ScopedLionVessel.projectSave((ManasSkillInstance)(Object)this,ci.getReturnValue());
    }
}
