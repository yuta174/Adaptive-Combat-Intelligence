package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAscensionSealer;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=ManasSkillInstance.class,remap=false)
abstract class ScopedAscensionSealerManasMixin implements ScopedAscensionSealer.ManasWoven {
    @WrapOperation(method="setToggled(Z)V",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;toggled:Z"))
    private void aci$knownFieldAssignment(ManasSkillInstance i,boolean on,Operation<Void> stock){
        ScopedAscensionSealer.nativeBit(i,on,()->stock.call(i,on));
    }
    @WrapOperation(method="serialize(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;",require=1,
        at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putBoolean(Ljava/lang/String;Z)V"))
    private void aci$neverSaveScopedSealerToggle(CompoundTag tag,String key,boolean value,Operation<Void> stock){
        stock.call(tag,key,ScopedAscensionSealer.serialized((ManasSkillInstance)(Object)this,key,value));
    }
}

