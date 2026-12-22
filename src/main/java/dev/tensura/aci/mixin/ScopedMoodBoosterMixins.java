package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.architectury.event.EventResult;
import dev.tensura.aci.ScopedMoodBooster;
import io.github.manasmods.manascore.attribute.api.AttributeEvents;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.template.TensuraTamableEntity;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedMoodBoosterMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String F="Lnet/neoforged/neoforge/event/entity/living/LivingIncomingDamageEvent;";
    private static final String Q="Lio/github/manasmods/manascore/network/api/util/Changeable;";

    @Pseudo @Mixin(targets=ScopedMoodBooster.TYPE,remap=false)
    static abstract class Provider implements ScopedMoodBooster.Woven {
        @WrapMethod(method="onPressed("+I+L+"II)V")
        private void aci$trueMode1(ManasSkillInstance i,LivingEntity a,int k,int m,Operation<Void> stock){
            ScopedMoodBooster.press(i,a,k,m,()->stock.call(i,a,k,m));
        }
        @WrapOperation(method="castMoodBooster("+I+L+")V",require=1,at=@At(value="INVOKE",
            target=L+"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private boolean aci$exactMoodCarrier(LivingEntity a,MobEffectInstance e,Operation<Boolean> stock,ManasSkillInstance i){
            return ScopedMoodBooster.add(a,e,i,()->stock.call(a,e));
        }
        @WrapOperation(method="castMoodBooster("+I+L+")V",require=1,at=@At(value="INVOKE",target=I+"setCoolDown(II)V"))
        private void aci$realMode1Cooldown(ManasSkillInstance i,int units,int mode,Operation<Void> stock,
                                            ManasSkillInstance same,LivingEntity a){
            ScopedMoodBooster.cooldown(i,units,mode,a,()->stock.call(i,units,mode));
        }
    }
    @Mixin(value=TensuraTamableEntity.class,remap=false)
    static abstract class Contact {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$genuineNpcParent(Entity e,DamageSource raw,float amount,Operation<Boolean> stock){
            return ScopedMoodBooster.contact((Mob)(Object)this,e,raw,amount,()->stock.call(e,raw,amount));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.manascore.attribute.neoforge.NeoForgeCommonEventInvoker",remap=false)
    static abstract class Crit {
        private static final String APPLY="applyEntityCrit("+F+")V";
        @WrapMethod(method=APPLY)
        private static void aci$ownedNativePhysicalCrit(LivingIncomingDamageEvent e,Operation<Void> stock){
            ScopedMoodBooster.crit(e,()->stock.call(e));
        }
        @WrapOperation(method=APPLY,require=1,at=@At(value="INVOKE",ordinal=0,
            target=L+"getAttributeValue(Lnet/minecraft/core/Holder;)D"))
        private static double aci$nativeMoodMagnitude(LivingEntity a,Holder<Attribute> key,Operation<Double> stock,LivingIncomingDamageEvent e){
            return ScopedMoodBooster.magnitude(a,key,e,()->stock.call(a,key));
        }
        @WrapOperation(method=APPLY,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/attribute/api/AttributeEvents$CriticalAttackChanceEvent;applyCrit("+L+
                "Lnet/minecraft/world/entity/Entity;F"+Q+Q+")Ldev/architectury/event/EventResult;"))
        private static EventResult aci$rememberOnlyOurStockMagnitude(AttributeEvents.CriticalAttackChanceEvent event,LivingEntity a,Entity t,float nativeSeed,
                    Changeable<Float> m,Changeable<Double> c,Operation<EventResult> stock,LivingIncomingDamageEvent source){
            ScopedMoodBooster.offered(source,m);
            return stock.call(event,a,t,nativeSeed,m,c);
        }
        @WrapOperation(method=APPLY,require=1,at=@At(value="INVOKE",target=F+"setAmount(F)V"))
        private static void aci$unchangedRealRoll(LivingIncomingDamageEvent e,float n,Operation<Void> stock){
            ScopedMoodBooster.amount(e,n,v->stock.call(e,(float)v));
        }
    }
    @Mixin(value=AttributeInstance.class,remap=false)
    static abstract class Sample {
        @WrapMethod(method="getValue()D")
        private double aci$hideOnlyOwnUnsampledMood(Operation<Double> stock){
            return ScopedMoodBooster.view((AttributeInstance)(Object)this,()->stock.call());
        }
    }
    private ScopedMoodBoosterMixins(){}
}
