package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedShapeForgotten;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedShapeForgotten.IMPL,remap=false)
abstract class ScopedShapeForgottenProviderMixin implements ScopedShapeForgotten.Woven {
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String C="Lio/github/manasmods/manascore/network/api/util/Changeable;";
    private static final String REACT="onTakenDamage("+M+L+D+C+")Z";
    @WrapMethod(method=REACT)
    private boolean aci$oneOriginalShapeProvider(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<?> box,Operation<Boolean> stock){
        return ScopedShapeForgotten.provider(i,d,s,box,()->stock.call(i,d,s,box));
    }
    @WrapOperation(method=REACT,require=1,at=@At(value="INVOKE",target=
        "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+M+"IF)Z"))
    private boolean aci$observeActualShiftingArmorDebit(LivingEntity d,ManasSkillInstance i,int mode,float amp,Operation<Boolean> stock){
        return ScopedShapeForgotten.pay(d,i,mode,amp,()->stock.call(d,i,mode,amp));
    }
    @WrapOperation(method=REACT,require=1,at=@At(value="INVOKE",target=L+"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$observeActualShiftingArmorInstallation(LivingEntity d,MobEffectInstance e,Operation<Boolean> stock){
        return ScopedShapeForgotten.install(d,e,()->stock.call(d,e));
    }
    @WrapOperation(method=REACT,require=1,at=@At(value="INVOKE",target=M+"isToggled()Z"))
    private boolean aci$oneRealDefensiveMoment(ManasSkillInstance i,Operation<Boolean> stock){
        return ScopedShapeForgotten.toggled(i,()->stock.call(i));
    }
    @WrapOperation(method=REACT,require=1,at=@At(value="INVOKE",target=C+"set(Ljava/lang/Object;)V"))
    private void aci$onlyNativeOriginalDamage(Changeable<?> box,Object value,Operation<Void> stock,ManasSkillInstance i,LivingEntity d,DamageSource s){
        if(ScopedShapeForgotten.scalar(i,d,s,box,value))stock.call(box,value);
    }
}

