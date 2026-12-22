package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedLawCleanse;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets=ScopedLawCleanse.CORE_CLASS,remap=false)
abstract class ScopedLawCleanseCoreMixin implements ScopedLawCleanse.CoreHook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$start(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo cb){
        if(!ScopedLawCleanse.enterBase(a,i,key,mode))cb.cancel();
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/storage/effect/EffectStorage;clearSeverance(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean aci$noSeveranceReset(LivingEntity t,Operation<Boolean> original,ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ScopedLawCleanse.special(a,i)&&original.call(t);
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/skill/unique/CookSkill;removeCookedHP(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean aci$noHealthStateReset(LivingEntity t,Operation<Boolean> original,ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ScopedLawCleanse.special(a,i)&&original.call(t);
    }
    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;removePredicateEffect(Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Predicate;)Z"))
    private boolean aci$nativeChosenDebuff(LivingEntity t,Predicate<Holder<MobEffect>> p,Operation<Boolean> original,ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ScopedLawCleanse.effect(a,i,t,p,x->original.call(t,x));
    }
}