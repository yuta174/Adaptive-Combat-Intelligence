package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedBattlewillHolds;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets={ScopedBattlewillHolds.PKG+"ViolentBreakArt"},remap=false)
public abstract class ScopedBattlewillBreakMixin {
    @Inject(method="onHeld",at=@At("HEAD"),cancellable=true)
    private void aci$holdIdentity(ManasSkillInstance i,LivingEntity a,int d,int mode,CallbackInfoReturnable<Boolean> ci){
        if(!ScopedBattlewillHolds.heldIdentity(a,i,d,mode))ci.setReturnValue(false);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$heldDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedBattlewillHolds.debit(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$nativePresence(LivingEntity a,MobEffectInstance e,Operation<Boolean> stock){
        return ScopedBattlewillHolds.strengthen(a,e,()->stock.call(a,e));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;removeLevelsOfEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;I)V"))
    private void aci$cleanse(LivingEntity a,net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> type,int count,Operation<Void> original){
        ScopedBattlewillHolds.cleanse(a,type,count,()->original.call(a,type,count));
    }
}
