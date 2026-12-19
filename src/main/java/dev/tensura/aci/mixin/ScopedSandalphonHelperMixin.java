package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedSandalphonDispel;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedSandalphonDispel.HELPER,remap=false)
abstract class ScopedSandalphonHelperMixin{
    @WrapMethod(method="applyDispelOnHit")
    private static void aci$observeOwnedExactMode(ManasSkillInstance i,LivingEntity a,LivingEntity t,boolean judgement,Operation<Void> nativeDispel){
        ScopedSandalphonDispel.observeNativeHelper(i,a,t,judgement,()->nativeDispel.call(i,a,t,judgement));
    }
    @WrapOperation(method={"purgeBeneficialFromTarget","purgeConfiguredEffects"},require=2,
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private static boolean aci$selectExactExistingBuff(LivingEntity t,Holder<MobEffect> effect,Operation<Boolean> remove){
        return ScopedSandalphonDispel.selectRemoval(t,effect,()->remove.call(t,effect));
    }
}
