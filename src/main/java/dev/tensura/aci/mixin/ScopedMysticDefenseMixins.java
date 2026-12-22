package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMysticDefenses;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class ScopedMysticDefenseMixins {
    @Pseudo @Mixin(targets=ScopedMysticDefenses.MAG,remap=false)
    static abstract class Body implements ScopedMysticDefenses.Magisteel {
        @WrapOperation(method="onToggleOn",require=2,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$mysticBodyNativeArmor(AttributeInstance dst,AttributeModifier m,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity a){
            ScopedMysticDefenses.arm(a,dst,m,()->stock.call(dst,m));
        }
        @WrapOperation(method="onToggleOff",require=2,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$mysticBodyExactOff(AttributeInstance dst,ResourceLocation id,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity a){
            return ScopedMysticDefenses.offArmor(a,dst,id,()->stock.call(dst,id));
        }
    }
    @Pseudo @Mixin(targets=ScopedMysticDefenses.TEN,remap=false)
    static abstract class Tenacity implements ScopedMysticDefenses.Tenacity {
        @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;)Z"))
        private boolean aci$mysticTenacitySource(LivingEntity a,MobEffectInstance e,Entity source,ManasSkill ability,Operation<Boolean> stock){
            return ScopedMysticDefenses.auraOn(a,e,source,ability,()->stock.call(a,e,source,ability));
        }
        @WrapOperation(method="onToggleOff",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
        private boolean aci$mysticTenacityExactOff(LivingEntity a,Holder<MobEffect> holder,Operation<Boolean> stock){
            return ScopedMysticDefenses.auraOff(a,holder,()->stock.call(a,holder));
        }
    }
    @Pseudo @Mixin(targets="io.github.Memoires.mysticism.effect.ability.AuraHealingEffect",remap=false)
    static abstract class Healing {
        @WrapMethod(method="applyEffectTick")
        private boolean aci$mysticTenacityBody(LivingEntity a,int amp,Operation<Boolean> stock){
            return ScopedMysticDefenses.healingBody(a,()->stock.call(a,amp));
        }
        // Both pinned native costs (HP and SHP) go through this site signature; admitted
        // Tenacity I can only reach HP. Stock mastered or unrelated holders pass unchanged.
        @WrapOperation(method="applyEffectTick",require=2,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfAuraConsuming(Lnet/minecraft/world/entity/LivingEntity;DD)D"))
        private double aci$mysticExistingAura(LivingEntity a,double cost,double floor,Operation<Double> stock){
            return ScopedMysticDefenses.pay(a,cost,floor,()->stock.call(a,cost,floor));
        }
        @WrapOperation(method="heal",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;heal(F)V"))
        private void aci$mysticAuthenticHP(LivingEntity a,float amount,Operation<Void> stock){
            ScopedMysticDefenses.heal(a,amount,()->stock.call(a,amount));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    static abstract class Health {
        @WrapMethod(method="heal(F)V")
        private void aci$mysticOneNativeHeal(float v,Operation<Void> stock){
            ScopedMysticDefenses.enterHeal((LivingEntity)(Object)this,v,()->stock.call(v));
        }
        @WrapOperation(method="heal(F)V",require=1,at=@At(value="INVOKE",target=
            "Lnet/neoforged/neoforge/event/EventHooks;onLivingHeal(Lnet/minecraft/world/entity/LivingEntity;F)F"))
        private float aci$mysticNativeHealEvent(LivingEntity a,float v,Operation<Float> stock){
            return ScopedMysticDefenses.healEvent(a,v,()->stock.call(a,v));
        }
        @WrapOperation(method="heal(F)V",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
        private void aci$mysticLateHP(LivingEntity a,float v,Operation<Void> stock){
            ScopedMysticDefenses.healCommit(a,v,()->stock.call(a,v));
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    static abstract class Schedule {
        @WrapOperation(method="tickSkills",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;onTick(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private static void aci$mysticTrueManasCadence(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedMysticDefenses.scheduled(i,a,()->stock.call(i,a));
        }
    }
    @Mixin(value=ManasSkillInstance.class,remap=false)
    static abstract class ToggleState {
        @Inject(method="setToggled",require=1,at=@At("HEAD"))
        private void aci$mysticReleaseForeign(boolean desired,CallbackInfo ci){
            ScopedMysticDefenses.setter((ManasSkillInstance)(Object)this,desired);
        }
        @Inject(method="deserialize",require=1,at=@At("HEAD"))
        private void aci$mysticForeignRestore(CompoundTag tag,CallbackInfo ci){
            ScopedMysticDefenses.foreignState((ManasSkillInstance)(Object)this);
        }
        @WrapOperation(method="serialize",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putBoolean(Ljava/lang/String;Z)V"))
        private void aci$mysticTransientToggled(CompoundTag tag,String key,boolean value,Operation<Void> stock){
            stock.call(tag,key,ScopedMysticDefenses.serialized((ManasSkillInstance)(Object)this,key,value));
        }
    }
    private ScopedMysticDefenseMixins(){}
}
