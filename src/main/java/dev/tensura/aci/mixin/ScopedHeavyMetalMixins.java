package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.skill.intrinsic.HeavyMetalSkill;
import com.github.hvnbael.trnightmare.ability.skill.intrinsic.GiantDanceSkill;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedHeavyMetal;
import dev.tensura.aci.ScopedAssaultMode;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.Map;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedHeavyMetalMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;", E="Lnet/minecraft/world/entity/Entity;";
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String EFFECT="Lnet/minecraft/world/effect/MobEffectInstance;";
    private static final String PRESS="onPressed("+I+L+"II)V";
    private static final String ADD="addEffect("+EFFECT+E+")Z";
    private static final String COST="isOutOfEnergy("+L+"DD)Z";
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.TensuraTamableEntity",remap=false)
    static abstract class Contact {
        @WrapOperation(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$authenticGiantWound(Entity t,DamageSource source,float amount,Operation<Boolean> stock){
            return ScopedHeavyMetal.contact((Entity)(Object)this,t,source,amount,()->stock.call(t,source,amount));
        }
    }
    @Pseudo @Mixin(targets=ScopedHeavyMetal.IMPL,remap=false)
    static abstract class Skill {
        @WrapMethod(method=PRESS)
        private void aci$originalHeavyMetalPress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedHeavyMetal.nativePress(i,a,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$realHeavyMetalEnergy(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedHeavyMetal.charge(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/ability/skill/intrinsic/HeavyMetalSkill;isMastered("+I+L+")Z"))
        private boolean aci$keepLiveMasteryTier(HeavyMetalSkill nativeSkill,ManasSkillInstance i,LivingEntity a,Operation<Boolean> stock){
            return ScopedHeavyMetal.masteryRead(i,a,()->stock.call(nativeSkill,i,a));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",ordinal=1,
            target="Lcom/github/hvnbael/trnightmare/compat/tensura/SkillInstanceCompat;setCooldownForInstance("+I+"I)V"))
        private void aci$actualStockApplyCooldown(ManasSkillInstance i,int units,Operation<Void> stock,ManasSkillInstance provider,LivingEntity a){
            ScopedHeavyMetal.cooldown(i,units,a,()->stock.call(i,units));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",ordinal=0,target=L+"addEffect("+EFFECT+")Z"))
        private boolean aci$actualHeavyMetalCarrier(LivingEntity a,MobEffectInstance instance,Operation<Boolean> stock,ManasSkillInstance i){
            return ScopedHeavyMetal.carrier(0,a,instance,i,()->stock.call(a,instance));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",ordinal=1,target=L+"addEffect("+EFFECT+")Z"))
        private boolean aci$actualVanillaResistanceCarrier(LivingEntity a,MobEffectInstance instance,Operation<Boolean> stock,ManasSkillInstance i){
            return ScopedHeavyMetal.carrier(1,a,instance,i,()->stock.call(a,instance));
        }
    }
    @Pseudo @Mixin(targets=ScopedHeavyMetal.DANCE_IMPL,remap=false)
    static abstract class DanceSkill {
        @WrapMethod(method=PRESS)
        private void aci$originalGiantDancePress(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedHeavyMetal.nativePress(i,a,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
        private boolean aci$realGiantDanceEnergy(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedHeavyMetal.charge(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",
            target="Lcom/github/hvnbael/trnightmare/ability/skill/intrinsic/GiantDanceSkill;isMastered("+I+L+")Z"))
        private boolean aci$keepLiveMasteryTier(GiantDanceSkill nativeSkill,ManasSkillInstance i,LivingEntity a,Operation<Boolean> stock){
            return ScopedHeavyMetal.masteryRead(i,a,()->stock.call(nativeSkill,i,a));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",ordinal=1,
            target="Lcom/github/hvnbael/trnightmare/compat/tensura/SkillInstanceCompat;setCooldownForInstance("+I+"I)V"))
        private void aci$actualStockApplyCooldown(ManasSkillInstance i,int units,Operation<Void> stock,ManasSkillInstance provider,LivingEntity a){
            ScopedHeavyMetal.cooldown(i,units,a,()->stock.call(i,units));
        }
        @WrapOperation(method=PRESS,require=1,at=@At(value="INVOKE",target=L+"addEffect("+EFFECT+")Z"))
        private boolean aci$actualGiantDanceCarrier(LivingEntity a,MobEffectInstance instance,Operation<Boolean> stock,ManasSkillInstance i){
            return ScopedHeavyMetal.carrier(0,a,instance,i,()->stock.call(a,instance));
        }
    }
    @Mixin(value=EnergyHelper.class,remap=false)
    static abstract class Energy {
        @WrapOperation(method=COST,require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/storage/ep/IExistence;setAura(D)V"))
        private static void aci$unchangedOriginalAura(IExistence e,double n,Operation<Void> stock,LivingEntity a,double aura,double mp){
            ScopedHeavyMetal.debit(a,e,n,false,aura,mp,()->stock.call(e,n));
        }
        @WrapOperation(method=COST,require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/storage/ep/IExistence;setMagicule(D)V"))
        private static void aci$originalActual5000(IExistence e,double n,Operation<Void> stock,LivingEntity a,double aura,double mp){
            ScopedHeavyMetal.debit(a,e,n,true,aura,mp,()->stock.call(e,n));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    static abstract class Admission {
        @WrapMethod(method=ADD)
        private boolean aci$originalSelfCarrierOnly(MobEffectInstance e,Entity src,Operation<Boolean> stock){
            var actor=(LivingEntity)(Object)this;
            return ScopedAssaultMode.add(actor,e,src,()->ScopedHeavyMetal.add(actor,e,src,()->stock.call(e,src)));
        }
        @WrapOperation(method=ADD,require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
        private Object aci$actualNoForeignMapOverwrite(Map<?,?> map,Object key,Object value,Operation<Object> stock){
            var actor=(LivingEntity)(Object)this;
            return ScopedAssaultMode.put(actor,map,key,value,()->ScopedHeavyMetal.put(actor,map,key,value,()->stock.call(map,key,value)));
        }
        @WrapOperation(method=ADD,require=1,at=@At(value="INVOKE",target=EFFECT+"update("+EFFECT+")Z"))
        private boolean aci$noForeignOrReentrantCarrierMerge(MobEffectInstance existing,MobEffectInstance offered,Operation<Boolean> stock){
            return ScopedAssaultMode.update(offered,()->ScopedHeavyMetal.update(offered,()->stock.call(existing,offered)));
        }
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.event.HeavyMetalSyncHandler",remap=false)
    static abstract class Sync {
        @WrapMethod(method="onEffectAdded")
        private static void aci$actualAwardBeforeOriginalMetalSync(MobEffectEvent.Added e,Operation<Void> stock){
            ScopedHeavyMetal.addedSync(e,()->stock.call(e));
        }
    }
    private ScopedHeavyMetalMixins(){}
}
