package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedPhotonBlade;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.resist.ResistSkill;
import io.github.manasmods.tensura.entity.template.TensuraTamableEntity;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedPhotonBladeMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String D="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String M="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String E="Lnet/minecraft/world/entity/Entity;";
    private static final String S="Lio/github/manasmods/manascore/skill/api/ManasSkill;";
    private static final String C="Lio/github/manasmods/manascore/network/api/util/Changeable;";
    private static final String EVENT="Ldev/architectury/event/EventResult;";
    private static final String IN="lambda$init$3("+L+D+"F)"+EVENT;
    private static final String TOUCH="onTouchEntity("+M+L+L+D+C+")Z";
    private static final String ON="onToggleOn("+M+L+")V";
    private static final String OFF="onToggleOff("+M+L+")V";
    private static final String TICK="onTick("+M+L+")V";
    @Pseudo @Mixin(targets=ScopedPhotonBlade.TYPE,remap=false)
    static abstract class Provider implements ScopedPhotonBlade.Woven {
        @WrapMethod(method={ON,TICK})
        private void aci$genuineOnOrRefresh(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
            ScopedPhotonBlade.provider(i,a,()->stock.call(i,a));
        }
        @WrapOperation(method={ON,TICK},require=2,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect("+L+"Lnet/minecraft/world/effect/MobEffectInstance;"+E+S+")Z"))
        private boolean aci$ownRealCoat(LivingEntity a,MobEffectInstance e,Entity source,ManasSkill skill,Operation<Boolean> stock){
            return ScopedPhotonBlade.add(a,e,source,skill,()->stock.call(a,e,source,skill));
        }
        @WrapOperation(method=OFF,require=1,at=@At(value="INVOKE",target=L+"removeEffect(Lnet/minecraft/core/Holder;)Z"))
        private boolean aci$exactNativeOff(LivingEntity a,Holder<MobEffect> h,Operation<Boolean> stock){
            return ScopedPhotonBlade.remove(a,h,()->stock.call(a,h));
        }
        @WrapMethod(method=TOUCH)
        private boolean aci$onlyOriginalStockContact(ManasSkillInstance i,LivingEntity a,LivingEntity d,DamageSource s,Changeable<Float> damage,Operation<Boolean> stock){
            return ScopedPhotonBlade.touch(i,a,d,s,damage,()->stock.call(i,a,d,s,damage));
        }
        @WrapOperation(method=TOUCH,require=1,at=@At(value="INVOKE",target=M+"setCoolDown(II)V"))
        private void aci$exactOneNativeTick(ManasSkillInstance i,int duration,int mode,Operation<Void> stock){
            ScopedPhotonBlade.cooldown(i,duration,mode,()->stock.call(i,duration,mode));
        }
    }
    @Mixin(value=TensuraTamableEntity.class,remap=false)
    static abstract class Contact {
        @WrapOperation(method="doHurtTarget("+E+"F)Z",require=1,at=@At(value="INVOKE",target=E+"hurt("+D+"F)Z"))
        private boolean aci$realGoblinMelee(Entity d,DamageSource s,float amount,Operation<Boolean> stock){
            return ScopedPhotonBlade.melee((Mob)(Object)this,d,s,amount,()->stock.call(d,s,amount));
        }
    }
    @Mixin(value=LivingEntity.class,remap=false)
    static abstract class Values {
        @WrapMethod(method="getAttributeValue(Lnet/minecraft/core/Holder;)D")
        private double aci$hideOnlyOwnCoatFromOtherConsumers(Holder<Attribute> attr,Operation<Double> stock){
            return ScopedPhotonBlade.generalStat((LivingEntity)(Object)this,attr,()->stock.call(attr));
        }
    }
    @Mixin(targets="io.github.manasmods.tensura.handler.AttributeHandler",remap=false)
    static abstract class PhysicalAttribute {
        @WrapOperation(method=IN,require=1,at=@At(value="INVOKE",ordinal=1,target=L+"getAttributeValue(Lnet/minecraft/core/Holder;)D"))
        private static double aci$physicalStockRead(LivingEntity a,Holder<Attribute> attr,Operation<Double> stock,LivingEntity d,DamageSource s){
            return ScopedPhotonBlade.physicalRead(a,attr,d,s,()->stock.call(a,attr));
        }
        @WrapOperation(method=IN,require=1,at=@At(value="INVOKE",ordinal=1,target=D+"tensura$setResistanceBypassLevel(F)"+D))
        private static DamageSource aci$derivedNativeFlag(DamageSource source,float value,Operation<DamageSource> stock,LivingEntity d,DamageSource fromMethod){
            return ScopedPhotonBlade.nativeBypass(source,value,d,()->stock.call(source,value));
        }
    }
    @Mixin(targets="io.github.manasmods.manascore.skill.impl.SkillRegistry",remap=false)
    static abstract class LearnedDefense {
        @WrapOperation(method="lambda$init$5("+L+D+C+")"+EVENT,require=1,at=@At(value="INVOKE",target=M+"onTakenDamage("+L+D+C+")Z"))
        private static boolean aci$authenticLearnedDefender(ManasSkillInstance i,LivingEntity d,DamageSource s,Changeable<Float> box,Operation<Boolean> stock){
            return ScopedPhotonBlade.learnedDefense(i,d,s,box,()->stock.call(i,d,s,box));
        }
    }
    @Mixin(value=ResistSkill.class,remap=false)
    static abstract class DefenseRead {
        @WrapOperation(method="onTakenDamage("+M+L+D+C+")Z",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/ability/skill/resist/ResistSkill;isResistanceBypass("+D+")Z"))
        private boolean aci$genuineDefenderAvoidsResistedBranch(ResistSkill r,DamageSource s,Operation<Boolean> stock){
            return ScopedPhotonBlade.resistanceRead(r,s,()->stock.call(r,s));
        }
    }
    private ScopedPhotonBladeMixins(){}
}
