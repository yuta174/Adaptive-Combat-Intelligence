package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeSelfStance;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedNativeSelfStance.BUTCHER_IMPL,remap=false)
abstract class ScopedMysticButcherMixin implements ScopedNativeSelfStance.Woven {
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"),require=1)
    private CompoundTag aci$privateNativePress(ManasSkillInstance i,Operation<CompoundTag> stock,
                                                ManasSkillInstance received,LivingEntity a,int key,int mode){
        return ScopedNativeSelfStance.nativeTag(i,a,key,mode,()->stock.call(i));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"),require=1)
    private boolean aci$oneGenuineBill(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedNativeSelfStance.debit(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"),require=3)
    private void aci$exactNativeSurge(AttributeInstance attr,AttributeModifier m,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
        ScopedNativeSelfStance.write(a,attr,m,()->stock.call(attr,m));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"),require=3)
    private boolean aci$exactNativeRelease(AttributeInstance attr,ResourceLocation id,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
        return ScopedNativeSelfStance.remove(a,attr,id,()->stock.call(attr,id));
    }
}
