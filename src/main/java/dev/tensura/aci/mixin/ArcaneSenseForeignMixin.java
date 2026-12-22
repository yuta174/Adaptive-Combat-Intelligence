package dev.tensura.aci.mixin;

import dev.tensura.aci.ArcaneSenseToggles;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import io.github.manasmods.tensura.util.AttributeHelper;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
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
    @WrapOperation(method="addPermanentAttribute(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;DLnet/minecraft/world/entity/ai/attributes/AttributeModifier$Operation;)V",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"),require=1)
    private static void aci$boundedPetalsSense(AttributeInstance dest,AttributeModifier mod,Operation<Void> stock,
            LivingEntity a,Holder<Attribute> attr,ResourceLocation id,double n,AttributeModifier.Operation op){
        if(!ArcaneSenseToggles.writePetalsPresence(a,dest,id,mod))stock.call(dest,mod);
    }
    @WrapOperation(method="addPermanentAttributeIfHigher(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;DLnet/minecraft/world/entity/ai/attributes/AttributeModifier$Operation;)Z",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addPermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"),require=1)
    private static void aci$boundedPetalsSharedSense(AttributeInstance dest,AttributeModifier mod,Operation<Void> stock,
            LivingEntity a,Holder<Attribute> attr,ResourceLocation id,double n,AttributeModifier.Operation op){
        if(!ArcaneSenseToggles.writePetalsPresence(a,dest,id,mod))stock.call(dest,mod);
    }

    @WrapOperation(method="addPermanentAttributeIfHigher(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;DLnet/minecraft/world/entity/ai/attributes/AttributeModifier$Operation;)Z",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"),require=1)
    private static boolean aci$neverReplaceForeignPhaserPresence(AttributeInstance dst,ResourceLocation key,Operation<Boolean> stock,
            LivingEntity a,Holder<Attribute> attr,ResourceLocation id,double compared,AttributeModifier.Operation op){
        return ArcaneSenseToggles.phaserPresenceMayReplace(a,dst,key)&&stock.call(dst,key);
    }
    @WrapOperation(method="removeAttributeIfCorrect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;D)Z",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"),require=1)
    private static boolean aci$exactPhaserPresenceRemove(AttributeInstance dst,ResourceLocation key,Operation<Boolean> stock,
            LivingEntity a,Holder<Attribute> attr,ResourceLocation id,double expected){
        return ArcaneSenseToggles.phaserPresenceMayRemove(a,dst,key)&&stock.call(dst,key);
    }
}
