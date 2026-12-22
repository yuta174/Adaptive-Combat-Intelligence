package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.architectury.event.EventResult;
import dev.tensura.aci.ScopedElegyRefinement;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.Skills;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedElegyRefinementMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;",I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",C="Lio/github/manasmods/manascore/network/api/util/Changeable;",
        A="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;",S="Lio/github/manasmods/manascore/skill/api/Skills;";
    private static final String BARRIER="lambda$init$2("+S+L+D+C+")Ldev/architectury/event/EventResult;";
    @Pseudo @Mixin(targets=ScopedElegyRefinement.TYPE,remap=false)
    abstract static class Passive implements ScopedElegyRefinement.Woven {
        @WrapOperation(method="onTick("+I+L+")V",require=1,at=@At(value="INVOKE",target=A+"addTransientModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$actualNativeRefinementTemplate(AttributeInstance a,AttributeModifier mod,Operation<Void> stock,ManasSkillInstance i,LivingEntity t){
            ScopedElegyRefinement.capture(t,i,a,mod,()->stock.call(a,mod));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.handler.DamagingHandler",remap=false)
    abstract static class Barrier {
        @WrapMethod(method=BARRIER)
        private static EventResult aci$realOriginalBarrierEvent(Skills recv,LivingEntity t,DamageSource d,Changeable<Float> c,Operation<EventResult> stock){
            return ScopedElegyRefinement.reader(t,d,c,()->stock.call(recv,t,d,c));
        }
        @WrapOperation(method=BARRIER,require=1,at=@At(value="INVOKE",target=A+"getValue()D"))
        private static double aci$realNativeCapacitySample(AttributeInstance a,Operation<Double> stock,
            Skills holder,LivingEntity t,DamageSource d,Changeable<Float> c){
            return ScopedElegyRefinement.value(a,t,d,c,()->stock.call(a));
        }
        @WrapOperation(method=BARRIER,require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfMagiculeConsuming("+L+"D)D"))
        private static double aci$captureNativeBarrierPayment(LivingEntity t,double ask,Operation<Double> stock,
            Skills holder,LivingEntity foe,DamageSource d,Changeable<Float> c){
            return ScopedElegyRefinement.quote(t,ask,d,c,()->stock.call(t,ask));
        }
        @WrapOperation(method=BARRIER,require=3,at=@At(value="INVOKE",target=A+"removeModifiers()V"))
        private static void aci$preserveUnrelatedNativeBarrier(AttributeInstance a,Operation<Void> stock){
            ScopedElegyRefinement.barrierBreak(a,()->stock.call(a));
        }
        @WrapOperation(method=BARRIER,require=1,at=@At(value="INVOKE",target=C+"set(Ljava/lang/Object;)V"))
        private static void aci$genuineOriginalBarrierResult(Changeable<?> c,Object v,Operation<Void> stock){
            ScopedElegyRefinement.scalar(c,v,()->stock.call(c,v));
        }
    }
    private ScopedElegyRefinementMixins(){}
}
