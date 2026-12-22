package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAzraelRetribution;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedAzraelRetributionMixins {
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.TensuraTamableEntity",remap=false)
    static abstract class Melee {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$actualOriginalMelee(Entity t,DamageSource source,float raw,Operation<Boolean> stock){
            return ScopedAzraelRetribution.actualMelee((Entity)(Object)this,t,source,raw,()->stock.call(t,source,raw));
        }
    }
    @Pseudo @Mixin(targets=ScopedAzraelRetribution.IMPL,remap=false)
    static abstract class Skill {
        @WrapMethod(method="onDamageEntity")
        private boolean aci$actualOriginalPrehit(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,
                                                 Changeable<Float> amount,Operation<Boolean> stock){
            return ScopedAzraelRetribution.nativePrehit(i,a,t,d,amount,()->stock.call(i,a,t,d,amount));
        }
        @WrapOperation(method="tryApplySalvation",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/LivingEntity;getEffect(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;"))
        private MobEffectInstance aci$foreignStockNeverReadsOurOldStack(LivingEntity t,Holder<MobEffect> kind,Operation<MobEffectInstance> stock){
            var e=stock.call(t,kind);
            return e!=null&&ScopedAzraelRetribution.ownedSalvation(t,e)?null:e;
        }
        @WrapOperation(method="tryApplySalvation",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
        private boolean aci$actualAttributedSalvation(LivingEntity t,MobEffectInstance e,Entity a,ManasSkill skill,int mode,Operation<Boolean> stock){
            return ScopedAzraelRetribution.producer(t,e,a,skill,mode,()->stock.call(t,e,a,skill,mode));
        }
        @WrapOperation(method="tryApplySalvation",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$genuineAcceptedOriginMastery(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedAzraelRetribution.producerMastery(i,a,()->stock.call(i,a));
        }
        @WrapMethod(method="getSalvationLevel")
        private static int aci$borrowedSalvationHasOnlyOneConsumer(LivingEntity t,Operation<Integer> stock){
            return ScopedAzraelRetribution.readSalvation(t,()->stock.call(t));
        }
        @WrapMethod(method="reduceSalvation")
        private static void aci$foreignPurgatoryDoesNotConsumeOurMark(LivingEntity t,int n,Operation<Void> stock){
            var e=t.getEffect(com.github.hvnbael.trnightmare.registry.NightmareMobEffects.SALVATION);
            if(e==null||!ScopedAzraelRetribution.ownedSalvation(t,e))stock.call(t,n);
        }
        @WrapOperation(method="castRetribution",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <E extends Entity> List<E> aci$realQueryOnlyForOriginal(Level w,Class<E> type,AABB box,Predicate<? super E> test,Operation<List<E>> stock,
            ManasSkillInstance i,LivingEntity a){
            return ScopedAzraelRetribution.original(w,type,box,test,i,a,()->stock.call(w,type,box,test));
        }
        @WrapOperation(method="castRetribution",require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/AzraelSkill;getSalvationLevel(Lnet/minecraft/world/entity/LivingEntity;)I"))
        private int aci$onlyTheActualRetributionRead(LivingEntity t,Operation<Integer> stock,ManasSkillInstance i,LivingEntity a){
            return ScopedAzraelRetribution.exactLevelRead(t,i,a,()->stock.call(t));
        }
        @WrapOperation(method="castRetribution",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;directSpiritualHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;F)Z"))
        private boolean aci$oneUneditedNativeSpiritualHit(LivingEntity t,Entity a,float n,Operation<Boolean> stock){
            return ScopedAzraelRetribution.spiritual(t,a,n,()->stock.call(t,a,n));
        }
        @WrapOperation(method="castRetribution",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$actualRetributionProgress(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            if(ScopedAzraelRetribution.genuineCashout(a))stock.call(i,a);
        }
        @WrapOperation(method="castRetribution",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FF)V"))
        private void aci$actualRetributionCue(Level w,Player except,double x,double y,double z,Holder<SoundEvent> cue,
                                             SoundSource channel,float volume,float pitch,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
            if(ScopedAzraelRetribution.genuineCashout(a))stock.call(w,except,x,y,z,cue,channel,volume,pitch);
        }
    }
    private ScopedAzraelRetributionMixins(){}
}
