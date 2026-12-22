package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.skill.intrinsic.axolotl.AxoHakiSkill;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedSteelAxoHaki;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public interface ScopedSteelAxoHakiMixins {
    String L="Lnet/minecraft/world/entity/LivingEntity;";
    String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    String S="Lio/github/manasmods/manascore/skill/api/ManasSkill;";
    String H="onHeld("+I+L+"II)Z";
    String P="startHoldSkill("+I+"II)Z";
    String R="handleSkillRelease("+I+"IIZ)V";
    String C="Lio/github/manasmods/manascore/network/api/util/Changeable;";
    String READ=C+"get()Ljava/lang/Object;";

    @Pseudo @Mixin(targets=ScopedSteelAxoHaki.TYPE,remap=false)
    abstract class Input implements ScopedSteelAxoHaki.Woven {
        @Inject(method=H,at=@At("HEAD"),cancellable=true,require=1)
        private void aci$onlyAdmittedSteelBody(ManasSkillInstance i,LivingEntity a,int n,int mode,CallbackInfoReturnable<Boolean> ci){
            if(!ScopedSteelAxoHaki.body(a,i,n,mode))ci.setReturnValue(false);
        }
        @WrapOperation(method=H,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$stockFreeAxoCheck(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedSteelAxoHaki.noFee(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method=H,require=1,at=@At(value="INVOKE",target=
            "Lcom/github/hvnbael/trnightmare/ability/skill/intrinsic/axolotl/AxoHakiSkill;addMasteryPoint("+I+L+")V"))
        private void aci$stockAxoMastery(AxoHakiSkill s,ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedSteelAxoHaki.mastery(a,s,i,()->stock.call(s,i,a));
        }
        @WrapOperation(method=H,require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <T extends Entity> List<T> aci$nativeAxoOriginal(Level l,Class<T> cls,AABB b,Predicate<? super T> p,
                                                               Operation<List<T>> stock,ManasSkillInstance i,LivingEntity a){
            return ScopedSteelAxoHaki.roster(a,l,cls,b,()->stock.call(l,cls,b,p));
        }
        @WrapOperation(method=H,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect("+L+"Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;"+S+"I)Z"))
        private boolean aci$authenticAxoFragility(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill s,int m,
                                                   Operation<Boolean> stock){
            return ScopedSteelAxoHaki.apply(t,e,a,s,m,()->stock.call(t,e,a,s,m));
        }
    }

    @Pseudo @Mixin(targets=ScopedSteelAxoHaki.FRAGILITY,remap=false)
    abstract class Pressure {
        @WrapOperation(method="onBeingDamaged("+L+"Lnet/minecraft/world/damagesource/DamageSource;"+C+")Z",require=1,
            at=@At(value="INVOKE",target=C+"set(Ljava/lang/Object;)V"))
        private void aci$steelAxoOriginalPressure(Changeable<?> box,Object proposed,Operation<Void> stock,LivingEntity t,DamageSource d){
            ScopedSteelAxoHaki.amplify(t,d,box,proposed,()->stock.call(box,proposed));
        }
    }

    @Pseudo @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillStorage",remap=false)
    abstract class Store {
        @WrapMethod(method=P)
        private boolean aci$steelAxoStart(ManasSkillInstance i,int key,int mode,Operation<Boolean> stock){
            return ScopedSteelAxoHaki.begin(((SkillStorage)(Object)this).getOwner(),i,key,mode,()->stock.call(i,key,mode));
        }
        @WrapMethod(method=R)
        private void aci$steelAxoEnd(ManasSkillInstance i,int key,int mode,boolean interrupt,Operation<Void> stock){
            ScopedSteelAxoHaki.beginRelease(((SkillStorage)(Object)this).getOwner(),i,key,mode,interrupt,()->stock.call(i,key,mode,interrupt));
        }
        @WrapOperation(method=P,require=1,at=@At(value="INVOKE",target=READ))
        private Object aci$steelAxoStartSelection(Changeable<?> box,Operation<Object> stock,ManasSkillInstance i){
            return ScopedSteelAxoHaki.selected(((SkillStorage)(Object)this).getOwner(),i,stock.call(box),true);
        }
        @WrapOperation(method=R,require=1,at=@At(value="INVOKE",target=READ,ordinal=0))
        private Object aci$steelAxoReleaseSelection(Changeable<?> box,Operation<Object> stock,ManasSkillInstance i){
            return ScopedSteelAxoHaki.selected(((SkillStorage)(Object)this).getOwner(),i,stock.call(box),false);
        }
        @WrapOperation(method=R,require=1,at=@At(value="INVOKE",target=READ,ordinal=1))
        private Object aci$steelAxoReleaseDuration(Changeable<?> box,Operation<Object> stock){
            return ScopedSteelAxoHaki.releaseAge(((SkillStorage)(Object)this).getOwner(),stock.call(box));
        }
        @WrapOperation(method=P,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill("+L+S+"II)V"))
        private void aci$ownSteelAxoRecord(LivingEntity a,ManasSkill s,int mode,int key,Operation<Void> stock){
            ScopedSteelAxoHaki.enroll(a,s,mode,key,()->stock.call(a,s,mode,key));
        }
    }
}
