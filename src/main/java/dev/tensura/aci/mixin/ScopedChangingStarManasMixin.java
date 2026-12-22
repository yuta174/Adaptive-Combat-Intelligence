package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedChangingStar;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=ManasSkillInstance.class,remap=false)
abstract class ScopedChangingStarManasMixin {
    @WrapOperation(method="setToggled(Z)V",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;toggled:Z"))
    private void aci$observeRealToggleCommit(ManasSkillInstance skill,boolean state,Operation<Void> stock){
        stock.call(skill,state);ScopedChangingStar.flagWrite(skill);
    }
    @Inject(method="deserialize",at=@At("HEAD"),require=1)
    private void aci$externalNativeRestore(CompoundTag tag,CallbackInfo ci){
        ScopedChangingStar.restored((ManasSkillInstance)(Object)this);
    }
    @Inject(method="serialize(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;",at=@At("RETURN"),require=1)
    private void aci$privateRadiantState(CompoundTag input,CallbackInfoReturnable<CompoundTag> ci){
        ScopedChangingStar.projectSave((ManasSkillInstance)(Object)this,ci.getReturnValue());
    }
}
