package dev.tensura.aci.mixin;

import dev.tensura.aci.Combat;
import dev.tensura.aci.ScopedCoreIsolation;
import dev.tensura.aci.ScopedHatefulShiver;
import dev.tensura.aci.ScopedElectricSpear;
import dev.tensura.aci.ScopedDivineSaiga;
import dev.tensura.aci.ScopedZinthosMeditation;
import dev.tensura.aci.ScopedExterminateRay;
import dev.tensura.aci.ScopedTuskNails;
import dev.tensura.aci.ScopedIronDragonSword;
import dev.tensura.aci.ScopedDarkChi;
import dev.tensura.aci.ScopedPrismaticFracture;
import dev.tensura.aci.ScopedTrueDragonFreezingBreath;
import dev.tensura.aci.ScopedWhiteFlame;
import dev.tensura.aci.ScopedMysticCorroder;
import dev.tensura.aci.ScopedMysticHarden;
import dev.tensura.aci.ScopedMysticConstantHealth;
import dev.tensura.aci.ScopedGardenerMeal;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.DragonDashes;
import dev.tensura.aci.DemonChannels;
import dev.tensura.aci.SlayerHolds;
import dev.tensura.aci.SlayerRushes;
import dev.tensura.aci.SlayerSlams;
import dev.tensura.aci.SlayerLines;
import dev.tensura.aci.SlayerBursts;
import dev.tensura.aci.ScopedArcaneBeams;
import dev.tensura.aci.ScopedSkyCyclones;
import dev.tensura.aci.ScopedSlayerStrikeMarks;
import dev.tensura.aci.ScopedDevilZeroth;
import dev.tensura.aci.ScopedGravitySingularity;
import dev.tensura.aci.ScopedGravityGodOrbit;
import dev.tensura.aci.ScopedCoreFlight;
import dev.tensura.aci.ScopedMolecularControl;
import dev.tensura.aci.ScopedBattlewillMotion;
import dev.tensura.aci.SlayerZones;
import dev.tensura.aci.MysticismBreathRoutes;
import dev.tensura.aci.SlayerCoatings;
import dev.tensura.aci.SlayerSteps;
import dev.tensura.aci.SlayerGravityCones;
import dev.tensura.aci.ScopedMoldings;
import dev.tensura.aci.SchoolZones;
import dev.tensura.aci.SchoolShots;
import dev.tensura.aci.SchoolBursts;
import dev.tensura.aci.SchoolControl;
import dev.tensura.aci.MarkThrower;
import dev.tensura.aci.ShizuPoisonCleanse;
import dev.tensura.aci.BatSonicPress;
import dev.tensura.aci.ProjectileSpells;
import dev.tensura.aci.NativeSelfEffectPress;
import dev.tensura.aci.FlameBreathChannel;
import dev.tensura.aci.StickyThreadPress;
import dev.tensura.aci.SnakeEyeChannel;
import dev.tensura.aci.HeatWavePress;
import dev.tensura.aci.HeavySlashPress;
import dev.tensura.aci.BlackLightningPress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.StrengthPress;
import dev.tensura.aci.FolgenSteel;
import dev.tensura.aci.ArchMagicSense;
import dev.tensura.aci.ShadowImpCube;
import dev.tensura.aci.ShizuArrowBarrier;
import dev.tensura.aci.ShinjiAllyHealer;
import dev.tensura.aci.MaiSpatialBlink;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = SkillStorage.class, remap = false)
abstract class NativeInputMixin {
    @WrapMethod(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z")
    private boolean aci$guardNestedPress(ManasSkillInstance instance,int key,int mode,Operation<Boolean> original){
        var actor=((SkillStorage)(Object)this).getOwner();
        if(ScopedTuskNails.starting(actor))return ScopedTuskNails.storage(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedExterminateRay.starting(actor))return ScopedExterminateRay.storage(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedZinthosMeditation.starting(actor))return ScopedZinthosMeditation.storage(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedHatefulShiver.starting(actor))return ScopedHatefulShiver.storage(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedDarkChi.scoped(actor))return ScopedDarkChi.storage(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedWhiteFlame.scoped(actor))return ScopedWhiteFlame.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedTrueDragonFreezingBreath.scoped(actor))return ScopedTrueDragonFreezingBreath.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedMysticCorroder.scoped(actor))return ScopedMysticCorroder.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedGardenerMeal.scoped(actor))return ScopedGardenerMeal.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedMysticConstantHealth.managed(actor))return ScopedMysticConstantHealth.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedMysticHarden.managed(actor))return ScopedMysticHarden.storage(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedPrismaticFracture.scoped(actor))return ScopedPrismaticFracture.storage(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedBattlewillMotion.scoped(actor))return ScopedBattlewillMotion.inputStore(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedMolecularControl.scoped(actor))return ScopedMolecularControl.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ScopedCoreFlight.scoped(actor))return ScopedCoreFlight.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ShizuPoisonCleanse.scoped(actor))return ShizuPoisonCleanse.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(MarkThrower.scoped(actor))return MarkThrower.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(BatSonicPress.scoped(actor))return BatSonicPress.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ShizuArrowBarrier.scoped(actor))return ShizuArrowBarrier.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ShadowImpCube.scoped(actor))return ShadowImpCube.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ArchMagicSense.shizuScoped(actor))return ArchMagicSense.shizuStore(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(MaiSpatialBlink.scoped(actor))return MaiSpatialBlink.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ShinjiAllyHealer.scoped(actor))return ShinjiAllyHealer.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(FolgenSteel.scoped(actor))return FolgenSteel.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(ProjectileSpells.bladeScoped(actor))return ProjectileSpells.bladeStorage(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(FlameBreathChannel.startingScope(actor)||FlameBreathChannel.pulsingScope(actor))
            return FlameBreathChannel.storage(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(NativeSelfEffectPress.scoped(actor))return NativeSelfEffectPress.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(HeavySlashPress.scoped(actor))return HeavySlashPress.storageCall(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(BlackLightningPress.scoped(actor))return BlackLightningPress.storageCall(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(dev.tensura.aci.ShizuHeatStorm.scoped(actor))return dev.tensura.aci.ShizuHeatStorm.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(HeatWavePress.scoped(actor))return HeatWavePress.storageCall(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(SnakeEyeChannel.scoped(actor))return SnakeEyeChannel.storageCall(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(StickyThreadPress.scoped(actor))return StickyThreadPress.storageCall(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(!StrengthPress.scoped(actor))return original.call(instance,key,mode);
        return StrengthPress.storageCall(actor,instance,key,mode,()->original.call(instance,key,mode));
    }
    // This provider mode returns false immediately from its native onHeld. Only suppress the
    // eager synthetic hold for the actual one-shot route, after Manas dispatches native onPressed.
    @WrapOperation(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",require=1,
        at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addHeldAttributeModifiers(Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private void aci$prismaticNoHeldAttribute(ManasSkillInstance i,LivingEntity a,int mode,Operation<Void> stock){
        if(!dev.tensura.aci.ScopedPlantTrap.noHold(a,i.getSkill(),mode)&&!dev.tensura.aci.ScopedSoulAttacks.noHold(a,i.getSkill(),mode)&&!dev.tensura.aci.ScopedProjection.noHold(a,i.getSkill(),mode)&&!dev.tensura.aci.ScopedCaptivator.noHold(a,i.getSkill(),mode)&&!dev.tensura.aci.ScopedBlasterPress.noHold(a,i.getSkill(),mode)&&!dev.tensura.aci.ScopedHuntPress.noHold(a,i.getSkill(),mode)&&!dev.tensura.aci.ScopedCreationRocks.noHold(a,i.getSkill(),mode)&&!ScopedElectricSpear.noHold(a,i.getSkill(),mode)&&!ScopedDivineSaiga.noHold(a,i.getSkill(),mode)&&!ScopedCoreIsolation.omit(a,i.getSkill(),mode)&&!ScopedGardenerMeal.noHold(a,i.getSkill(),mode)&&!ScopedPrismaticFracture.skipHeld(a,i.getSkill(),mode)&&!ScopedTrueDragonFreezingBreath.noHold(a,i.getSkill(),mode)&&!ScopedWhiteFlame.noHold(a,i.getSkill(),mode)&&!ScopedDarkChi.omitHold(a,i.getSkill(),mode))stock.call(i,a,mode);
    }
    @WrapOperation(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",require=1,
        at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkill;II)V"))
    private void aci$prismaticNoHeldEntry(LivingEntity a,ManasSkill skill,int mode,int key,Operation<Void> stock){
        if(ScopedZinthosMeditation.starting(a)){ScopedZinthosMeditation.enroll(a,skill,key,mode,()->stock.call(a,skill,mode,key));return;}
        if(ScopedTuskNails.starting(a)){ScopedTuskNails.enroll(a,skill,key,mode,()->stock.call(a,skill,mode,key));return;}
        if(ScopedExterminateRay.starting(a)){ScopedExterminateRay.enroll(a,skill,key,mode,()->stock.call(a,skill,mode,key));return;}
        if(ScopedHatefulShiver.starting(a)){ScopedHatefulShiver.enroll(a,skill,key,mode,()->stock.call(a,skill,mode,key));return;}
        if(ScopedMysticCorroder.scoped(a)){
            ScopedMysticCorroder.actualHeldEntry(a,skill,key,mode,()->stock.call(a,skill,mode,key));return;
        }
        if(ScopedMysticConstantHealth.scoped(a)){
            ScopedMysticConstantHealth.heldEntry(a,skill,key,mode,()->stock.call(a,skill,mode,key));return;
        }
        if(ScopedMysticHarden.scoped(a)){
            ScopedMysticHarden.heldEntry(a,skill,key,mode,()->stock.call(a,skill,mode,key));return;
        }
        if(!dev.tensura.aci.ScopedPlantTrap.noHold(a,skill,mode)&&!dev.tensura.aci.ScopedSoulAttacks.noHold(a,skill,mode)&&!dev.tensura.aci.ScopedProjection.noHold(a,skill,mode)&&!dev.tensura.aci.ScopedCaptivator.noHold(a,skill,mode)&&!dev.tensura.aci.ScopedBlasterPress.noHold(a,skill,mode)&&!dev.tensura.aci.ScopedHuntPress.noHold(a,skill,mode)&&!dev.tensura.aci.ScopedCreationRocks.noHold(a,skill,mode)&&!ScopedElectricSpear.noHold(a,skill,mode)&&!ScopedDivineSaiga.noHold(a,skill,mode)&&!ScopedCoreIsolation.omit(a,skill,mode)&&!ScopedGardenerMeal.noHold(a,skill,mode)&&!ScopedPrismaticFracture.skipHeld(a,skill,mode)&&!ScopedTrueDragonFreezingBreath.noHold(a,skill,mode)&&!ScopedWhiteFlame.noHold(a,skill,mode)&&!ScopedDarkChi.omitHold(a,skill,mode))stock.call(a,skill,mode,key);
    }
    @Redirect(method = "startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",
        at = @At(value = "INVOKE", target = "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;onPressed(Lnet/minecraft/world/entity/LivingEntity;II)V"))
    private void aci$validatePress(ManasSkillInstance instance, LivingEntity actor, int key, int mode) {
        if(ScopedTuskNails.starting(actor))ScopedTuskNails.exactInput(actor,instance,key,mode);
        if(ScopedExterminateRay.starting(actor))ScopedExterminateRay.exactInput(actor,instance,key,mode);
        if(ShizuPoisonCleanse.scoped(actor)){ShizuPoisonCleanse.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(MarkThrower.scoped(actor)){MarkThrower.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(ShizuArrowBarrier.scoped(actor)){ShizuArrowBarrier.press(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(ShadowImpCube.scoped(actor)){ShadowImpCube.press(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(ArchMagicSense.shizuScoped(actor)){ArchMagicSense.shizuDispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(MaiSpatialBlink.scoped(actor)){MaiSpatialBlink.press(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(ShinjiAllyHealer.scoped(actor)){ShinjiAllyHealer.press(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(FolgenSteel.scoped(actor)){FolgenSteel.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(dev.tensura.aci.ShizuHeatStorm.scoped(actor)){dev.tensura.aci.ShizuHeatStorm.press(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        Combat.validateNativeInput(instance, actor, key, mode);
        Combat.debitScopedInput(instance, actor, key, mode, false);
        if(ScopedZinthosMeditation.starting(actor)){ScopedZinthosMeditation.actualPress(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(ScopedHatefulShiver.starting(actor)){ScopedHatefulShiver.nativePress(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(ScopedMysticCorroder.scoped(actor)){ScopedMysticCorroder.pressed(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(ScopedGardenerMeal.scoped(actor)){ScopedGardenerMeal.press(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(ScopedMysticConstantHealth.scoped(actor)){ScopedMysticConstantHealth.pressBody(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(ScopedMysticHarden.scoped(actor)){ScopedMysticHarden.pressBody(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(dev.tensura.aci.ScopedFlameJails.ogrePressScoped(actor)){dev.tensura.aci.ScopedFlameJails.ogrePress(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(ScopedBattlewillMotion.scoped(actor)){ScopedBattlewillMotion.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(ScopedMolecularControl.scoped(actor)){ScopedMolecularControl.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(ScopedCoreFlight.scoped(actor)){ScopedCoreFlight.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));return;}
        if(ProjectileSpells.bladeScoped(actor))ProjectileSpells.bladeDispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(FlameBreathChannel.startingScope(actor))FlameBreathChannel.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(NativeSelfEffectPress.scoped(actor))NativeSelfEffectPress.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(HeavySlashPress.scoped(actor))HeavySlashPress.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(StrengthPress.scoped(actor))StrengthPress.nativeDispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(BlackLightningPress.scoped(actor))BlackLightningPress.nativeDispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(HeatWavePress.scoped(actor))HeatWavePress.nativeDispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(SnakeEyeChannel.scoped(actor))SnakeEyeChannel.nativeDispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(StickyThreadPress.scoped(actor))StickyThreadPress.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else instance.onPressed(actor,key,mode);
    }

    @WrapMethod(method="handleSkillRelease(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IIZ)V")
    private void aci$exactHardenStoredRelease(ManasSkillInstance i,int key,int mode,boolean dropping,Operation<Void> stock){
        var a=((SkillStorage)(Object)this).getOwner();
        if(ScopedExterminateRay.releasing(a)){ScopedExterminateRay.normalRelease(a,i,key,mode,dropping,()->stock.call(i,key,mode,dropping));return;}
        ScopedMysticConstantHealth.releaseStore(a,i,key,mode,
            ()->ScopedMysticHarden.releaseStore(a,i,key,mode,()->stock.call(i,key,mode,dropping)));
    }

    @Redirect(method = "handleSkillRelease",
        at = @At(value = "INVOKE", target = "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;onRelease(Lnet/minecraft/world/entity/LivingEntity;III)V"))
    private void aci$validateRelease(ManasSkillInstance instance, LivingEntity actor, int ticks, int key, int mode) {
        if(ScopedExterminateRay.releasing(actor))ScopedExterminateRay.exactInput(actor,instance,key,mode);
        ScopedIronDragonSword.actualRelease(instance,actor,ticks,key,mode);
        if(ScopedMysticCorroder.scoped(actor)){ScopedMysticCorroder.release(actor,instance,key,mode,ticks,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(ScopedMysticConstantHealth.scoped(actor)){ScopedMysticConstantHealth.releaseInput(actor,instance,ticks,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(ScopedMysticHarden.scoped(actor)){ScopedMysticHarden.releaseInput(actor,instance,ticks,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(MysticismBreathRoutes.finishing(actor)){
            MysticismBreathRoutes.dispatchFinish(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;
        }
        Combat.validateNativeInput(instance, actor, key, mode);
        Combat.debitScopedInput(instance, actor, key, mode, true);
        ScopedZinthosMeditation.nativeReleaseGuard(actor,instance,ticks,key,mode);
        if(ScopedMolecularControl.scoped(actor)){ScopedMolecularControl.releaseDispatch(actor,instance,ticks,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(ScopedCoreFlight.scoped(actor)){ScopedCoreFlight.finish(actor,instance,ticks,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(SchoolControl.scoped(actor)){SchoolControl.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(SchoolBursts.scoped(actor)){SchoolBursts.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(SchoolShots.scoped(actor)){SchoolShots.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(SchoolZones.scoped(actor)){SchoolZones.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(ScopedMoldings.scoped(actor)){ScopedMoldings.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(SlayerGravityCones.scoped(actor)){SlayerGravityCones.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(SlayerSteps.scoped(actor)){SlayerSteps.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(SlayerCoatings.scoped(actor)){SlayerCoatings.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(SlayerZones.scoped(actor)){SlayerZones.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(dev.tensura.aci.ScopedBlizzardFields.scopedRelease(actor)){dev.tensura.aci.ScopedBlizzardFields.dispatch(actor,instance,ticks,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(dev.tensura.aci.ScopedFlameJails.scopedRelease(actor)){dev.tensura.aci.ScopedFlameJails.dispatch(actor,instance,ticks,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(ScopedGravityGodOrbit.scoped(actor)){ScopedGravityGodOrbit.dispatch(actor,instance,ticks,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(ScopedGravitySingularity.scoped(actor)){ScopedGravitySingularity.dispatch(actor,instance,ticks,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(ScopedDevilZeroth.scoped(actor)){ScopedDevilZeroth.dispatch(actor,instance,ticks,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(ScopedArcaneBeams.scoped(actor)){ScopedArcaneBeams.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(ScopedSkyCyclones.scoped(actor)){ScopedSkyCyclones.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(ScopedSlayerStrikeMarks.scoped(actor)){ScopedSlayerStrikeMarks.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(SlayerBursts.scoped(actor)){SlayerBursts.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(SlayerLines.scoped(actor)){SlayerLines.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(SlayerSlams.scoped(actor)){SlayerSlams.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(SlayerRushes.scoped(actor)){SlayerRushes.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(SlayerHolds.scoped(actor)){SlayerHolds.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(DemonChannels.scoped(actor)){DemonChannels.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        if(DragonDashes.scoped(actor)){DragonDashes.dispatch(actor,instance,key,mode,()->instance.onRelease(actor,ticks,key,mode));return;}
        instance.onRelease(actor, ticks, key, mode);
    }
}
