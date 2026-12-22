package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAssaultMode;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedAssaultMode.IMPL,remap=false)
abstract class ScopedAssaultModeMixin implements ScopedAssaultMode.Woven {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String E="Lnet/minecraft/world/effect/MobEffectInstance;";
    private static final String PRESS="onPressed("+I+L+"II)V";

    @WrapMethod(method=PRESS)
    private void aci$nativeRoyalDemonPress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
        ScopedAssaultMode.body(i,a,key,mode,()->stock.call(i,a,key,mode));
    }
    @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=
        "Lcom/github/hvnbael/trnightmare/compat/tensura/SkillInstanceCompat;setCooldownForInstance("+I+"I)V"))
    private void aci$exactStockAssaultCooldown(ManasSkillInstance i,int units,Operation<Void> stock,ManasSkillInstance instance,LivingEntity a){
        ScopedAssaultMode.cooldown(i,units,a,()->stock.call(i,units));
    }
    @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=L+"addEffect("+E+")Z"))
    private boolean aci$onlyRealFreshAssaultAward(LivingEntity a,MobEffectInstance e,Operation<Boolean> stock,ManasSkillInstance i){
        return ScopedAssaultMode.award(i,a,e,()->stock.call(a,e));
    }
}
