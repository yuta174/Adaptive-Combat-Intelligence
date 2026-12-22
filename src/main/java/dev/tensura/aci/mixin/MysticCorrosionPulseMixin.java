package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.MysticPulse;
import dev.tensura.aci.ScopedMysticToxins;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo @Mixin(targets=ScopedMysticToxins.CORROSION,remap=false)
abstract class MysticCorrosionPulseMixin implements ScopedMysticToxins.Scoped {
    @Unique private static final String ACI_CORROSION_CONTACT="onDamageEntity(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)V";
    @WrapMethod(method="onHeld")
    private boolean aci$held(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> original){
        return ScopedMysticToxins.held(a,i,tick,mode,()->original.call(i,a,tick,mode));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedMysticToxins.debit(a,i,mode,()->original.call(a,i,mode));
    }
    @Inject(method=ACI_CORROSION_CONTACT,at=@At("HEAD"),cancellable=true)
    private void aci$contact(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource source,CallbackInfo cb){
        if(!ScopedMysticToxins.contact(a,i,t,source))cb.cancel();
    }
    @WrapOperation(method=ACI_CORROSION_CONTACT,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;)Z"))
    private boolean aci$status(LivingEntity t,MobEffectInstance effect,Entity a,ManasSkill ability,Operation<Boolean> original){
        return ScopedMysticToxins.status(t,effect,a,ability,()->original.call(t,effect,a,ability));
    }
    @WrapOperation(method=ACI_CORROSION_CONTACT,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$damage(LivingEntity t,DamageSource s,float amount,Operation<Boolean> original){
        return ScopedMysticToxins.damage(t,s,amount,()->original.call(t,s,amount));
    }
    @Inject(method="onDamageEntity(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;Lio/github/manasmods/manascore/network/api/util/Changeable;)Z",at=@At("HEAD"),cancellable=true)
    private void aci$noStockSecondary(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource s,Changeable<Float> d,CallbackInfoReturnable<Boolean> cb){
        if(MysticPulse.blockSecondary(a,i))cb.setReturnValue(true);
    }
}
