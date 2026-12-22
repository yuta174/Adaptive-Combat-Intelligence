package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTimedControl;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets=ScopedTimedControl.PRISON_CLASS,remap=false)
abstract class ScopedTimedControlPrisonMixin implements ScopedTimedControl.Hook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$enter(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo ci){
        if(!ScopedTimedControl.enter(a,i,key,mode,ScopedTimedControl.PRISON))ci.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Ljava/lang/Class;Lnet/minecraft/world/entity/LivingEntity;DDZZZ)Lnet/minecraft/world/entity/Entity;"))
    private Entity aci$ray(Class<?> c,LivingEntity a,double r,double n,boolean x,boolean y,boolean z,Operation<Entity> original){
        return ScopedTimedControl.aimed(a,original.call(c,a,r,n,x,y,z));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$pay(LivingEntity a,double aura,double mp,Operation<Boolean> original,ManasSkillInstance i,LivingEntity owner,int key,int mode){
        return ScopedTimedControl.debit(a,i,mode,aura,mp,()->original.call(a,aura,mp));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean aci$neverCleanseForeign(LivingEntity t,Holder<MobEffect> effect,Operation<Boolean> original){
        return ScopedTimedControl.passRemove(t,effect)&&original.call(t,effect);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$install(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill k,int mode,Operation<Boolean> original){
        return ScopedTimedControl.apply(t,e,a,k,mode,()->original.call(t,e,a,k,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;markHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;)V"))
    private void aci$tagOnlyApplied(LivingEntity t,Entity a,Operation<Void> original){
        ScopedTimedControl.markHurt(t,a,()->original.call(t,a));
    }
    @Inject(method="onBeingDamaged",at=@At("HEAD"),cancellable=true)
    private void aci$noTemporaryPassiveHit(ManasSkillInstance i,LivingEntity a,DamageSource s,float v,CallbackInfoReturnable<Boolean> ci){
        if(!ScopedTimedControl.timePassOnly(a,i))ci.setReturnValue(true);
    }
    @Inject(method="onTakenDamage",at=@At("HEAD"),cancellable=true)
    private void aci$noTemporaryPassiveTaken(ManasSkillInstance i,LivingEntity a,DamageSource s,Changeable<Float> v,CallbackInfoReturnable<Boolean> ci){
        if(!ScopedTimedControl.timePassOnly(a,i))ci.setReturnValue(true);
    }
}