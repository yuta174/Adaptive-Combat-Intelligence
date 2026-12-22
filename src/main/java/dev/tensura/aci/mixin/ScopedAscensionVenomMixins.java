package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.EntityEvent;
import dev.tensura.aci.ScopedAscensionVenom;
import dev.tensura.aci.ScopedBoundlessNeverZero;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Slice;

public final class ScopedAscensionVenomMixins {
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String E="Ldev/architectury/event/EventResult;";
    private static final String H="Ldev/architectury/event/events/common/EntityEvent$LivingHurt;";
    private static final String BODY="onBeingDamaged("+M+L+D+"F)Z";
    private static final String PROVIDER="Lcom/simplygray/tensuraaddon/skill/ToxicSkinSkill;";
    private ScopedAscensionVenomMixins(){}

    @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillStorage",remap=false)
    abstract static class EarlyWindow {
        @WrapOperation(method="lambda$init$1("+L+D+"F)"+E,require=1,
            slice=@Slice(from=@At(value="FIELD",target="Lio/github/manasmods/manascore/skill/api/EntityEvents;LIVING_ON_BEING_DAMAGED:Ldev/architectury/event/Event;")),
            at=@At(value="INVOKE",target=H+"hurt("+L+D+"F)"+E))
        private static EventResult aci$actualBeingDamagedWindow(EntityEvent.LivingHurt invoker,LivingEntity a,DamageSource source,
                float raw,Operation<EventResult> stock){
            return ScopedBoundlessNeverZero.window(a,source,raw,()->ScopedAscensionVenom.window(a,source,raw,()->stock.call(invoker,a,source,raw)));
        }
    }

    @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillRegistry",remap=false)
    abstract static class LearnedEarly {
        @WrapOperation(method="lambda$init$2("+L+D+"F)"+E,require=1,
            at=@At(value="INVOKE",target=M+"onBeingDamaged("+L+D+"F)Z"))
        private static boolean aci$actualLearner(ManasSkillInstance i,LivingEntity a,DamageSource source,float raw,
                Operation<Boolean> stock){
            return ScopedBoundlessNeverZero.learned(i,a,source,raw,()->ScopedAscensionVenom.learned(i,a,source,raw,()->stock.call(i,a,source,raw)));
        }
    }

    @Pseudo @Mixin(targets=ScopedAscensionVenom.TYPE,remap=false)
    abstract static class ToxicSkin implements ScopedAscensionVenom.ProviderWoven {
        @WrapMethod(method=BODY)
        private boolean aci$nativeToxicSkin(ManasSkillInstance i,LivingEntity a,DamageSource source,float raw,Operation<Boolean> stock){
            return ScopedAscensionVenom.provider(i,a,source,raw,()->stock.call(i,a,source,raw));
        }
        @WrapOperation(method=BODY,require=1,at=@At(value="INVOKE",target=
            L+"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private boolean aci$exactPoison(LivingEntity target,MobEffectInstance effect,Operation<Boolean> stock,
                ManasSkillInstance i,LivingEntity a,DamageSource source,float raw){
            return ScopedAscensionVenom.install(target,effect,i,a,source,raw,()->stock.call(target,effect));
        }
        @WrapOperation(method=BODY,require=1,at=@At(value="INVOKE",target=PROVIDER+"addMasteryPoint("+M+L+")V"))
        private void aci$realNativeMastery(@Coerce Object self,ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            if(ScopedAscensionVenom.mastery(i,a))stock.call(self,i,a);
        }
    }
}
