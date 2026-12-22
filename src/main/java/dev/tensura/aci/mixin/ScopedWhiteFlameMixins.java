package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedWhiteFlame;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.entity.template.TensuraTamableEntity;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public final class ScopedWhiteFlameMixins {
    @Pseudo @Mixin(targets=ScopedWhiteFlame.TYPE,remap=false)
    static abstract class Provider implements ScopedWhiteFlame.Woven {
        @WrapMethod(method="onPressed")
        private void aci$whitePress(ManasSkillInstance i,LivingEntity a,int k,int m,Operation<Void> stock){
            if(ScopedWhiteFlame.enter(a,i,k,m))stock.call(i,a,k,m);
        }
        @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$whitePayment(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedWhiteFlame.pay(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$whiteTag(ManasSkillInstance i,Operation<CompoundTag> stock,
                ManasSkillInstance actual,LivingEntity a,int k,int m){
            return ScopedWhiteFlame.state(a,i,()->stock.call(i));
        }
        @WrapOperation(method="applyWhiteCoating",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private boolean aci$whiteCarrier(LivingEntity a,MobEffectInstance e,Operation<Boolean> stock){
            return ScopedWhiteFlame.addCoat(a,e,()->stock.call(a,e));
        }
        @WrapOperation(method="applyWhiteCoating",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$whiteCoating(AttributeInstance h,AttributeModifier m,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity a){
            ScopedWhiteFlame.addAttack(a,h,m,()->stock.call(h,m));
        }
        @WrapOperation(method="removeWhiteCoating",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
        private boolean aci$whiteRemove(LivingEntity a,Holder<MobEffect> x,Operation<Boolean> stock){
            return ScopedWhiteFlame.removeCoat(a,x,()->stock.call(a,x));
        }
        @WrapOperation(method="removeWhiteCoating",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$whiteNoBroadRemove(AttributeInstance h,ResourceLocation id,Operation<Boolean> stock,LivingEntity a){
            return ScopedWhiteFlame.removeAttack(a,()->stock.call(h,id));
        }
        @WrapOperation(method="onForgetSkill",require=1,at=@At(value="INVOKE",target=
            "Lcom/github/hvnbael/trnightmare/ability/skill/unique/FreezingFlameSkill;removeWhiteCoating(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$whiteExactForget(@org.spongepowered.asm.mixin.injection.Coerce Object provider,LivingEntity a,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity actor){
            ScopedWhiteFlame.forgotten(a,i,()->stock.call(provider,a));
        }
        @WrapMethod(method="onTouchEntity")
        private boolean aci$whiteTouch(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,
                 Changeable<Float> damage,Operation<Boolean> stock){
            return ScopedWhiteFlame.touch(i,a,t,d,()->stock.call(i,a,t,d,damage));
        }
        @WrapOperation(method="onTouchEntity",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
        private CompoundTag aci$whiteTouchTag(ManasSkillInstance i,Operation<CompoundTag> stock,
                ManasSkillInstance actual,LivingEntity a,LivingEntity t,DamageSource d,Changeable<Float> damage){
            return ScopedWhiteFlame.touchTag(i,a,()->stock.call(i));
        }
        @WrapOperation(method="onTouchEntity",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
        private boolean aci$whiteNativeBurn(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill skill,int m,Operation<Boolean> stock){
            return ScopedWhiteFlame.burn(t,e,a,skill,m,()->stock.call(t,e,a,skill,m));
        }
        @WrapOperation(method="onTouchEntity",require=1,at=@At(value="INVOKE",target=
            "Lcom/github/hvnbael/trnightmare/ability/flame/ParadoxFlameHelper;markFreezingBurnApplied(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$whiteNativeImmunity(LivingEntity t,Operation<Void> stock){
            ScopedWhiteFlame.mark(t,()->stock.call(t));
        }
        @WrapOperation(method="onTouchEntity",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;setRemainingFireTicks(I)V"))
        private void aci$whiteFire(LivingEntity t,int n,Operation<Void> stock){if(ScopedWhiteFlame.contactFire(t,n))stock.call(t,n);}
        @WrapOperation(method="onTouchEntity",require=1,at=@At(value="INVOKE",target=
            "Lcom/github/hvnbael/trnightmare/ability/flame/ParadoxFlameHelper;applyParadoxOnHit(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$whiteNoFallback(LivingEntity t,LivingEntity a,Operation<Void> stock){
            if(ScopedWhiteFlame.fallback(t,a))stock.call(t,a);
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.effect.FreezingBurnEffect",remap=false)
    static abstract class Burn {
        @WrapMethod(method="applyEffectTick")
        private boolean aci$whiteExactCarrier(LivingEntity t,int amp,Operation<Boolean> stock){
            return ScopedWhiteFlame.burnBody(t,()->stock.call(t,amp));
        }
        @WrapOperation(method="onEffectStarted",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;setRemainingFireTicks(I)V"))
        private void aci$whiteStartFire(LivingEntity t,int n,Operation<Void> stock){if(ScopedWhiteFlame.startFire(t,n))stock.call(t,n);}
        @WrapOperation(method="applyEffectTick",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;setRemainingFireTicks(I)V"))
        private void aci$whiteTickFire(LivingEntity t,int n,Operation<Void> stock){if(ScopedWhiteFlame.pulseFire(t,n))stock.call(t,n);}
        @WrapOperation(method="applyEffectTick",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private boolean aci$whiteChildFrost(LivingEntity t,MobEffectInstance e,Operation<Boolean> stock){
            return ScopedWhiteFlame.childFrost(t,e,()->stock.call(t,e));
        }
        @WrapOperation(method="applyEffectTick",require=2,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtSplitElemental(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FF)Z"))
        private boolean aci$whiteBothSplits(Entity t,DamageSource d,float split,float raw,Operation<Boolean> stock){
            return ScopedWhiteFlame.split(t,d,split,raw,()->stock.call(t,d,split,raw));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.event.FreezingFlameHandler",remap=false)
    static abstract class Added {
        @WrapOperation(method="onEffectAdded",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;setRemainingFireTicks(I)V"))
        private static void aci$whiteExactAdded(LivingEntity t,int n,Operation<Void> stock,MobEffectEvent.Added e){
            if(ScopedWhiteFlame.addedFire(t,e.getEffectInstance(),n))stock.call(t,n);
        }
    }
    @Mixin(value=TensuraTamableEntity.class,remap=false)
    static abstract class Melee {
        @Inject(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",at=@At("HEAD"),require=1)
        private void aci$whiteResolveBeforeAttack(Entity t,float raw,CallbackInfoReturnable<Boolean> cb){
            ScopedWhiteFlame.beforeMelee((Mob)(Object)this,t);
        }
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$whitePhysicalMelee(Entity t,DamageSource d,float raw,Operation<Boolean> stock){
            return ScopedWhiteFlame.melee((Mob)(Object)this,t,d,raw,()->stock.call(t,d,raw));
        }
    }
    @Mixin(value=TensuraDamageHelper.class,remap=false)
    static abstract class Split {
        @WrapMethod(method="hurtSplit(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z")
        private static boolean aci$whiteOwnedSplit(Entity t,DamageSource a,float ratio,DamageSource b,float raw,Operation<Boolean> stock){
            return ScopedWhiteFlame.nativeSplit(t,a,b,()->stock.call(t,a,ratio,b,raw));
        }
        @WrapOperation(method="hurtSplitElemental",require=3,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/damage/TensuraDamageHelper;copy(Lnet/minecraft/world/damagesource/DamageSource;)Lnet/minecraft/world/damagesource/DamageSource;"))
        private static DamageSource aci$whiteAuthenticCopy(DamageSource d,Operation<DamageSource> stock){
            return ScopedWhiteFlame.copy(d,()->stock.call(d));
        }
        @WrapOperation(method="hurtSplit",require=3,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private static boolean aci$whiteScopedPart(Entity t,DamageSource d,float raw,Operation<Boolean> stock){
            return ScopedWhiteFlame.part(t,d,raw,()->stock.call(t,d,raw));
        }
        @WrapOperation(method="hurtSplit",require=2,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I"))
        private static void aci$whiteStockFrames(Entity t,int n,Operation<Void> stock){
            if(ScopedWhiteFlame.iframes(t,n))stock.call(t,n);
        }
    }
    private ScopedWhiteFlameMixins(){}
}
