package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedHeroHakiInput;
import dev.tensura.aci.ScopedMysticHarden;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=ManasSkill.class,remap=false)
abstract class ScopedHeroHakiManasAttributeMixin implements ScopedHeroHakiInput.BoundSkill {
    @WrapOperation(method="addHeldAttributeModifiers",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
    private boolean aci$doNotReplaceForeign(AttributeInstance attr,ResourceLocation id,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity a,int mode){
        if(ScopedMysticHarden.scoped(a))return ScopedMysticHarden.attributeRemove(a,i,mode,attr,id,true,()->stock.call(attr,id));
        return ScopedHeroHakiInput.remove(a,i,mode,attr,id,true,()->stock.call(attr,id));
    }
    @WrapOperation(method="addHeldAttributeModifiers",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrUpdateTransientModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
    private void aci$captureOriginalSlow(AttributeInstance attr,AttributeModifier m,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity a,int mode){
        if(ScopedMysticHarden.scoped(a)){ScopedMysticHarden.attributeAdd(a,i,mode,attr,m,()->stock.call(attr,m));return;}
        ScopedHeroHakiInput.add(a,i,mode,attr,m,()->stock.call(attr,m));
    }
    @WrapOperation(method="removeAttributeModifiers",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
    private boolean aci$removeExactOwnedSlow(AttributeInstance attr,ResourceLocation id,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity a,int mode){
        if(ScopedMysticHarden.scoped(a))return ScopedMysticHarden.attributeRemove(a,i,mode,attr,id,false,()->stock.call(attr,id));
        if(ScopedMysticHarden.guardAttributeCleanup(a,i,id))return false;
        return ScopedHeroHakiInput.remove(a,i,mode,attr,id,false,()->stock.call(attr,id));
    }
}
