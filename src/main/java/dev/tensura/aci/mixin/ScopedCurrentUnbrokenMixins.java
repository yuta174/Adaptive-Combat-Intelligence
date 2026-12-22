package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.architectury.event.EventResult;
import dev.tensura.aci.ScopedCurrentUnbroken;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.Skills;
import io.github.manasmods.tensura.ability.magic.aspectual.fire.FireMagic;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.projectile.magic.FireBoltProjectile;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedCurrentUnbrokenMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String C="Lio/github/manasmods/manascore/network/api/util/Changeable;";
    private static final String A="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;";
    private static final String EVENT="Ldev/architectury/event/EventResult;";
    private static final String TAKE="onTakenDamage("+M+L+D+C+")Z";
    private static final String BAR="lambda$init$2(Lio/github/manasmods/manascore/skill/api/Skills;"+L+D+C+")"+EVENT;
    private static final String ENERGY="Lio/github/manasmods/tensura/util/EnergyHelper;";

    @Pseudo @Mixin(targets=ScopedCurrentUnbroken.TYPE,remap=false)
    static abstract class Provider implements ScopedCurrentUnbroken.Woven {
        @WrapOperation(method=TAKE,require=2,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/AttributeHelper;addPermanentAttributeIfHigher("
            +L+"Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;DLnet/minecraft/world/entity/ai/attributes/AttributeModifier$Operation;)Z"))
        private boolean aci$genuineOriginalAuthoredPoints(LivingEntity d,Holder<Attribute> at,ResourceLocation id,double amount,AttributeModifier.Operation kind,
                Operation<Boolean> stock,ManasSkillInstance i,LivingEntity defender,DamageSource s,Changeable<Float> box){
            return ScopedCurrentUnbroken.points(d,at,id,amount,kind,i,s,box,()->stock.call(d,at,id,amount,kind));
        }
        @WrapOperation(method=TAKE,require=2,at=@At(value="INVOKE",target=C+"set(Ljava/lang/Object;)V"))
        private void aci$genuineMitigation(Changeable<?> box,Object x,Operation<Void> stock,ManasSkillInstance i,LivingEntity d,DamageSource s){
            ScopedCurrentUnbroken.mitigate(box,x,i,d,s,()->stock.call(box,x));
        }
    }
    @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillRegistry",remap=false)
    static abstract class Learned {
        @WrapOperation(method="lambda$init$5("+L+D+C+")"+EVENT,require=1,at=@At(value="INVOKE",target=M+"onTakenDamage("+L+D+C+")Z"))
        private static boolean aci$nativeCurrentLearnedDefense(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<Float> box,Operation<Boolean> stock){
            return ScopedCurrentUnbroken.incoming(i,d,s,box,()->stock.call(i,d,s,box));
        }
    }
    @Mixin(targets="io.github.manasmods.tensura.handler.DamagingHandler",remap=false)
    static abstract class NativeBarrier {
        @WrapMethod(method=BAR)
        private static EventResult aci$actualBarrierCredit(Skills skills,LivingEntity d,DamageSource s,Changeable<?> box,Operation<EventResult> stock){
            return ScopedCurrentUnbroken.barrier(d,s,box,()->stock.call(skills,d,s,box));
        }
        @WrapOperation(method=BAR,require=1,at=@At(value="INVOKE",target=A+"getValue()D"))
        private static double aci$oneRealOwnedPointSample(AttributeInstance a,Operation<Double> stock){
            return ScopedCurrentUnbroken.pointsRead(a,()->stock.call(a));
        }
        @WrapOperation(method=BAR,require=3,at=@At(value="INVOKE",target=A+"removeModifiers()V"))
        private static void aci$neverRemoveForeignBarrier(AttributeInstance a,Operation<Void> stock){
            ScopedCurrentUnbroken.coreBreak(a,()->stock.call(a));
        }
        @WrapOperation(method=BAR,require=1,at=@At(value="INVOKE",target=ENERGY+"isOutOfMagiculeConsuming("+L+"D)D"))
        private static double aci$nativeCoreMagiculePayment(LivingEntity d,double x,Operation<Double> stock){
            return ScopedCurrentUnbroken.debit(d,x,()->stock.call(d,x));
        }
        @WrapOperation(method=BAR,require=1,at=@At(value="INVOKE",target=C+"set(Ljava/lang/Object;)V"))
        private static void aci$nativePaidDamage(Changeable<?> box,Object x,Operation<Void> stock){
            ScopedCurrentUnbroken.coreScalar(box,x,()->stock.call(box,x));
        }
    }
    @Mixin(value=FireMagic.class,remap=false)
    static abstract class AspectualFire {
        @WrapMethod(method="onRelease("+M+L+"III)V")
        private void aci$onlyObserveNativeRelease(ManasSkillInstance i,LivingEntity a,int charge,int key,int mode,Operation<Void> stock){
            ScopedCurrentUnbroken.release(i,a,mode,()->stock.call(i,a,charge,key,mode));
        }
        @WrapOperation(method="onRelease("+M+L+"III)V",require=1,at=@At(value="INVOKE",target=ENERGY+"isOutOfEnergy("+L+M+"I)Z"))
        private boolean aci$onlyObserveRealCastDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedCurrentUnbroken.casterFee(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="applyMultiShot("+M+L+"II)V",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/projectile/magic/FireBoltProjectile;setSkill("+L+M+"Lio/github/manasmods/tensura/ability/TensuraSkill;I)V"))
        private void aci$actualNativeLiveSnapshot(FireBoltProjectile p,LivingEntity a,ManasSkillInstance i,TensuraSkill skill,int mode,Operation<Void> stock){
            ScopedCurrentUnbroken.bound(p,a,i,skill,mode,()->stock.call(p,a,i,skill,mode));
        }
        @WrapOperation(method="applyMultiShot("+M+L+"II)V",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$onlyObserveOriginalFireInsertion(Level w,Entity e,Operation<Boolean> stock){
            return ScopedCurrentUnbroken.inserted(w,e,()->stock.call(w,e));
        }
    }
    private ScopedCurrentUnbrokenMixins(){}
}
