package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreIsolation;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public interface ScopedCoreIsolationMixins {
    String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;", L="Lnet/minecraft/world/entity/LivingEntity;";
    String PRESS="onPressed("+I+L+"II)V", START="startHoldSkill("+I+"II)Z";
    String CLEAN="removePredicateEffect("+L+"Ljava/util/function/Predicate;DD)Z";
    String H="Lnet/minecraft/core/Holder;", EFF="Lnet/minecraft/world/effect/MobEffectInstance;";

    @Pseudo @Mixin(targets={ScopedCoreIsolation.TYPE,ScopedCoreIsolation.HUNTER},remap=false)
    abstract class Provider implements ScopedCoreIsolation.Woven {
        @WrapMethod(method=PRESS)
        private void aci$exactSelf(ManasSkillInstance i,LivingEntity a,int key,int n,Operation<Void> stock){
            ScopedCoreIsolation.nativePress(i,a,key,n,()->stock.call(i,a,key,n));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",ordinal=0,target=
            "Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity("+L+"DZ)"+L))
        private LivingEntity aci$stockEmptyRay(LivingEntity a,double d,boolean b,Operation<LivingEntity> stock){
            return ScopedCoreIsolation.ray(a,d,b,()->stock.call(a,d,b));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",ordinal=1,target=
            "Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;removePredicateEffect("+L+"Ljava/util/function/Predicate;D)Z"))
        private boolean aci$onlyTheFrogsNativePoison(LivingEntity a,Predicate<Holder<MobEffect>> p,double price,Operation<Boolean> stock){
            return ScopedCoreIsolation.helper(a,price,p,q->stock.call(a,q,price));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=I+"setCoolDown(II)V"))
        private void aci$trueNativeCooldown(ManasSkillInstance i,int value,int mode,Operation<Void> stock){
            ScopedCoreIsolation.cooldown(i,value,mode,()->stock.call(i,value,mode));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillStorage",remap=false)
    abstract class Store {
        @WrapMethod(method=START)
        private boolean aci$start(ManasSkillInstance i,int key,int m,Operation<Boolean> stock){
            return ScopedCoreIsolation.store(i,((SkillStorage)(Object)this).getOwner(),key,m,()->stock.call(i,key,m));
        }
        @WrapOperation(method=START,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;"))
        private Object aci$afterActualActivationEvent(Changeable<?> c,Operation<Object> stock,ManasSkillInstance requested){
            return ScopedCoreIsolation.chosen(requested,((SkillStorage)(Object)this).getOwner(),stock.call(c));
        }
    }
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.effect.template.TensuraMobEffect",remap=false)
    abstract class NativeAilment {
        @WrapOperation(method=CLEAN,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+"DD)Z"))
        private static boolean aci$feeOfExactCarrier(LivingEntity a,double ap,double mp,Operation<Boolean> stock){
            return ScopedCoreIsolation.debit(a,ap,mp,()->stock.call(a,ap,mp));
        }
        @WrapOperation(method=CLEAN,require=1,at=@At(value="INVOKE",target=L+"removeEffect("+H+")Z"))
        private static boolean aci$providerRemovalOfExactCarrier(LivingEntity a,Holder<MobEffect> h,Operation<Boolean> stock){
            return ScopedCoreIsolation.callRemove(a,h,()->stock.call(a,h));
        }
    }
    @Mixin(LivingEntity.class)
    abstract class LateRemoval {
        @WrapMethod(method="removeEffect("+H+")Z")
        private boolean aci$oneOriginalRemoval(Holder<MobEffect> h,Operation<Boolean> stock){
            return ScopedCoreIsolation.removalEntry((LivingEntity)(Object)this,h,()->stock.call(h));
        }
        @WrapOperation(method="removeEffect("+H+")Z",require=1,at=@At(value="INVOKE",target=L+"removeEffectNoUpdate("+H+")"+EFF))
        private MobEffectInstance aci$afterNativeRemovalVeto(LivingEntity a,Holder<MobEffect> h,Operation<MobEffectInstance> stock){
            return ScopedCoreIsolation.removalCommit(a,h,()->stock.call(a,h));
        }
    }
}

