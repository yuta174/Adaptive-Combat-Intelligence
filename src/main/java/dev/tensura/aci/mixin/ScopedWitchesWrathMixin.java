package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedWitchesWrath;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedWitchesWrath.SKILL,remap=false)
abstract class ScopedWitchesWrathMixin {
    @WrapMethod(method="onBeingDamaged")
    private boolean aci$nativeFirstProc(ManasSkillInstance i,LivingEntity a,DamageSource source,float amount,Operation<Boolean> nativeProc){
        return ScopedWitchesWrath.incoming(i,a,source,amount,()->nativeProc.call(i,a,source,amount));
    }
    @WrapOperation(method="addCurseStack",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$ownFreshCurse(LivingEntity target,MobEffectInstance mark,Operation<Boolean> nativeAdd,
            LivingEntity author,LivingEntity original,int stacks,boolean mastered){
        return ScopedWitchesWrath.mark(target,mark,author,()->nativeAdd.call(target,mark));
    }
    @WrapMethod(method="useWitchsWrath")
    private void aci$scopedNativeWrathBody(ManasSkillInstance i,LivingEntity caster,Operation<Void> stock){
        ScopedWitchesWrath.nativeWrath(i,caster,()->stock.call(i,caster));
    }
    @WrapOperation(method="useWitchsWrath",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$observedStockRay(LivingEntity caster,double range,boolean include,boolean allies,Operation<LivingEntity> stock){
        return ScopedWitchesWrath.ray(caster,stock.call(caster,range,include,allies));
    }
    @WrapOperation(method="useWitchsWrath",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean aci$consumeExactMark(LivingEntity target,Holder<MobEffect> effect,Operation<Boolean> stock){
        return ScopedWitchesWrath.consume(target,effect,()->stock.call(target,effect));
    }
    @WrapOperation(method="useWitchsWrath",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$oneCorrosion(LivingEntity target,DamageSource source,float amount,Operation<Boolean> stock){
        return ScopedWitchesWrath.corrosion(target,source,amount,()->stock.call(target,source,amount));
    }
    @WrapOperation(method="useWitchsWrath",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;directSpiritualHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;F)Z"))
    private boolean aci$oneSpiritual(LivingEntity target,Entity actor,float amount,Operation<Boolean> stock){
        return ScopedWitchesWrath.spiritual(target,actor,amount,()->stock.call(target,actor,amount));
    }
    @WrapOperation(method="useWitchsWrath",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$earnedWrathMastery(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        ScopedWitchesWrath.nativeMastery(i,a,()->stock.call(i,a));
    }
}
