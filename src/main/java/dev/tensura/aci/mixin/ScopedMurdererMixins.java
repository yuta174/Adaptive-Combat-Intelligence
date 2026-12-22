package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedStarvedCorrosion;
import dev.tensura.aci.ScopedMurderer;
import dev.tensura.aci.ScopedMysticHarden;
import dev.tensura.aci.ScopedMysticConstantHealth;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.effect.ability.PresenceConcealmentEffect;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public final class ScopedMurdererMixins {
    @Mixin(targets=ScopedMurderer.TYPE,remap=false)
    abstract static class Skill implements ScopedMurderer.Bound {
        @Inject(method="onPressed",at=@At("HEAD"),require=1)
        private void aci$originalMurdererPress(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo ci){
            ScopedMurderer.nativePress(a,i,key,mode);
        }
        @Inject(method="onHeld",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$originalMurdererHold(ManasSkillInstance i,LivingEntity a,int ticks,int mode,CallbackInfoReturnable<Boolean> ci){
            if(!ScopedMurderer.permitHeld(a,i,ticks,mode))ci.setReturnValue(false);
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$nativeMurdererCost(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedMurderer.charge(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private boolean aci$nativeMurdererEffect(LivingEntity a,MobEffectInstance e,Operation<Boolean> stock){
            return ScopedMurderer.install(a,e,()->stock.call(a,e));
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Store {
        @WrapMethod(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z")
        private boolean aci$originalMurdererStore(ManasSkillInstance i,int key,int mode,Operation<Boolean> stock){
            return ScopedMurderer.nativeStore(((SkillStorage)(Object)this).getOwner(),i,key,mode,()->stock.call(i,key,mode));
        }
        @WrapOperation(method="lambda$handleSkillHeldTick$6",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkill;removeAttributeModifiers(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;I)V"))
        private static void aci$originalMurdererCleanup(ManasSkill skill,ManasSkillInstance i,LivingEntity a,int mode,Operation<Void> stock,
                                                       TickingSkill held,LivingEntity owner,SkillStorage book,ManasSkillInstance exact){
            ScopedMysticConstantHealth.nativeCleanup(held,a,()->ScopedMysticHarden.nativeCleanup(held,a,
                ()->ScopedMurderer.cleanHeld(held,a,()->ScopedStarvedCorrosion.cleanHeld(held,a,()->stock.call(skill,i,a,mode)))));
        }
        @WrapOperation(method="lambda$removeTickingSkill$9",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkill;removeAttributeModifiers(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;I)V"))
        private static void aci$originalMurdererRemove(ManasSkill skill,ManasSkillInstance i,LivingEntity a,int mode,Operation<Void> stock,
                                                      TickingSkill held,LivingEntity owner,ManasSkillInstance exact){
            ScopedMysticConstantHealth.nativeCleanup(held,a,()->ScopedMysticHarden.nativeCleanup(held,a,
                ()->ScopedMurderer.cleanHeld(held,a,()->ScopedStarvedCorrosion.cleanHeld(held,a,()->stock.call(skill,i,a,mode)))));
        }
    }
    @Mixin(value=ManasSkill.class,remap=false)
    abstract static class Attribute {
        @WrapOperation(method="addHeldAttributeModifiers",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$foreignMurdererAttribute(AttributeInstance stat,ResourceLocation id,Operation<Boolean> stock,
                                                      ManasSkillInstance i,LivingEntity a,int mode){
            return ScopedMurderer.removeBeforeAdd(a,i,mode,stat,id,()->stock.call(stat,id));
        }
        @WrapOperation(method="addHeldAttributeModifiers",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrUpdateTransientModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$nativeMurdererAttribute(AttributeInstance stat,AttributeModifier m,Operation<Void> stock,
                                                  ManasSkillInstance i,LivingEntity a,int mode){
            ScopedMurderer.addAttribute(a,i,mode,stat,m,()->stock.call(stat,m));
        }
    }
    @Mixin(value=PresenceConcealmentEffect.class,remap=false)
    abstract static class Pulse {
        @WrapMethod(method="applyEffectTick(Lnet/minecraft/world/entity/LivingEntity;I)Z")
        private boolean aci$ownedMurdererPulse(LivingEntity a,int amp,Operation<Boolean> stock){
            return ScopedMurderer.tickEffect(a,amp,()->stock.call(a,amp));
        }
    }
    @Mixin(MobEffectInstance.class)
    abstract static class Merge {
        @WrapMethod(method="update(Lnet/minecraft/world/effect/MobEffectInstance;)Z")
        private boolean aci$externalMurdererOverride(MobEffectInstance incoming,Operation<Boolean> stock){
            return ScopedMurderer.merging((MobEffectInstance)(Object)this,incoming,()->stock.call(incoming));
        }
    }
}
