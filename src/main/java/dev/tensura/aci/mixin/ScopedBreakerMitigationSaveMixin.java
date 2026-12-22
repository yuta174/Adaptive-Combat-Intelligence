package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedBreakerMitigation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.objectweb.asm.Opcodes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=ManasSkillInstance.class,remap=false)
abstract class ScopedBreakerMitigationSaveMixin {
    @WrapOperation(method="setToggled(Z)V",require=1,
        at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;toggled:Z"))
    private void aci$recognizeOtherToggleWriter(ManasSkillInstance i,boolean value,Operation<Void> stock){
        stock.call(i,value);
        ScopedBreakerMitigation.observeFlag(i);
    }
    @Inject(method="serialize(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;",at=@At("RETURN"),require=1)
    private void aci$onlyPersistNativeOuterState(CompoundTag input,CallbackInfoReturnable<CompoundTag> ci){
        ScopedBreakerMitigation.projectSave((ManasSkillInstance)(Object)this,ci.getReturnValue());
    }
}
