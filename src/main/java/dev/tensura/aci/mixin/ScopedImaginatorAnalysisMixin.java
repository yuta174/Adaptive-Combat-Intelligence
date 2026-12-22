package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedImaginatorAnalysis;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedImaginatorAnalysis.IMPL,remap=false)
abstract class ScopedImaginatorAnalysisMixin {
    @WrapMethod(method="onPressed")
    private void aci$actualAnalyzeMode(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> nativeBody){
        if(ScopedImaginatorAnalysis.nativePress(a,i,key,mode))nativeBody.call(i,a,key,mode);
    }
    @WrapOperation(method="analyze",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$originalNativeRay(LivingEntity a,double range,boolean broaden,Operation<LivingEntity> nativeRay){
        return ScopedImaginatorAnalysis.target(a,range,broaden,()->nativeRay.call(a,range,broaden));
    }
    @WrapOperation(method="analyze",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeOriginalAnalyzeDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedImaginatorAnalysis.payment(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="analyze",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"))
    private void aci$nativeMode2Cooldown(ManasSkillInstance i,int seconds,int mode,Operation<Void> stock,
        ManasSkillInstance caller,LivingEntity a,int callerMode){
        ScopedImaginatorAnalysis.cooldown(a,i,seconds,mode,()->stock.call(i,seconds,mode));
    }
    @WrapOperation(method="analyze",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/skill/unique/ImaginatorHelper;recordEntityType(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/resources/ResourceLocation;)I"))
    private int aci$exactFirstSpeciesNativeRecord(ManasSkillInstance i,ResourceLocation type,Operation<Integer> stock,
        ManasSkillInstance caller,LivingEntity a,int callerMode){
        return ScopedImaginatorAnalysis.species(a,i,type,()->stock.call(i,type));
    }
    @WrapOperation(method="analyze",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/skill/unique/ImaginatorHelper;addKnowledgePoints(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private void aci$earnNoMoreThanNativeFirstPoint(ManasSkillInstance i,LivingEntity a,int n,Operation<Void> stock){
        ScopedImaginatorAnalysis.points(i,a,n,()->stock.call(i,a,n));
    }
    @WrapOperation(method="analyze",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/skill/unique/ImaginatorHelper;recordAnalyzed(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Ljava/util/List;)I"))
    private int aci$noCopyCatalogAtOnePoint(ManasSkillInstance i,List<?> records,Operation<Integer> stock,
        ManasSkillInstance caller,LivingEntity a,int callerMode){
        return ScopedImaginatorAnalysis.entries(a,i,records,()->stock.call(i,records));
    }
    @WrapOperation(method="analyze",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$actualEarnedMastery(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        ScopedImaginatorAnalysis.mastery(i,a,()->stock.call(i,a));
    }
    @WrapOperation(method="analyze",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/particle/TensuraParticleHelper;addServerParticlesAroundSelf(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;DI)V"))
    private void aci$genuineOriginalCue(Entity target,ParticleOptions effect,double radius,int count,Operation<Void> stock,
        ManasSkillInstance i,LivingEntity a,int mode){
        if(ScopedImaginatorAnalysis.particles(a,target))stock.call(target,effect,radius,count);
    }
}
