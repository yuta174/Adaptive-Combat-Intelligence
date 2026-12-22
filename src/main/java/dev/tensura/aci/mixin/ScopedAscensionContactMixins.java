package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.architectury.event.EventResult;
import dev.tensura.aci.ScopedAscensionContact;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.manascore.skill.api.Skills;
import io.github.manasmods.tensura.entity.template.TensuraTamableEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Slice;

public final class ScopedAscensionContactMixins {
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String C="Lio/github/manasmods/manascore/network/api/util/Changeable;";
    private static final String SKILLS="Lio/github/manasmods/manascore/skill/api/Skills;";
    private static final String CALC="Lio/github/manasmods/manascore/skill/api/SkillEvents$SkillDamageCalculationEvent;";
    private static final String E="Ldev/architectury/event/EventResult;";
    private static final String TOUCH="onTouchEntity("+M+L+L+D+C+")Z";
    private static final String PROVIDER="Lcom/simplygray/tensuraaddon/skill/SharpenedClawsSkill;";
    private ScopedAscensionContactMixins(){}

    @Mixin(value=TensuraTamableEntity.class,remap=false)
    abstract static class Contact {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",require=1,
            at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt("+D+"F)Z"))
        private boolean aci$actualCoreMobContact(Entity target,DamageSource raw,float amount,Operation<Boolean> stock){
            return ScopedAscensionContact.contact((Mob)(Object)this,target,raw,amount,()->stock.call(target,raw,amount));
        }
    }

    @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillStorage",remap=false)
    abstract static class NativePost {
        @WrapOperation(method="lambda$init$2("+L+D+C+")"+E,require=1,
            slice=@Slice(from=@At(value="FIELD",target="Lio/github/manasmods/manascore/skill/api/SkillEvents;SKILL_DAMAGE_POST_CALCULATION:Ldev/architectury/event/Event;")),
            at=@At(value="INVOKE",target=CALC+"calculate("+SKILLS+L+D+C+")"+E))
        private static EventResult aci$actualPostDamageBox(SkillEvents.SkillDamageCalculationEvent invoker,Skills receiver,
                LivingEntity target,DamageSource raw,Changeable<Float> box,Operation<EventResult> stock){
            return ScopedAscensionContact.post(receiver,target,raw,box,()->stock.call(invoker,receiver,target,raw,box));
        }
    }

    @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillRegistry",remap=false)
    abstract static class LearnedTouch {
        @WrapOperation(method="lambda$init$4("+SKILLS+L+D+C+")"+E,require=1,
            at=@At(value="INVOKE",target=M+"onTouchEntity("+L+L+D+C+")Z"))
        private static boolean aci$actualLearnedProvider(ManasSkillInstance i,LivingEntity a,LivingEntity d,DamageSource raw,
                Changeable<Float> box,Operation<Boolean> stock){
            return ScopedAscensionContact.learned(i,a,d,raw,box,()->stock.call(i,a,d,raw,box));
        }
    }

    @Pseudo @Mixin(targets=ScopedAscensionContact.CLAWS,remap=false)
    abstract static class Claws implements ScopedAscensionContact.ProviderWoven {
        @WrapMethod(method=TOUCH)
        private boolean aci$realClawsTouch(ManasSkillInstance i,LivingEntity a,LivingEntity d,DamageSource raw,
                Changeable<Float> box,Operation<Boolean> stock){
            return ScopedAscensionContact.provider(i,a,d,raw,box,()->stock.call(i,a,d,raw,box));
        }
        @WrapOperation(method=TOUCH,require=1,at=@At(value="INVOKE",target=C+"set(Ljava/lang/Object;)V"))
        private void aci$onlyOriginalNativeRawClaws(Changeable<?> box,Object result,Operation<Void> stock,
                ManasSkillInstance i,LivingEntity a,LivingEntity d,DamageSource raw){
            if(ScopedAscensionContact.scalar(i,a,d,raw,box,result))stock.call(box,result);
        }
        @WrapOperation(method=TOUCH,require=1,at=@At(value="INVOKE",target=PROVIDER+"addMasteryPoint("+M+L+")V"))
        private void aci$nativeMasteryOnlyAfterRealAdoption(@Coerce Object self,ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            if(ScopedAscensionContact.mastery(i,a))stock.call(self,i,a);
        }
    }
}
