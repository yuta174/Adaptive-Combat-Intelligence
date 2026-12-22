package dev.tensura.aci.mixin;

import dev.tensura.aci.ArcaneSenseToggles;
import io.github.manasmods.tensura.util.AttributeHelper;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=AttributeHelper.class,remap=false)
public abstract class ArcaneSenseForeignMixin {
    @Inject(method="addPermanentAttribute(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;DLnet/minecraft/world/entity/ai/attributes/AttributeModifier$Operation;)V",at=@At("HEAD"))
    private static void aci$beforeReplacement(LivingEntity e,Holder<Attribute> attr,ResourceLocation id,double n,AttributeModifier.Operation op,CallbackInfo ci){
        ArcaneSenseToggles.foreign(e,id);
    }
    @Inject(method="removeAttribute(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;)V",at=@At("HEAD"))
    private static void aci$beforeRemoval(LivingEntity e,Holder<Attribute> attr,ResourceLocation id,CallbackInfo ci){
        ArcaneSenseToggles.foreign(e,id);
    }

    @Inject(method="addPermanentAttributeIfHigher(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;DLnet/minecraft/world/entity/ai/attributes/AttributeModifier$Operation;)Z",at=@At("HEAD"))
    private static void aci$beforeOtherSenseAdd(LivingEntity e,Holder<Attribute> attr,ResourceLocation id,double n,AttributeModifier.Operation op,CallbackInfoReturnable<Boolean> cir){
        ArcaneSenseToggles.foreign(e,id);
    }
    @Inject(method="removeAttributeIfCorrect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;D)Z",at=@At("HEAD"))
    private static void aci$beforeOtherSenseRemove(LivingEntity e,Holder<Attribute> attr,ResourceLocation id,double n,CallbackInfoReturnable<Boolean> cir){
        ArcaneSenseToggles.foreign(e,id);
    }
}
