package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import net.minecraft.world.entity.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import net.minecraft.resources.ResourceLocation;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Experimental API: register during mod setup. Adapters describe native release-driven, single-target spells only. */
public final class AciApi {
    /** First experimental bridge schema, independent of the ACI build number. */
    public static final int ADDON_BINDING_VERSION = 1;
    /** Only native direct hostile release and native self-healing release are supported. */
    public enum AddonCastFamily { DIRECT_DAMAGE, SELF_HEAL }

    /**
     * Declare one audited native skill mode during common setup. This does not grant skills or enroll entities.
     * Match the dependency version exactly and document any native side effects in the contributing bridge.
     * Delayed callbacks, area effects, player menus, and custom projectile families are not supported here.
     */
    public static boolean registerAddonMagic(int apiVersion, String modId, String exactVersion,
            ResourceLocation skillId, Class<? extends Magic> exactClass, int mode,
            AddonCastFamily family, double range) {
        return AddonBindings.register(apiVersion, modId, exactVersion, skillId, exactClass, mode, family, range);
    }

    /** Synchronous release only. The provider must own the exact skill, veto conflicting
     * controllers and verify all secondary resources. Called repeatedly, must never mutate. */
    @FunctionalInterface
    public interface NativeModeGuard {
        boolean permits(Mob caster, LivingEntity target, ManasSkillInstance learned, int mode);
    }
    public enum StatusFamily { SELF_WARD, DIRECT_CONTROL }
    public static boolean registerStatusMagic(int apiVersion,String modId,String exactVersion,
            ResourceLocation id,Class<? extends Magic> type,int mode,StatusFamily family,
            double range,ResourceLocation effect,NativeModeGuard guard) {
        return AddonBindings.registerStatus(apiVersion,modId,exactVersion,id,type,mode,family,range,effect,guard);
    }

    public static final int ADDON_ENTITY_VERSION = 1;

    /**
     * Called on the server thread; return true only if no other controller owns this exact skill and mode.
     * Must be cheap, read-only, and fail closed when the other controller's state is unknown.
     */
    @FunctionalInterface
    public interface AddonCastHandoff {
        boolean allows(Mob caster, ResourceLocation skill, int mode);
    }

    /**
     * Declare an owned, non-boss entity type/class during common setup. Requires a separate server opt-in.
     * This grants no skills and does not replace targeting, movement, toggles or progression.
     * Only already-audited synchronous StandardCast modes are eligible; handoff is checked through release.
     */
    public static boolean registerAddonEntity(int apiVersion, String modId, String exactVersion,
            ResourceLocation entityId, Class<? extends Mob> exactClass, AddonCastHandoff handoff) {
        return AddonEntities.register(apiVersion, modId, exactVersion, entityId, exactClass, handoff);
    }

