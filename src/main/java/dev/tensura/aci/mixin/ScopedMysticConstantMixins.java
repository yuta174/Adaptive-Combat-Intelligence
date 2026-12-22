package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedMysticConstantHealth;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.effect.template.DamageAction;
import io.github.manasmods.tensura.event.TensuraEntityEvents;
import io.github.manasmods.tensura.storage.ep.IExistence;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public final class ScopedMysticConstantMixins {
    private static final String E="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String COST="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+E+I+"I)Z";
    private static final String VALUES="(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;)Lio/github/Memoires/mysticism/util/effect/EffectValuesData;";
    private static final String RESTORE="onPostBeingDamaged(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V";

    @Pseudo @Mixin(targets=ScopedMysticConstantHealth.IMPL,remap=false)
    static abstract class Provider implements ScopedMysticConstantHealth.Woven {
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=COST))
        private boolean aci$mysticConstantInitialMP(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> op){
            return ScopedMysticConstantHealth.debit(a,i,mode,false,()->op.call(a,i,mode));
        }
        @WrapOperation(method="onHeld",require=2,at=@At(value="INVOKE",target=COST))
        private boolean aci$mysticConstantTimingMP(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> op){
            return ScopedMysticConstantHealth.debit(a,i,mode,true,()->op.call(a,i,mode));
        }
        @WrapOperation(method="onPressed",require=3,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect("+E+"Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
        private boolean aci$mysticConstantSourcedCarrier(LivingEntity a,MobEffectInstance e,Entity owner,ManasSkill k,int m,Operation<Boolean> op){
            return ScopedMysticConstantHealth.install(a,e,owner,k,m,()->op.call(a,e,owner,k,m));
        }
        @WrapOperation(method="onPressed",require=3,at=@At(value="INVOKE",target=
            "Lio/github/Memoires/mysticism/util/effect/EffectValues;set("+E+"Lnet/minecraft/core/Holder;Ljava/lang/String;Ljava/lang/Object;)V"))
        private void aci$mysticConstantStockSnapshot(LivingEntity a,Holder<MobEffect> h,String k,Object v,Operation<Void> op){
            ScopedMysticConstantHealth.baseline(a,h,k,v,()->op.call(a,h,k,v));
        }
        @WrapMethod(method="onHeld")
        private boolean aci$mysticConstantNativeHold(ManasSkillInstance i,LivingEntity a,int age,int mode,Operation<Boolean> op){
            return ScopedMysticConstantHealth.heldBody(a,i,age,mode,()->op.call(i,a,age,mode));
        }
        @WrapMethod(method="onRelease")
        private void aci$mysticConstantNativeRelease(ManasSkillInstance i,LivingEntity a,int age,int key,int mode,Operation<Void> op){
            ScopedMysticConstantHealth.releaseBody(a,i,age,key,mode,()->op.call(i,a,age,key,mode));
        }
        @WrapOperation(method={"onHeld","onRelease"},require=4,at=@At(value="INVOKE",target=
            E+"removeEffect(Lnet/minecraft/core/Holder;)Z"))
        private boolean aci$mysticConstantExactEgress(LivingEntity a,Holder<MobEffect> h,Operation<Boolean> op){
            return ScopedMysticConstantHealth.remove(a,h,()->op.call(a,h));
        }
        @WrapOperation(method="onHeld",require=2,at=@At(value="INVOKE",target=I+"setCoolDown(II)V"))
        private void aci$mysticConstantTerminalCD(ManasSkillInstance i,int s,int m,Operation<Void> op,
            ManasSkillInstance n,LivingEntity a,int age,int mode){
            ScopedMysticConstantHealth.cooldown(a,i,s,m,()->op.call(i,s,m));
        }
        @WrapOperation(method="onRelease",require=2,at=@At(value="INVOKE",target=I+"setCoolDown(II)V"))
        private void aci$mysticConstantReleaseCD(ManasSkillInstance i,int s,int m,Operation<Void> op,
            ManasSkillInstance n,LivingEntity a,int age,int key,int mode){
            ScopedMysticConstantHealth.cooldown(a,i,s,m,()->op.call(i,s,m));
        }
    }
    @Pseudo @Mixin(targets="io.github.Memoires.mysticism.util.effect.EffectValues",remap=false)
    static abstract class Values {
        @Inject(method="getOrCreateData"+VALUES,at=@At("HEAD"),cancellable=true,require=1)
        private static void aci$mysticConstantLocalWrite(LivingEntity a,Holder<MobEffect> h,CallbackInfoReturnable<Object> cir){
            if(ScopedMysticConstantHealth.writesBaseline(a,h))cir.setReturnValue(ScopedMysticConstantHealth.baselineStore(a,h));
        }
        @Inject(method="getData"+VALUES,at=@At("HEAD"),cancellable=true,require=1)
        private static void aci$mysticConstantLocalRead(LivingEntity a,Holder<MobEffect> h,CallbackInfoReturnable<Object> cir){
            if(ScopedMysticConstantHealth.readsBaseline(a,h))cir.setReturnValue(ScopedMysticConstantHealth.reactionBaseline(a,h));
        }
    }
    @Pseudo @Mixin(targets="io.github.Memoires.mysticism.effect.ability.constant.ConstantHealthEffect",remap=false)
    static abstract class Effect {
        @WrapMethod(method=RESTORE)
        private void aci$mysticConstantNoUnownedSnapshot(LivingEntity a,DamageSource d,float amount,Operation<Void> op){
            if(ScopedMysticConstantHealth.allowEffectBody(a,d,amount))op.call(a,d,amount);
        }
        @WrapOperation(method=RESTORE,require=1,at=@At(value="INVOKE",target=E+"setHealth(F)V"))
        private void aci$mysticConstantNativeHP(LivingEntity a,float hp,Operation<Void> op){
            ScopedMysticConstantHealth.stageHP(a,hp,()->op.call(a,hp));
        }
        @WrapOperation(method=RESTORE,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/storage/ep/IExistence;setSpiritualHealth(D)V"))
        private void aci$mysticConstantNativeShp(IExistence d,double shp,Operation<Void> op,@Local(argsOnly=true) LivingEntity a){
            ScopedMysticConstantHealth.commitSHP(a,d,shp,()->op.call(d,shp));
        }
    }
    @Mixin(targets="io.github.manasmods.tensura.handler.DamagingHandler",remap=false)
    static abstract class Action {
        @WrapOperation(method="lambda$init$4",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/effect/template/DamageAction;onPostBeingDamaged("+E+"Lnet/minecraft/world/damagesource/DamageSource;F)V"))
        private static void aci$mysticConstantBindActiveCarrier(DamageAction action,LivingEntity a,DamageSource d,float amount,
            Operation<Void> op,@Local MobEffectInstance e){
            ScopedMysticConstantHealth.action(a,e,d,amount,()->op.call(action,a,d,amount));
        }
    }
    @Mixin(targets="io.github.manasmods.tensura.neoforge.handler.CommonEventHandlers",remap=false)
    static abstract class PostDamage {
        @WrapOperation(method="onPostDamage",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/event/TensuraEntityEvents$LivingPostDamageEvent;damage("+E+"Lnet/minecraft/world/damagesource/DamageSource;F)V"))
        private static void aci$mysticConstantRealNeoPost(TensuraEntityEvents.LivingPostDamageEvent cb,LivingEntity a,
            DamageSource d,float amount,Operation<Void> op){
            ScopedMysticConstantHealth.post(a,d,amount,()->op.call(cb,a,d,amount));
        }
    }
    private ScopedMysticConstantMixins(){}
}
