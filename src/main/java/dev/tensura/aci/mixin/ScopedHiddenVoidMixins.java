package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedHiddenVoid;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public final class ScopedHiddenVoidMixins {
    @Pseudo @Mixin(targets=ScopedHiddenVoid.TYPE,remap=false)
    public abstract static class Input implements ScopedHiddenVoid.PaymentHook {
        @Inject(method="onHeld",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$firstPaidFrame(ManasSkillInstance i,LivingEntity a,int age,int mode,CallbackInfoReturnable<Boolean> cb){
            if(!ScopedHiddenVoid.enter(i,a,age,mode))cb.setReturnValue(false);
        }
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),require=1)
        private boolean aci$trackNativeConcealment(LivingEntity a,MobEffectInstance fx,Operation<Boolean> install){
            return ScopedHiddenVoid.install(a,fx,()->install.call(a,fx));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.effect.ability.PresenceConcealmentEffect",remap=false)
    public abstract static class Sweep implements ScopedHiddenVoid.SweepHook {
        @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/SubordinateHelper;presenceConcealing(Lnet/minecraft/world/entity/LivingEntity;D)V"),require=1)
        private void aci$onlyOriginalPursuer(LivingEntity a,double radius,Operation<Void> original){
            if(ScopedHiddenVoid.allowSweep(a,radius))original.call(a,radius);
        }
    }
}