    public enum Role { DAMAGE, CONTROL, HEAL, BUFF }
    public interface Adapter {
        Role role();
        int mode();
        /** Actual target selection, matching the native skill; null means self for HEAL only. */
        LivingEntity select(Mob caster, ManasSkillInstance instance);
        double range(Mob caster, ManasSkillInstance instance);
        int castTicks(Mob caster, ManasSkillInstance instance);
        default boolean eligible(Mob caster, LivingEntity target, ManasSkillInstance instance) {return true;}
        default double priority(){return 50;}
        /** True only for the built-in, explicitly audited projectile adapters. */
        default boolean projectile(){return false;}
        default boolean pressed(){return false;}
        default boolean selfOnly(){return false;}
        /** Self-targeted guard whose native geometry should face an existing hostile target. */
        default boolean faceFoeForSelf(){return false;}
        /** The audited native callback uses alternate input for the owner and neutral input for self. */
        default boolean sneakToHealOwner(){return false;}
        /** Opt-in score hint; never changes native effect. */
        default boolean defensive(){return false;}
        /** Optional score-only estimate for skills with variable costs. Native calls still charge energy. */
        default double estimatedMagiculeCost(Mob caster,LivingEntity target,ManasSkillInstance instance,double nativeCost){return nativeCost;}
        default Boolean observedControl(LivingEntity target){return null;}
    }
    /** Trusted addon extension. Implement only native, mob-compatible evolution; enforce all costs, requirements and transactional safety. No built-in routes. */
    public interface EvolutionAdapter {
        boolean eligible(Mob mob,ManasSkillInstance source,ResourceLocation target);
        boolean evolve(Mob mob,ManasSkillInstance source,ResourceLocation target);
    }
    public static boolean registerEvolution(ResourceLocation source,ResourceLocation target,EvolutionAdapter adapter){return SkillEvolution.register(source,target,adapter);}
    private static final Map<ResourceLocation,Adapter> CUSTOM=new ConcurrentHashMap<>();
    public static boolean register(ResourceLocation id, Adapter adapter){return CUSTOM.putIfAbsent(Objects.requireNonNull(id),Objects.requireNonNull(adapter))==null;}
    static List<Adapter> adapters(ManasSkillInstance i) {
        var nativeOrLegacy = existingAdapters(i);
        if(OriginsHeldFields.matches(i)&&!CUSTOM.containsKey(i.getSkillId())){
            if(nativeOrLegacy.isEmpty())return List.of(OriginsHeldFields.input(i));
            if(OriginsHeldFields.additionalDemonMode(i)&&nativeOrLegacy.size()==1
                &&nativeOrLegacy.get(0)==NativeCombatArts.adapter(i)&&nativeOrLegacy.get(0).mode()==1)
                return List.of(nativeOrLegacy.get(0),OriginsHeldFields.input(i));
            if(nativeOrLegacy.size()==1&&nativeOrLegacy.get(0)==OriginsSpiritCoat.INPUT)
                return List.of(OriginsHeldFields.INPUT,OriginsSpiritCoat.INPUT);
        }
        if (Settings.reactiveWards && ReactiveWard.matches(i) && !CUSTOM.containsKey(i.getSkillId())) {
            // Retain the existing combined adapter when separately opted in.
            if (nativeOrLegacy.isEmpty()) return List.of(ReactiveWard.MAGIC, ReactiveWard.PHYSICAL);
            if (nativeOrLegacy.size()==1 && nativeOrLegacy.get(0)==NativeCombatArts.adapter(i))
                return List.of(nativeOrLegacy.get(0), ReactiveWard.MAGIC, ReactiveWard.PHYSICAL);
        }
        return nativeOrLegacy.isEmpty() ? AddonBindings.adapters(i) : nativeOrLegacy;
    }
    private static List<Adapter> existingAdapters(ManasSkillInstance i){if(i.getSkillId()==null)return List.of();Adapter a=CUSTOM.get(i.getSkillId());if(a!=null)return List.of(a);if(Settings.spiritStagSolarBeam&&SpiritStagSolarBeam.shape(i))return List.of(SpiritStagSolarBeam.INPUT);if(Settings.spiritStagSolarWave&&SpiritStagSolarWave.shape(i))return List.of(SpiritStagSolarWave.INPUT);if(AquaFrogRain.shape(i))return List.of(AquaFrogRain.INPUT);if(GravityStep.shape(i))return List.of(GravityStep.INPUT);if(SerpentWindRepel.shape(i))return List.of(SerpentWindRepel.INPUT);if(BatSonicPress.shape(i))return List.of(BatSonicPress.INPUT);if(GnomeEarthJail.shape(i)){var old=NativeAdapters.get(i);return old==null?List.of(GnomeEarthJail.INPUT):List.of(GnomeEarthJail.INPUT,old);}if(GnomeStorm.shape(i))return List.of(GnomeStorm.INPUT);if(SerpentFireBreak.shape(i))return List.of(FlameBreathChannel.FIREBREAK);if(ScopedSharedFlameBreath.matches(i))return List.of(ScopedSharedFlameBreath.INPUT);if(SalamanderFlameCounter.shape(i))return List.of(FlameBreathChannel.COUNTER);if(DaemonWindGuard.shape(i))return List.of(FlameBreathChannel.WIND);var mysticBreath=MysticismBreathRoutes.adapter(i);if(mysticBreath!=null)return List.of(mysticBreath);if(IntrinsicBreaths.shape(i))return List.of(IntrinsicBreaths.INPUT);if(SalamanderFireBreath.shape(i))return List.of(FlameBreathChannel.SPIRITUAL);if(WingedCatCover.shape(i))return List.of(WingedCatCover.INPUT);if(WingedCatBlink.shape(i))return List.of(WingedCatBlink.INPUT);if(GnomeEarthSpikes.shape(i))return List.of(GnomeEarthSpikes.INPUT);if(SalamanderFireRay.shape(i))return List.of(SalamanderFireRay.INPUT);if(GiantBatDrain.matches(i))return List.of(GiantBatDrain.INPUT);if(SpiderCarapace.matches(i))return List.of(SpiderCarapace.INPUT);if(WaterOrb.matches(i))return List.of(WaterOrb.INPUT);if(SlimeDigestion.matches(i))return List.of(SlimeDigestion.INPUT);if(FaunaBodyArmor.matches(i))return List.of(FaunaBodyArmor.INPUT);if(OriginsSpiritCoat.matches(i))return List.of(OriginsSpiritCoat.INPUT);if(ScopedSoulPatience.matches(i))return List.of(ScopedSoulPatience.INPUT);if(XzsHeatBlade.matches(i))return List.of(XzsHeatBlade.INPUT);if(XzsIceHail.matches(i))return List.of(XzsIceHail.INPUT);if(XzsSovereignRays.matches(i))return List.of(XzsSovereignRays.INPUT);if(StarlightCones.matches(i))return List.of(StarlightCones.INPUT);if(StagnatorPulse.matches(i))return List.of(StagnatorPulse.INPUT);if(ScopedSlothRest.matches(i))return List.of(ScopedSlothRest.INPUT);if(ScopedMysticCounter.matches(i))return List.of(ScopedMysticCounter.INPUT);if(ScopedMysticFixation.matches(i))return List.of(ScopedMysticFixation.INPUT);if(MysticPulse.matches(i))return List.of(MysticPulse.INPUT);var shield=NightmareMagicShield.adapter(i);if(shield!=null)return List.of(shield);var taunt=IsolatedTaunt.adapter(i);if(taunt!=null)return List.of(taunt);var layer=MultilayerSelfCast.adapter(i);if(layer!=null)return List.of(layer);var engorger=EngorgerCharge.adapter(i);if(engorger!=null)return List.of(engorger);var curse=CursedPoisonCast.adapter(i);if(curse!=null)return List.of(curse);var overclock=ProcessorOverclock.adapter(i);if(overclock!=null)return List.of(overclock);var hydraulic=HydraulicCast.adapter(i);if(hydraulic!=null)return List.of(hydraulic);var addonPress=AddonPressLanes.adapter(i);if(addonPress!=null)return List.of(addonPress);var antidote=AntidoteCast.adapter(i);if(antidote!=null)return List.of(antidote);var gravityFlux=MysticismGravity.adapters(i);if(!gravityFlux.isEmpty())return gravityFlux;var halo=ScopedAscensionHalo.adapter(i);if(halo!=null)return List.of(halo);var light=AscensionLight.adapter(i);if(light!=null)return List.of(light);var arcane=ArcaneRecovery.adapter(i);if(arcane!=null)return List.of(arcane);var blood=AscensionBlood.adapter(i);if(blood!=null)return List.of(blood);var directField=FieldMagic.adapter(i);if(directField!=null){var input=directField.input(i);return input==null?List.of():List.of(input);}var dual=ScopedDualDragonForms.adapter(i);if(dual!=null)return List.of(dual);var nativeHybrid=ScopedNightmareHybrids.adapter(i);if(nativeHybrid!=null)return List.of(nativeHybrid);var hybrid=HybridForms.adapter(i);if(hybrid!=null)return List.of(hybrid);var schoolControl=SchoolControl.adapter(i);if(schoolControl!=null)return List.of(schoolControl);var schoolBurst=SchoolBursts.adapter(i);if(schoolBurst!=null)return List.of(schoolBurst);var lavaAssault=ScopedLavaAssault.adapter(i);if(lavaAssault!=null)return List.of(lavaAssault);var steelRelease=ScopedChantedSteel.adapter(i);if(steelRelease!=null)return List.of(steelRelease);var coat=ScopedThunderCoat.adapter(i);if(coat!=null)return List.of(coat);var orb=ScopedThunderOrb.adapter(i);if(orb!=null)return List.of(orb);var nativeVolley=ScopedNativeLightVolley.adapter(i);if(nativeVolley!=null)return List.of(nativeVolley);var chargeLance=ScopedChargeLances.adapter(i);if(chargeLance!=null)return List.of(chargeLance);var blizzardField=ScopedBlizzardFields.adapter(i);if(blizzardField!=null)return List.of(blizzardField);var flameJail=ScopedFlameJails.adapter(i);if(flameJail!=null)return List.of(flameJail);var aspectualJail=ScopedAspectualJails.adapter(i);if(aspectualJail!=null)return List.of(aspectualJail);var lawCleanse=ScopedLawCleanse.adapter(i);if(lawCleanse!=null)return List.of(lawCleanse);var timedControl=ScopedTimedControl.adapter(i);if(timedControl!=null)return List.of(timedControl);var crimson=ScopedCrimsonThorns.adapter(i);if(crimson!=null)return List.of(crimson);if(ScopedChargedFlight.matches(i))return List.of(ScopedChargedFlight.INPUT);var flight=ScopedCoreFlight.adapter(i);if(flight!=null)return List.of(flight);if(ScopedCoreCube.adapter(i)!=null)return List.of(ScopedCoreCube.INPUT);if(ScopedTimeAccelerate.adapter(i)!=null)return List.of(ScopedTimeAccelerate.INPUT);if(ScopedGracePulses.shape(i))return List.of(ScopedGracePulses.GOLDEN,ScopedGracePulses.RUBY);var graceZone=ScopedGraceZones.adapter(i);if(graceZone!=null)return List.of(graceZone);if(ScopedIceEagles.shape(i))return List.of(ScopedIceEagles.INPUT);var iceBody=ScopedLegacyIceDragon.adapter(i);if(iceBody!=null)return List.of(iceBody);var bloodTechnique=ScopedBloodTechniques.adapter(i);if(bloodTechnique!=null)return List.of(bloodTechnique);var poisonFields=NightmaresQueuedFields.experiment(i);if(poisonFields!=null)return List.of(poisonFields);var poisonSweep=ScopedPoisonSweeps.adapter(i);if(poisonSweep!=null)return List.of(poisonSweep);var skySupport=ScopedSkySupport.adapter(i);if(skySupport!=null)return List.of(skySupport);var timeReaction=ScopedTimeReactions.adapter(i);if(timeReaction!=null)return List.of(timeReaction);var time=ScopedTime.adapter(i);if(time!=null)return List.of(time);var paper=ScopedPaper.adapter(i);if(paper!=null)return List.of(paper);var dragonLightning=ScopedDragonLightning.adapter(i);if(dragonLightning!=null)return List.of(dragonLightning);var radialReply=ScopedNightmareRadial.adapter(i);if(radialReply!=null)return List.of(radialReply);var commandment=ScopedCommandment.adapter(i);if(commandment!=null)return List.of(commandment);var woodField=ScopedWoodFields.adapter(i);if(woodField!=null)return List.of(woodField);var requip=ScopedRequip.adapter(i);if(requip!=null)return List.of(requip);var lumin=ScopedLumin.adapter(i);if(lumin!=null)return List.of(lumin);var merlin=ScopedMerlinPress.adapter(i);if(merlin!=null)return List.of(merlin);var tenno=ScopedTennoPress.adapter(i);if(tenno!=null)return List.of(tenno);var battlewillHold=ScopedBattlewillHolds.adapter(i);if(battlewillHold!=null)return List.of(battlewillHold);if(ScopedCoreInstantMove.matches(i))return List.of(ScopedCoreInstantMove.INPUT);if(ScopedForestStampede.matches(i))return List.of(ScopedForestStampede.INPUT);if(ScopedOrpheusStrikes.matches(i))return ScopedOrpheusStrikes.adapters(i);if(ScopedThousandCuts.matches(i))return List.of(ScopedThousandCuts.INPUT);if(ScopedNightmareCleaveBody.matches(i))return List.of(ScopedNightmareCleaveBody.INPUT);var nightStrike=ScopedBattlewillStrikes.adapter(i);if(nightStrike!=null)return List.of(nightStrike);var battlewill=ScopedBattlewill.adapter(i);if(battlewill!=null)return List.of(battlewill);if(ScopedCometAzur.matches(i))return List.of(ScopedCometAzur.INPUT);var hazy=ScopedHazyPetals.adapter(i);if(hazy!=null)return List.of(hazy);var bladeDashes=ScopedNativeBladeDashes.adapter(i);if(bladeDashes!=null)return List.of(bladeDashes);var shields=ScopedNativeShields.adapter(i);if(shields!=null)return List.of(shields);if(ScopedCoreThunder.matches(i))return List.of(ScopedCoreThunder.INPUT);var music=ScopedCoreMusician.adapters(i);if(!music.isEmpty())return music;if(ScopedWindTornado.shape(i))return List.of(ScopedWindTornado.INPUT);var coreBeam=ScopedCoreBeams.adapter(i);if(coreBeam!=null)return List.of(coreBeam);var coreCloud=ScopedCoreClouds.adapter(i);if(coreCloud!=null)return List.of(coreCloud);var fireWalls=ScopedFireWalls.adapter(i);if(fireWalls!=null)return List.of(fireWalls);var cleaves=ScopedNativeCleaves.adapter(i);if(cleaves!=null)return List.of(cleaves);var coreSpikes=ScopedCoreSpikes.adapter(i);if(coreSpikes!=null)return List.of(coreSpikes);var coreRadial=ScopedCoreRadial.adapter(i);if(coreRadial!=null)return List.of(coreRadial);var grimoireBurst=GrimoireBursts.adapters(i);if(!grimoireBurst.isEmpty())return grimoireBurst;var schoolShot=SchoolShots.adapter(i);if(schoolShot!=null)return List.of(schoolShot);var schoolZone=SchoolZones.adapter(i);if(schoolZone!=null)return List.of(schoolZone);var molding=ScopedMoldings.adapter(i);if(molding!=null)return List.of(molding);var gravityCone=SlayerGravityCones.adapter(i);if(gravityCone!=null)return List.of(gravityCone);var slayerStep=SlayerSteps.adapter(i);if(slayerStep!=null)return List.of(slayerStep);var slayerCoat=SlayerCoatings.adapter(i);if(slayerCoat!=null)return List.of(slayerCoat);var slayerZone=SlayerZones.adapter(i);if(slayerZone!=null)return List.of(slayerZone);var gravityOrbit=ScopedGravityGodOrbit.adapter(i);if(gravityOrbit!=null)return List.of(gravityOrbit);var gravitySingularity=ScopedGravitySingularity.adapter(i);if(gravitySingularity!=null)return List.of(gravitySingularity);var devilZeroth=ScopedDevilZeroth.adapter(i);if(devilZeroth!=null)return List.of(devilZeroth);var burst=SlayerBursts.adapter(i);if(burst!=null)return List.of(burst);var line=SlayerLines.adapter(i);if(line!=null)return List.of(line);var slam=SlayerSlams.adapter(i);if(slam!=null)return List.of(slam);var rush=SlayerRushes.adapter(i);if(rush!=null)return List.of(rush);var holds=SlayerHolds.adapter(i);if(holds!=null)return List.of(holds);var demons=DemonChannels.adapter(i);if(demons!=null)return List.of(demons);var dash=DragonDashes.adapter(i);if(dash!=null)return List.of(dash);var scopedChannel=SlayerChannels.adapter(i);if(scopedChannel!=null)return List.of(scopedChannel);var volley=SlayerVolley.adapter(i);if(volley!=null)return List.of(volley);var contact=DragonContact.adapter(i);if(contact!=null)return List.of(contact);if(SlayerArms.matches(i))return List.of(SlayerArms.INPUT);var restraint=NativeRestraint.adapter(i);if(restraint!=null)return List.of(restraint);var cleanseRoute=SpatialRecovery.adapter(i);if(cleanseRoute!=null)return List.of(cleanseRoute);var fieldWard=FieldWards.adapter(i);if(fieldWard!=null)return List.of(fieldWard);var marks=SlayerMarks.adapter(i);if(marks!=null)return List.of(marks);if(Settings.fieldZones&&!Settings.legacyNativeAdapters){var zone=ScopedFields.adapter(i);if(zone!=null)return List.of(zone);}if(MakerRoutes.enabled(i))return MakerRoutes.resolve(i);if(DemonicPower.matches(i))return List.of(DemonicPower.INPUT);Adapter recovery=NativeRecoveryCast.adapter(i);if(recovery!=null)return List.of(recovery);Adapter mental=NativeMentalCast.adapter(i);if(mental!=null)return List.of(mental);Adapter nativeAdapter=NativeAdapters.get(i);if(nativeAdapter!=null)return List.of(nativeAdapter);var direct=DirectVoiceCannon.adapter(i);if(direct!=null)return List.of(direct);var coercion=DirectCoercion.adapter(i);if(coercion!=null)return List.of(coercion);var breath=FlameBreathChannel.adapter(i);if(breath!=null)return List.of(breath);var selfEffect=NativeSelfEffectPress.adapter(i);if(selfEffect!=null)return List.of(selfEffect);var heavy=HeavySlashPress.adapter(i);if(heavy!=null)return List.of(heavy);var strength=StrengthPress.adapter(i);if(strength!=null)return List.of(strength);var gaze=SnakeEyeChannel.adapter(i);if(gaze!=null)return List.of(gaze);var thread=StickyThreadPress.adapter(i);if(thread!=null)return List.of(thread);var heat=HeatWavePress.adapter(i);if(heat!=null)return List.of(heat);var bolt=BlackLightningPress.adapter(i);if(bolt!=null)return List.of(bolt);var gravity=GravitySelf.adapter(i);if(gravity!=null)return GravityArea.availableStack()?List.of(gravity,GravityArea.ADAPTER):List.of(gravity);var field=ScopedFields.adapter(i);if(field!=null)return List.of(field);var advanced=AdvancedAdapters.get(i);if(!advanced.isEmpty())return advanced;var nativePulses=NativeRecoveryPulses.adapter(i);if(nativePulses!=null)return List.of(nativePulses);var optional=NightmaresSupport.get(i);if(!optional.isEmpty())return optional;var lances=NightmaresLances.get(i);if(!lances.isEmpty())return lances;var hammers=NightmaresHammers.get(i);if(!hammers.isEmpty())return hammers;var floors=NightmaresFloors.get(i);if(!floors.isEmpty())return floors;var cannons=NightmaresCannons.get(i);if(!cannons.isEmpty())return cannons;var geysers=NightmaresGeysers.get(i);if(!geysers.isEmpty())return geysers;var bows=NightmaresBows.get(i);if(!bows.isEmpty())return bows;var blades=NightmaresBlades.get(i);if(!blades.isEmpty())return blades;var saucers=NightmaresSaucers.get(i);if(!saucers.isEmpty())return saucers;var steel=NightmaresQueuedFields.get(i);if(!steel.isEmpty())return steel;var darts=NightmaresDarts.get(i);if(!darts.isEmpty())return darts;var isolate=NightmaresIsolate.get(i);if(!isolate.isEmpty())return isolate;var roots=NightmaresWoodBind.get(i);if(!roots.isEmpty())return roots;var prisons=NightmaresPrisons.get(i);if(!prisons.isEmpty())return prisons;var ramparts=NightmaresRamparts.get(i);if(!ramparts.isEmpty())return ramparts;var unlimited=NightmaresUnlimited.get(i);if(!unlimited.isEmpty())return unlimited;var grapples=NightmaresGrapples.get(i);return grapples.isEmpty()?UltimateAdapters.get(i):grapples;}
    public static List<Integer> supportedModes(ManasSkillInstance i){return adapters(i).stream().map(Adapter::mode).distinct().toList();}
    public static List<ResourceLocation> recognized(LivingEntity entity){
        var storage=SkillAPI.getSkillsFrom(entity); if(storage==null)return List.of();
        return storage.getLearnedSkills().stream().map(ManasSkillInstance::getSkillId).filter(Objects::nonNull).sorted(Comparator.comparing(Object::toString)).toList();
    }
    public static boolean supports(ManasSkillInstance i){return !adapters(i).isEmpty();}
    /** Exact adapters for genuine melee contacts, not scheduled cast modes or toggles. */
    public static boolean supportsTouch(ManasSkillInstance i){return TouchContact.exact(i);}
    public static boolean supportsToggle(ManasSkillInstance i){return ExtraToggles.supported(i)||DragonForceModes.offered(i)||ArcaneSenseToggles.offersUniversal(i);}
    private AciApi(){}
}
