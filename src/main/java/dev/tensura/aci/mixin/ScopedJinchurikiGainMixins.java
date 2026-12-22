package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedDeathGain;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedJinchurikiGainMixins {
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String ATTR="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;";
    private static final String ADD=ATTR+"addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V";

    @Pseudo @Mixin(targets=ScopedDeathGain.JINCHURIKI,remap=false)
    static abstract class Provider implements ScopedDeathGain.Hook {
        @WrapOperation(method="onToggleOn",require=2,at=@At(value="INVOKE",target=ADD))
        private void aci$jinGenuineGainModifiers(AttributeInstance stat,AttributeModifier mod,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity a){
            ScopedDeathGain.add(a,i,stat,mod,()->stock.call(stat,mod));
        }
        @WrapOperation(method="onToggleOff",require=2,at=@At(value="INVOKE",target=ADD))
        private void aci$jinOwnProviderOffReplacement(AttributeInstance stat,AttributeModifier mod,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity a){
            ScopedDeathGain.jinOffAdd(a,i,stat,mod,()->stock.call(stat,mod));
        }
    }
    @Mixin(value=ManasSkillInstance.class,remap=false)
    static abstract class Bit {
        @WrapOperation(method="setToggled(Z)V",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=M+"toggled:Z"))
        private void aci$jinExactBitWrite(ManasSkillInstance i,boolean value,Operation<Void> stock){
            ScopedDeathGain.jinWrite(i,value,true,()->stock.call(i,value));
        }
        @WrapOperation(method="deserialize(Lnet/minecraft/nbt/CompoundTag;)V",require=1,
            at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target=M+"toggled:Z"))
        private void aci$jinForeignBitWrite(ManasSkillInstance i,boolean value,Operation<Void> stock){
            ScopedDeathGain.jinWrite(i,value,false,()->stock.call(i,value));
        }
        @WrapOperation(method="serialize(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/nbt/CompoundTag;",require=1,
            at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putBoolean(Ljava/lang/String;Z)V"))
        private void aci$jinUnpublishedBit(CompoundTag tag,String key,boolean value,Operation<Void> stock){
            stock.call(tag,key,ScopedDeathGain.jinSaveBit((ManasSkillInstance)(Object)this,key,value));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    static abstract class Save {
        @WrapOperation(method="addAdditionalSaveData",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/ai/attributes/AttributeMap;save()Lnet/minecraft/nbt/ListTag;"))
        private ListTag aci$jinUnpublishedExactAttributes(AttributeMap attrs,Operation<ListTag> stock){
            return ScopedDeathGain.jinSaveAttrs((LivingEntity)(Object)this,stock.call(attrs));
        }
    }
    private ScopedJinchurikiGainMixins(){}
}

