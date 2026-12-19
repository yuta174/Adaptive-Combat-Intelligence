package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTimedControl;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets={ScopedTimedControl.OATH_CLASS,ScopedTimedControl.VOW_CLASS},remap=false)
abstract class ScopedTimedControlUrielMixin implements ScopedTimedControl.Hook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$enter(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo ci){
        var l=ScopedTimedControl.OATH_CLASS.equals(i.getSkill().getClass().getName())?ScopedTimedControl.OATH:ScopedTimedControl.VOW;
        if(!ScopedTimedControl.enter(a,i,key,mode,l))ci.cancel();
    }
    @WrapOperation(method="castImprison",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Ljava/lang/Class;Lnet/minecraft/world/entity/LivingEntity;DDZZZ)Lnet/minecraft/world/entity/Entity;"))
    private Entity aci$ray(Class<?> c,LivingEntity a,double r,double n,boolean x,boolean y,boolean z,Operation<Entity> original){
        return ScopedTimedControl.aimed(a,original.call(c,a,r,n,x,y,z));
    }
    @WrapOperation(method="castImprison",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;drainEnergy(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;DZLio/github/manasmods/tensura/util/EnergyHelper$DrainType;Lio/github/manasmods/tensura/util/EnergyHelper$GainType;)Z"))
    private boolean aci$pay(LivingEntity a,Entity b,double n,boolean force,EnergyHelper.DrainType type,EnergyHelper.GainType gain,
            Operation<Boolean> original,ManasSkillInstance i,LivingEntity owner){
        return ScopedTimedControl.urielDebit(a,b,n,force,type,gain,i,()->original.call(a,b,n,force,type,gain));
    }
    @WrapOperation(method="applyPrison",require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$install(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill k,int mode,Operation<Boolean> original){
        return ScopedTimedControl.apply(t,e,a,k,mode,()->original.call(t,e,a,k,mode));
    }
    @WrapOperation(method="applyPrison",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;markHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;)V"))
    private void aci$markHurt(LivingEntity t,Entity a,Operation<Void> original){ScopedTimedControl.markHurt(t,a,()->original.call(t,a));}
    @Inject(method="onTakenDamage",at=@At("HEAD"),cancellable=true)
    private void aci$noTemporaryPassive(ManasSkillInstance i,LivingEntity a,DamageSource s,Changeable<Float> v,CallbackInfoReturnable<Boolean> ci){
        if(!ScopedTimedControl.timePassOnly(a,i))ci.setReturnValue(true);
    }
}