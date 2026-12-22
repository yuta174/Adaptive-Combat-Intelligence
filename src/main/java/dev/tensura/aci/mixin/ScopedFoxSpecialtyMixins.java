package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedFoxSpecialties;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.Skill;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

final class ScopedFoxSpecialtyMixins {
    private static final String PICK="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;";
    private static final String CLEANSE="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;removePredicateEffect(Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Predicate;D)Z";
    private static final String COOLDOWN="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V";
    private static final String PRESS="Lio/github/manasmods/tensura/ability/skill/Skill;onPressed(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;II)V";
    @Pseudo @Mixin(targets=ScopedFoxSpecialties.BEEL,remap=false)
    abstract static class Parent implements ScopedFoxSpecialties.IsolationWoven {
        @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
        private void aci$enter(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo cb){
            if(!ScopedFoxSpecialties.enterIsolation(i,a,key,mode))cb.cancel();
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lcom/foxablazeultimate/ability/skill/beelzebub/BeelzebubSkill;applyCooldownMultiplier(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;II)V"))
        private void aci$cooldown(ManasSkillInstance p,LivingEntity a,int mode,int cd,Operation<Void> stock){
            if(ScopedFoxSpecialties.parentCooldown(p,a,mode,cd))stock.call(p,a,mode,cd);
        }
    }
    @Pseudo @Mixin(targets=ScopedFoxSpecialties.DELEGATE,remap=false)
    abstract static class Delegate {
        @WrapOperation(method="delegateOnPressed",require=1,at=@At(value="INVOKE",target=PRESS))
        private static void aci$realChild(Skill skill,ManasSkillInstance actual,LivingEntity a,int key,int mode,Operation<Void> stock,
                                         ManasSkillInstance parent,String childTag){
            ScopedFoxSpecialties.delegateChild(parent,childTag,skill,actual,a,key,mode,()->stock.call(skill,actual,a,key,mode));
        }
    }
    @Pseudo @Mixin(targets=ScopedFoxSpecialties.CHILD,remap=false)
    abstract static class Child implements ScopedFoxSpecialties.ChildWoven {
        @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
        private void aci$child(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo cb){
            if(!ScopedFoxSpecialties.enterChild(i,a,key,mode))cb.cancel();
        }
        @Inject(method="onPressed",require=1,at=@At(value="INVOKE_ASSIGN",target=PICK,ordinal=0),cancellable=true)
        private void aci$noRecipient(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo cb,@Local(index=9) LivingEntity recipient){
            if(!ScopedFoxSpecialties.capturePick(i,a,recipient))cb.cancel();
        }
        @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target=CLEANSE))
        private boolean aci$selectedEffect(LivingEntity recipient,Predicate<Holder<MobEffect>> filter,double cost,Operation<Boolean> stock,
                                         ManasSkillInstance i,LivingEntity actor){
            return ScopedFoxSpecialties.cleanse(i,actor,recipient,filter,cost,p->stock.call(recipient,p,cost));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=COOLDOWN,ordinal=0))
        private void aci$childCooldown(ManasSkillInstance child,int value,int mode,Operation<Void> stock,ManasSkillInstance i,LivingEntity actor){
            if(ScopedFoxSpecialties.childCooldown(child,actor,value,mode))stock.call(child,value,mode);
        }
    }
    @Pseudo @Mixin(targets=ScopedFoxSpecialties.SAMAEL,remap=false)
    abstract static class Samael implements ScopedFoxSpecialties.AnalysisWoven {
        @WrapMethod(method="onPressed")
        private void aci$start(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedFoxSpecialties.pressAnalysis(a,i,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapMethod(method="onHeld")
        private boolean aci$held(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
            return ScopedFoxSpecialties.nativeHeld(a,i,tick,mode,()->stock.call(i,a,tick,mode));
        }
        @Inject(method="onRelease",at=@At("HEAD"),cancellable=true)
        private void aci$release(ManasSkillInstance i,LivingEntity a,int tick,int key,int mode,CallbackInfo cb){
            if(!ScopedFoxSpecialties.mayRelease(a,i,key,mode))cb.cancel();
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lcom/foxablazeultimate/ability/skill/samael/SamaelSkill;aimedTarget(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/entity/LivingEntity;"))
        private LivingEntity aci$original(LivingEntity a,Operation<LivingEntity> stock){
            return ScopedFoxSpecialties.analysisPick(a,()->stock.call(a));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
        private boolean aci$debit(LivingEntity a,double ap,double mp,Operation<Boolean> stock){
            return ScopedFoxSpecialties.analysisPay(a,ap,mp,()->stock.call(a,ap,mp));
        }
        @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lcom/foxablazeultimate/effect/SamaelPoisonEffect;markAnalyzed(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;I)V"))
        private void aci$record(LivingEntity a,LivingEntity t,int duration,Operation<Void> stock){
            ScopedFoxSpecialties.applyAnalysis(a,t,duration,()->stock.call(a,t,duration));
        }
    }
    @Pseudo @Mixin(targets=ScopedFoxSpecialties.POISON,remap=false)
    abstract static class Poison implements ScopedFoxSpecialties.PoisonWoven {
        @WrapMethod(method="isAnalyzed")
        private static boolean aci$localLease(LivingEntity t,UUID source,Operation<Boolean> stock){
            return ScopedFoxSpecialties.readAnalysis(t,source,()->stock.call(t,source));
        }
    }
}
