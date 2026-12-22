package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTimedControl;
import io.github.manasmods.manascore.skill.api.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets=ScopedTimedControl.SLEEP_CLASS,remap=false)
abstract class ScopedTimedControlSleepMixin implements ScopedTimedControl.Hook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$enter(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo ci){
        if(!ScopedTimedControl.enter(a,i,key,mode,ScopedTimedControl.SLEEP))ci.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$ray(LivingEntity a,double r,boolean fluids,Operation<LivingEntity> original){
        return ScopedTimedControl.aimed(a,original.call(a,r,fluids));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        if(!(i.getSkill() instanceof io.github.manasmods.tensura.ability.TensuraSkill skill))return original.call(a,i,mode);
        return ScopedTimedControl.debit(a,i,mode,skill.getAuraCost(a,i,mode),skill.getMagiculeCost(a,i,mode),()->original.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$install(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill k,int mode,Operation<Boolean> original){
        return ScopedTimedControl.apply(t,e,a,k,mode,()->original.call(t,e,a,k,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;directSpiritualHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$neverLethalFallback(LivingEntity t,Entity a,DamageSource s,float amount,Operation<Boolean> original){
        return (!(a instanceof LivingEntity caster)||ScopedTimedControl.allowLethalFallback(caster))&&original.call(t,a,s,amount);
    }
}