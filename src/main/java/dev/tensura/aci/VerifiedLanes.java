package dev.tensura.aci;

import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.tensura.ability.skill.unique.HealerSkill;
import io.github.manasmods.tensura.ability.skill.extra.SteelStrengthSkill;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import io.github.manasmods.tensura.ability.magic.aspectual.gravity.LightenMagic;
import io.github.manasmods.tensura.ability.magic.aspectual.misc.HealthcareMagic;
import io.github.manasmods.tensura.ability.magic.aspectual.wind.WindProtectionMagic;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.aspectual.wind.WindCutterMagic;
import io.github.manasmods.tensura.ability.magic.spiritual.wind.WindBladeMagic;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;

import io.github.manasmods.tensura.ability.magic.aspectual.enhancement.AgilityMagic;
import io.github.manasmods.tensura.ability.magic.aspectual.enhancement.ProtectionMagic;
import io.github.manasmods.tensura.ability.magic.aspectual.enhancement.ReinforcementMagic;
import net.minecraft.world.effect.MobEffects;
import io.github.manasmods.tensura.ability.magic.aspectual.illusion.InvisibleMagic;
import io.github.manasmods.tensura.ability.magic.aspectual.enhancement.StrengthMagic;
import net.minecraft.world.entity.monster.Zombie;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ProjectileWeaponItem;
import io.github.manasmods.tensura.entity.monster.FeatheredSerpentEntity;
import io.github.manasmods.tensura.entity.monster.GiantBearEntity;
import io.github.manasmods.tensura.entity.monster.HornedBearEntity;
import io.github.manasmods.tensura.entity.monster.BarghestEntity;
import io.github.manasmods.tensura.ability.TensuraSkill;
import net.minecraft.world.entity.TamableAnimal;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.OrcEntity;
import io.github.manasmods.tensura.entity.monster.LizardmanEntity;
import net.neoforged.fml.ModList;

/** Audited capabilities used by clean-install defaults, not a user-maintained skill list. */
final class VerifiedLanes {
    private static final String MAGIC="io.github.manasmods.tensura.ability.magic.";
    private static final Map<String,String> PROJECTILES=Map.of(
        "tensura:fire_bolt",MAGIC+"spiritual.fire.FireBoltMagic",
        "tensura:water_cutter",MAGIC+"spiritual.water.WaterCutterMagic",
        "tensura:acid_shell",MAGIC+"aspectual.water.AcidShellMagic");
    private static final String NATIVE="io.github.manasmods.tensura.entity.monster.";
    private static final Set<String> HEALERS=Set.of("net.minecraft.world.entity.monster.Zombie",
        NATIVE+"GoblinEntity",NATIVE+"OrcEntity",NATIVE+"LizardmanEntity");
    // The pinned companion artifacts are shared by independently qualified lanes.
    private static final Map<String,String> PROJECTILE_COMPANIONS=Map.of(
        "clumps","b524ccdace2ef8fd19f5b2074f7de1103ac5065c52553f064c00e098346c293e",
        "ferritecore","235e2081dfe050d7642b0d432a786668f079168505ba5d6bf0ec70c962a36539");
    private static final String BETTER_ID="tensura_better_subs";
    private static final String BETTER_DIGEST="922798da68817fe14e49687d758798f67b34e75ccebcad96fefdd44cf475ee0b";
    private static final String LAB_ARCH="5ec578f814e8cca87aeffa6e424032e78d9ea5ea6b603dd834c2dc13c31141ee";
    private static final String LAB_GECKO="20a1995e4074f387ff549e2c57ea79dd7d41ee83c6afb9dd6a6e840e592d1c47";
    private static final String HISTORICAL_ARCH="9cc92f2c09533fc5482c60f993bd891c655a0e32b637037cdcb7c2b23adedeeb";
    private static final String HISTORICAL_GECKO="ac7affea97a8cd0167eb44e2e8e7d5a6650932bd40ae2a0a2506f8c93f7c2eda";
    private static final Map<String,String> COMPANION_SHARED_BASE=Map.of(
        "smartbrainlib","fe0d5b2be0d721828526507a1bf0912782b8c3daf195839901550a576dc78cbf",
        "terrablender","0c49b5ef447a7f09100e9a210888a7347fbda0aa75322063991f6063b25fe3f9");
    private static final Set<String> COMPANION_LOADERS=Set.of("21.1.250","21.1.262");
    private record Stack(boolean qualified,boolean nightmare,boolean fox,boolean projectileCompanions,boolean healerCompanions){
        private static final Stack UNQUALIFIED=new Stack(false,false,false,false,false);
    }
    private static final class Install{
        private static final Stack MATCH=read();
        private static Stack read(){
            var list=ModList.get();
            var allowed=Set.of("minecraft","neoforge","architectury","geckolib","smartbrainlib","terrablender",
                "manascore","manascore_architectury","manascore_attribute","manascore_command","manascore_config","manascore_inventory",
                "manascore_keybind","manascore_network","manascore_race","manascore_skill","manascore_storage",
                "tensura","tensura_aci","aci_fixture","foxablazeultimate","trnightmare","nightmareutils","textanimator");
            boolean pair=list.isLoaded("trnightmare"),fox=list.isLoaded("foxablazeultimate");
            boolean betterSubs=list.isLoaded(BETTER_ID);
            boolean companions=PROJECTILE_COMPANIONS.keySet().stream().anyMatch(list::isLoaded);
            if(list.getMods().stream().anyMatch(m->!allowed.contains(m.getModId())
                    &&!PROJECTILE_COMPANIONS.containsKey(m.getModId())&&!BETTER_ID.equals(m.getModId()))
                ||betterSubs&&(!companions||!pair||fox)
                ||pair!=list.isLoaded("nightmareutils")||pair!=list.isLoaded("textanimator"))return Stack.UNQUALIFIED;
            try{
                boolean valid=NightmareDiscovery.hasDigest("tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                    &&NightmareDiscovery.hasDigest("manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                    &&(!pair||NightmareDiscovery.hasDigest("trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0")
                      &&NightmareDiscovery.hasDigest("nightmareutils","1355bcb85cf7d74994910ab507ead0f87e97975f4146bd0231f06b1cef743b85")
                      &&NightmareDiscovery.hasDigest("textanimator","fee59166ca0328d3acf9548beaa123ca096cbebbe88c0a50251cfa86ac18d7b0"))
                    &&(!fox||NightmareDiscovery.hasDigest("foxablazeultimate","90cab0f9274f804e2e6eafac15dd1521385d317a563a0583661e089d911e5472"));
                boolean healerCompanions=false;
                if(valid&&companions){
                    if(fox||list.getMods().stream().noneMatch(m->m.getModId().equals("neoforge")
                            &&COMPANION_LOADERS.contains(m.getVersion().toString())))
                        return Stack.UNQUALIFIED;
                    boolean current=NightmareDiscovery.hasDigest("architectury",LAB_ARCH)
                        &&NightmareDiscovery.hasDigest("geckolib",LAB_GECKO);
                    // The extra .250 profile is a tuple, not independent version ranges.
                    boolean historical=!current&&list.isLoaded("clumps")&&list.isLoaded("ferritecore")
                        &&list.getMods().stream().anyMatch(m->m.getModId().equals("neoforge")
                            &&m.getVersion().toString().equals("21.1.250"))
                        &&NightmareDiscovery.hasDigest("architectury",HISTORICAL_ARCH)
                        &&NightmareDiscovery.hasDigest("geckolib",HISTORICAL_GECKO);
                    if(!current&&!historical)return Stack.UNQUALIFIED;
                    if(betterSubs&&(!historical||!NightmareDiscovery.hasDigest(BETTER_ID,BETTER_DIGEST)))
                        return Stack.UNQUALIFIED;
                    for(var entry:COMPANION_SHARED_BASE.entrySet()){
                        if(!NightmareDiscovery.hasDigest(entry.getKey(),entry.getValue()))
                            return Stack.UNQUALIFIED;
                    }
                    for(var entry:PROJECTILE_COMPANIONS.entrySet()){
                        if(list.isLoaded(entry.getKey())&&!NightmareDiscovery.hasDigest(entry.getKey(),entry.getValue()))
                            return Stack.UNQUALIFIED;
                    }
                    healerCompanions=current&&!pair&&!fox
                        &&list.isLoaded("clumps")&&list.isLoaded("ferritecore");
                }
                return new Stack(valid,pair,fox,companions,healerCompanions);
            }catch(IOException|GeneralSecurityException|RuntimeException ex){return Stack.UNQUALIFIED;}
        }
    }
    private static final class PlainCoreInstall {
        static final boolean MATCH = matches("21.1.262", false, false);
        static final boolean MATCH_250 = matches("21.1.250", false, false);

        private static boolean matches(String loaderVersion, boolean nightmare, boolean fox) {
            if (!Install.MATCH.qualified() || Install.MATCH.nightmare() != nightmare || Install.MATCH.fox() != fox
                    || Install.MATCH.projectileCompanions()
                    || ModList.get().getMods().stream().noneMatch(mod -> mod.getModId().equals("neoforge")
                        && mod.getVersion().toString().equals(loaderVersion))) return false;
            try {
                if (!NightmareDiscovery.hasDigest("architectury", LAB_ARCH)
                        || !NightmareDiscovery.hasDigest("geckolib", LAB_GECKO)) return false;
                for (var entry : COMPANION_SHARED_BASE.entrySet()) {
                    if (!NightmareDiscovery.hasDigest(entry.getKey(), entry.getValue())) return false;
                }
                return true;
            } catch (IOException | GeneralSecurityException | RuntimeException exception) {
                return false;
            }
        }
    }

    private static final class UrielBarrierInstall {
        static final boolean MATCH = PlainCoreInstall.matches("21.1.262", true, false);
    }

    private static final class FoxCleanseInstall {
        static final boolean MATCH = PlainCoreInstall.matches("21.1.262", false, true);
    }

    private static boolean verified(Mob actor,ManasSkillInstance i){
        return !Install.MATCH.projectileCompanions()&&verifiedProjectileStack(actor,i);
    }
    private static boolean verifiedProjectileStack(Mob actor,ManasSkillInstance i){
        return Settings.verifiedDefaults&&Install.MATCH.qualified()&&!i.isMastered(actor)&&!StockCastOwnership.blocksAci(actor);
    }
    static boolean couldMatch(Mob a,ManasSkillInstance i){
        if(NightmareStatePress.adapter(i)!=null)return NightmareStatePress.candidate(a,i);
        if(ScopedInscribedBursts.adapter(i)!=null)return ScopedInscribedBursts.candidate(a,i);
        return switch(id(i)){
            case "trnightmare:piercing_blood" -> ScopedPiercingBlood.candidate(a,i);
            case "trnightmare:dark_god_grasp","trnightmare:gravity_god_pin","trnightmare:gravity_dragon_grip" -> SlayerHolds.candidate(a,i);
            case "trnightmare:infernal_breath","trnightmare:dark_burn","trnightmare:void_ray","trnightmare:grey_ray",
                 "trnightmare:dark_snow","trnightmare:dark_nebula","trnightmare:gokuencho" -> DemonChannels.candidate(a,i);
            case "trnightmare:iron_dragon_charge","trnightmare:poison_dragon_venom_dash",
                "trnightmare:sky_dragon_gust_step","trnightmare:white_dragon_flash" -> DragonDashes.candidate(a,i);
            case "trnightmare:gravity_god_orbit" -> ScopedGravityGodOrbit.aim(a,a.getTarget(),i);
            case "trnightmare:star_devil_starfall","trnightmare:nuclear_god_fallout","trnightmare:nuclear_god_fusion_star" -> SlayerZones.candidate(a,i);
            case "trnightmare:star_devil_supernova","trnightmare:nuclear_god_reactor_collapse" -> SlayerBursts.candidate(a,i);
            case "trnightmare:gravity_god_singularity", "trnightmare:nuclear_god_lance", "trnightmare:star_devil_lance", "trnightmare:nuclear_god_atom_splitter" -> ScopedGravitySingularity.candidate(a,i);
            case "trnightmare:zeroth_destruction_bow","trnightmare:ice_devil_zeroth_destruction","trnightmare:zeroth_ice_wall","trnightmare:zeroth_long_sword" -> ScopedDevilZeroth.candidate(a,i);
            case "trnightmare:healing_waters" -> NativeRecoveryPulses.candidate(a,i);
            case "tensura:fire_lance","tensura:thunder_lance","tensura:stone_shot",
                 "tensura:icicle_lance","tensura:lightning_lance" -> ProjectileSpells.fieldSalvo(a,i);
            case "tensura:fire_bolt","tensura:water_cutter","tensura:acid_shell","tensura:wind_blade","tensura:wind_cutter",
                 "tensura:fire_aspectual","tensura:water_cutter_aspectual" -> projectile(a,i,0);
            case "tensura:starved","tensura:gourmet" -> ScopedStarvedCorrosion.candidate(a,i);
            case "trnightmare:zombie_breath" -> ScopedZombieBreath.candidate(a,i);
            case "trnightmare:tusk" -> ScopedTuskNails.candidate(a,i);
            case "trnightmare:sun_wheel" -> ScopedSunCircle.candidate(a,i);
            case "trnightmare:exterminate_ray" -> ScopedExterminateRay.candidate(a,i);
            case "trnightmare:hateful_shiver" -> ScopedHatefulShiver.candidate(a,i);
            case "trnightmare:zinthos" -> ScopedZinthosMeditation.candidate(a,i);
            case "tensura:swipe" -> ScopedSwipe.candidate(a,i);
            case "tensura:solar_beam" -> SpiritStagSolarBeam.candidate(a,i);
            case "tensura:solar_wave" -> SpiritStagSolarWave.candidate(a,i);
            case "tensura:acid_rain" -> AquaFrogRain.candidate(a,i);
            case "tensura:gravity_field" -> GravityStep.candidate(a,i);
            case "tensura:wind" -> SerpentWindRepel.starting(a,i);
            case "tensura:ultrasonic_waves" -> BatSonicPress.candidate(a,i);
            case "tensura:earth_storm" -> GnomeStorm.starting(a,i);
            case "tensura:wind_gust" -> DaemonWindGuard.ready(a,i);
            case "tensura:wind_manipulation" -> SerpentFireBreak.ready(a,i);
            case "tensura:flame_domination" -> ScopedSharedFlameBreath.ready(a,i);
            case "tensura:flame_manipulation" -> SalamanderFlameCounter.ready(a,i);
            case "tensura:black_flame","mysticism:cryogenic_cessation", "mysticism:ice_domination", "mysticism:ice_manipulation",
                 "mysticism:profaned_prominence","mysticism:reshiram" -> MysticismBreathRoutes.ready(a,i);
            case "tensura:ice_breath", "tensura:thunder_breath", "tensura:paralysing_breath", "tensura:poisonous_breath" -> IntrinsicBreaths.ready(a,i);
            case "tensura:fire_breath" -> SalamanderFireBreath.ready(a,i);
            case "tensura:voice_cannon" -> BladeTigerVoice.candidate(a,i);
            case "tensura:shrink" -> WingedCatCover.candidate(a,i);
            case "tensura:teleport" -> WingedCatBlink.candidate(a,i);
            case "tensura:earth_spikes" -> GnomeEarthSpikes.candidate(a,i);
            case "tensura:fire" -> SalamanderFireRay.candidate(a,i);
            case "tensura:flame_breath" -> flame(a,i,0);
            case "tensura:aerial_blade","tensura:solar_flare","tensura:confusion","tensura:darkness" -> ScopedCoreRadial.candidate(a,i);
            case "tensura:water_blade" -> blade(a,i,0);
            case "tensura:magic_darkness_transform","tensura:magic_earth_transform","tensura:magic_flame_transform",
                 "tensura:magic_light_transform","tensura:magic_space_transform","tensura:magic_water_transform",
                 "tensura:magic_wind_transform" -> ElementalForms.eligible(a,Combat.currentHostile(a),i);
            case "tensura:strength" -> strength(a,i,0);
            case "tensura:wind_transform", "tensura:water_transform","tensura:earth_transform","tensura:space_transform",
                 "tensura:darkness_transform","tensura:flame_transform","tensura:light_transform" -> spiritPulse(a,i);
            case "tensura:healer" -> healer(a,i,0) || spiritHealer(a,i);
            case "tensura:steel_strength" -> fieldSteel(a,i);
            case "tensura:healing", "tensura:recovery", "tensura:full_recovery" -> nativeRecovery(a,i);
            case "tensura:berserk", "tensura:falsifier", "tensura:absolute_severance", "tensura:seer" ->
                AdvancedAdapters.uniqueBuff(i) != null && baseUniqueBuff(a,i);
            case "tensura:hypnos", "tensura:mental_crush" -> mentalCast(a,i);
            case "tensura:dragon_mode" -> Settings.evolvedDragonMode && AdvancedAdapters.canTransform(a,i);
            case "tensura:royal_beast", "tensura:beast_transformation", "tensura:ogre_berserker" ->
                AdvancedAdapters.canTransform(a,i);
            case "tensura:divine_berserker" -> divineBerserker(a,i,0);
            case "tensura:barrier", "tensura:magic_barrier" -> barrier(a,i,0);
            case "tensura:lust" -> invigorateCaster(a,i);
            case "tensura:chef" -> chefCaster(a,i);
            case "tensura:oppressor" -> oppressorCaster(a,i) || displacementCaster(a,i);
            case "tensura:guardian" -> wallCaster(a,i);
            case "tensura:invisible" -> approachInvisibility(a,i);
            case "tensura:earth_jail" -> GnomeEarthJail.candidate(a,i) || FieldMagic.candidate(a,i);
            case "trnightmare:spatial_anchor","trnightmare:night_cloak","tensura:earth_lock" -> FieldMagic.candidate(a,i);
            case "trnightmare:wood_bind","trnightmare:isolate","trnightmare:venom_dart" -> LearnedFamilies.fieldControl(a,i);
            case "trnightmare:gold_devil_verdict","trnightmare:gravity_dragon_meteor","trnightmare:space_devil_cut" -> SlayerMarks.candidate(a,i);
            case "tensura:curse_bind","tensura:shadow_bind","tensura:hellfire" -> ScopedFields.candidate(a,i);
            case "trarcane:replenish", "trarcane:rest" -> ArcaneRecovery.candidate(a,i);
            case "ascension:blood_tendril", "ascension:blood_curdle", "ascension:blood_wave", "ascension:blood_zone" -> AscensionBlood.candidate(a,i);
            case "ascension:light_beam" -> AscensionLight.candidate(a,i);
            case "mysticism:gravity_flux" -> MysticismGravity.candidate(a,i);
            case "tensura:antidote" -> AntidoteCast.candidate(a,i);
            case "tensura:hydraulic_propulsion" -> HydraulicCast.candidate(a,i);
            case "trnightmare:processor" -> ProcessorOverclock.candidate(a,i);
            case "trnightmare:comet_azur" -> ScopedCometAzur.candidate(a,i);
            case "tensura:snake_eye" -> SnakeEyeChannel.pinnedCandidate(a,i);
            case "tensura:instant_move" -> ScopedCoreInstantMove.candidate(a,i);
            case "trnightmare:forest_guardian" -> ScopedForestStampede.candidate(a,i);
            case "trnightmare:orpheus" -> ScopedOrpheusStrikes.possible(a,i);
            case "trnightmare:thousand_cuts" -> ScopedThousandCuts.candidate(a,i);
            case "trnightmare:cleaving_slash" -> ScopedNightmareCleaveBody.candidate(a,i);
            case "trnightmare:air_palm","trnightmare:barrage_strike" -> ScopedBattlewillStrikes.candidate(a,i);
            case "trnightmare:magma_fist","trnightmare:meteor_volcano","trnightmare:great_eruption" -> ScopedLavaAssault.candidate(a,i);
            case "trnightmare:miasma_cloud","trnightmare:poison_dragon_scale","trnightmare:acid_rain" -> NightmaresQueuedFields.candidate(a,i);
            case "trnightmare:fusion" -> ScopedSpiritUnion.candidate(a,i);
            case "tensura:sloth" -> ScopedSlothRest.candidate(a,i);
            case "mysticism:restricted" -> ScopedMysticCounter.candidate(a,i);
            case "mysticism:captivator" -> ScopedCaptivator.UNVEIL.eligible(a,a.getTarget(),i);
            case "mysticism:coalescence" -> ScopedMysticFixation.candidate(a,i);
            case "mysticism:exoskeleton" -> SpiderCarapace.candidate(a,i);
            case "tensura:drain" -> GiantBatDrain.eligible(a,i);
            case "tensura:aura_slash","tensura:dimension_cutter","tensura:ogre_sword_cannon","tensura:fire_ball","tensura:burden","tensura:float","tensura:reflector","tensura:fusionist" -> ScopedCutShots.candidate(a,i);
            case "ascension:judgement_pulse","ascension:judgement_ray" -> {
                var route=ScopedAscensionHalo.adapter(i);yield route!=null&&route.eligible(a,a.getTarget(),i);
            }
            case "tensura:five_petals_thrust","tensura:eight_petals_flash" -> ScopedHazyPetals.candidate(a,i);
            case "tensura:martial_master","tensura:shadow_striker" -> ScopedNativeBladeDashes.candidate(a,i);
            case "foxablazeultimate:hell_sniper" -> ScopedFoxHellSniper.candidate(a,i);
            case "tensura:thunder" -> ScopedCoreThunder.candidate(a,i);
            case "tensura:musician" -> ScopedCoreMusician.candidate(a,i);
            case "tensura:magic_wall","tensura:aura_shield" -> ScopedNativeShields.candidate(a,i);
            case "tensura:tornado_blade" -> ScopedWindTornado.candidate(a,i);
            case "tensura:darkness_cannon","tensura:blood_mist" -> ScopedCoreBeams.candidate(a,i);
            case "trnightmare:dark_lightning","trnightmare:crimson_lightning" -> ScopedDragonLightning.candidate(a,i);
            case "trnightmare:plant" -> ScopedPlantTrap.candidate(a,i);
            case "trnightmare:soul_bravery","trnightmare:soul_justice" -> ScopedSoulAttacks.candidate(a,i);
            case "trnightmare:projection_sorcery" -> ScopedProjection.candidate(a,i);
            case "trnightmare:chromas","trnightmare:pelios","trnightmare:karma","trnightmare:maat" -> ScopedBlasterPress.candidate(a,i);
            case "trnightmare:snatch","trnightmare:trebes" -> ScopedHuntPress.candidate(a,i);
            case "trnightmare:creation","trnightmare:gideon" -> ScopedCreationRocks.candidate(a,i);
            case "trnightmare:electromaster","trnightmare:railgun_level_5" -> ScopedElectricSpear.candidate(a,i);
            case "trnightmare:divine_lightning" -> ScopedDivineSaiga.candidate(a,i);
            case "tensura:charm","tensura:bewilder" -> ScopedNativeMindPress.candidate(a,i);
            case "trnightmare:true_dragon_blizzard" -> ScopedFrostBlizzard.candidate(a,i);
            case "trnightmare:true_dragon_freezing_breath" -> ScopedTrueDragonFreezingBreath.candidate(a,i);
            case "trnightmare:freezing_flame" -> ScopedWhiteFlame.candidate(a,i);
            case "trnightmare:constellation_mark" -> ScopedConstellationMark.candidate(a,i);
            case "trnightmare:starfall_rush" -> ScopedStarfallRush.candidate(a,i);
            case "trnightmare:void_gate","trnightmare:void_rift" -> ScopedVoidRoutes.supported(a,i);
            case "trnightmare:zero_gravity" -> GrimoireBursts.candidate(a,i);
            case "trnightmare:woe" -> ScopedWoeRest.candidate(a,i);
            case "tensura:summon_basilisk","tensura:summon_hound_dog","trnightmare:summon_pegasus","tensura:create_lesser_undead","tensura:create_greater_undead" -> ScopedNativeSummons.candidate(a,i);
            case "mysticism:kyurem" -> ScopedKyuremPulse.supported(a,i);
            case "tensura:demon_marionette" -> ScopedMarionette.candidate(a,i);
            case "tensura:dominate","tensura:demon_dominate" -> ScopedNativeDominance.candidate(a,i);
            case "trnightmare:nuclear_god_bellow","trnightmare:arcane_dragon_requiem","trnightmare:star_devil_rage" -> ScopedArcaneBeams.candidate(a,i);
            case "trnightmare:nuclear_god_critical_charge","trnightmare:star_devil_rush" -> SlayerRushes.candidate(a,i);
            case "trnightmare:nuclear_god_half_life","trnightmare:star_devil_fists" -> SlayerCoatings.candidate(a,i);
            case "trnightmare:nuclear_god_mushroom_cloud" -> SlayerBursts.candidate(a,i);
            case "trnightmare:sky_god_cyclone","trnightmare:sky_dragon_cyclone" -> ScopedSkyCyclones.candidate(a,i);
            case "tensura:greed","tensura:merciless","tensura:reaper" -> ScopedSoulOffense.candidate(a,i);
            case "tensura:molecular_manipulation" -> ScopedMolecularControl.candidate(a,i);
            case "tensura:escape" -> ScopedEscapeAnchor.candidate(a,i);
            case "tensura:explosion" -> ScopedExplosionField.candidate(a,i);
            case "tensura:mud_hand" -> ScopedMudHands.candidate(a,i);
            case "tensura:magma_surge" -> ScopedMagmaSurge.candidate(a,i);
            case "trnightmare:animate_earth","trnightmare:core_overcharge","trnightmare:command_golem" -> ScopedEarthConstructs.candidate(a,i);
            case "tensura:dark_eight_palms","tensura:elephant_stampede" -> ScopedNativeAuraVolleys.candidate(a,i);
            case "trnightmare:nuclear_god_chain_reaction","trnightmare:star_devil_constellation","trnightmare:fire_god_brand" -> ScopedSlayerStrikeMarks.candidate(a,i);
            case "trnightmare:photon_barrage","trnightmare:drill_break" -> ScopedNightmareBodies.candidate(a,i);
            case "traddon:devastator","mysticism:melancholy","tennogamenolife:spirit_circuit_overload" -> ScopedAddonRadial.candidate(a,i);
            case "trnightmare:earth_tremour","trnightmare:overwhelming_presence" -> ScopedNightmareRadial.candidate(a,i);
            case "trnightmare:faith","trnightmare:purity","trnightmare:reticence","trnightmare:love" -> ScopedCommandment.candidate(a,i);
            case "trnightmare:root_lance","trnightmare:deep_forest_emergence" -> ScopedWoodFields.candidate(a,i);
            case "trnightmare:blumenblatt","trnightmare:heavens_wheel" -> ScopedRequip.candidate(a,i);
            case "trnightmare:collapsing_darkness_slashing_realm","trnightmare:dark_cloaked_blade" -> ScopedDarknessPair.candidate(a,i);
            case "trnightmare:tempo_field" -> ScopedTempoField.candidate(a,i);
            case "trnightmare:accelerate" -> ScopedTimeAccelerate.candidate(a,i);
            case "trnightmare:grace_flash" -> ScopedGracePulses.candidate(a,i);
            case "trnightmare:grace_tornado","trnightmare:grace_sunshine","trnightmare:grace_ocean" -> ScopedGraceZones.candidate(a,i);
            case "trnightmare:ice_molding_eagles" -> ScopedIceEagles.candidate(a,i);
            case "trnightmare:ice_molding_dragon","trnightmare:ice_molding_tiger" -> ScopedLegacyIceDragon.candidate(a,i);
            case "tensura:dark_cube" -> ScopedCoreCube.candidate(a,i);
            case "tensura:flight" -> ScopedChargedFlight.candidate(a,i);
            case "tensura:gravity_flight","tensura:air_flight" -> ScopedCoreFlight.candidate(a,i);
            case "ascension:disintegration" -> ScopedAscensionDisintegration.candidate(a,i);
            case "trnightmare:dark_chi" -> ScopedDarkChi.INPUT.eligible(a,a.getTarget(),i);
            case "trnightmare:devour" -> ScopedDevour.INPUT.eligible(a,a.getTarget(),i);
            case "trnightmare:haemal_crown" -> ScopedHaemalCrown.INPUT.eligible(a,a.getTarget(),i);
            case "trnightmare:crimson_thorns" -> ScopedCrimsonThorns.INPUT.eligible(a,a.getTarget(),i);
            case "trnightmare:coagulate","trnightmare:supernova","trnightmare:slicing_exorcism","trnightmare:blood_meteorite" -> ScopedBloodTechniques.candidate(a,i);
            case "tensuraxzs:flame_serpent" -> XzsHeatBlade.candidate(a,i);
            case "trnightmare:lightning_flame_dragon_mode","trnightmare:iron_shadow_dragon_mode" -> ScopedDualDragonForms.candidate(a,i);
            case "tensura:search_enemy" -> ScopedSearchEnemy.candidate(a,i);
            case "tensura:healing_rain","tensura:curse","tensura:sleep_mist","traddon:crystal_dust","tensura:anti_magic_area","tensura:anti_shock_area" -> ScopedCoreClouds.candidate(a,i);
            case "trnightmare:dark_cloaked_dimension_slash","trnightmare:reality_slash" -> ScopedNativeCleaves.candidate(a,i);
            case "tensura:icicle_spear","tensura:mud_spears" -> ScopedCoreSpikes.candidate(a,i);
            case "tensura:fire_wall","tensura:flame_wall" -> ScopedFireWalls.candidate(a,i);
            case "tensura:water_manipulation" -> WaterOrb.candidate(a,i);
            case "tensura:absorb_and_dissolve" -> SlimeDigestion.candidate(a,i);
            case "tensura:body_armor" -> FaunaBodyArmor.candidate(a,i);
            case "trorigins:dragon_factor_abyss","trorigins:dragon_factor_earth","trorigins:dragon_factor_frost",
                 "trorigins:dragon_factor_scorch","trorigins:dragon_factor_storm" -> OriginsHeldFields.candidate(a,i);
            case "tensura:haki","tensura:hero_haki","tensura:mortal_fear","tensura:chosen_one","tensura:villain","trnightmare:true_hero" -> OriginsHeldFields.candidate(a,i);
            case "trorigins:dragon_spirit_haki" -> OriginsSpiritCoat.ready(a,i)||OriginsHeldFields.candidate(a,i);
            case "trnightmare:soul_kindness" -> ScopedKindness.candidate(a,i);
            case "trnightmare:soul_patience" -> ScopedSoulPatience.candidate(a,i);
            case "tensuraxzs:ice_hunter" -> XzsIceHail.candidate(a,i);
            case "tensuraxzs:flame_sovereign" -> XzsSovereignRays.candidate(a,i);
            case "trstarlight:echo_endures","trstarlight:light_remains","trstarlight:vestiges_of_eidolons" -> StarlightCones.candidate(a,i);
            case "mysticism:stagnator" -> StagnatorPulse.candidate(a,i);
            case "mysticism:discharge","mysticism:dissonance","mysticism:zekrom" -> BlackLightningPress.mysticCandidate(a,i);
            case "mysticism:paralysis_transform","mysticism:corrosion_transform" -> MysticPulse.candidate(a,i);
            case "trnightmare:magic_shield" -> NightmareMagicShield.candidate(a,i);
            case "mysticism:clangorous_soul" -> IsolatedTaunt.candidate(a,i);
            case "tensura:multilayer_barrier" -> MultilayerSelfCast.candidate(a,i);
            case "tensura:engorger" -> EngorgerCharge.candidate(a,i);
            case "trnightmare:deadly_poison" -> CursedPoisonCast.candidate(a,i);
            case "trvirtuoso:ending","trnightmare:ending","mysticism:mithril_strength" -> AddonPressLanes.candidate(a,i);
            case "trnightmare:chrono_lock","trnightmare:crystal_prison","trnightmare:bubble_prison","trnightmare:glacial_coffin" -> NativeRestraint.candidate(a,i);
            case "tensura:spatial_domination","trnightmare:spacetime_manipulation" -> SpatialRecovery.candidate(a,i);
            case "trnightmare:bubble_shield" -> FieldWards.candidate(a,i);
            case "trnightmare:demonic_power" -> DemonicPower.ready(a,i);
            case "trnightmare:sky_god_restoration", "trnightmare:crystal_devil_carapace" -> NightmaresSupport.fieldSupport(a,i);
            case "tensura:healthcare", "tensura:lighten", "tensura:wind_protection" -> wildSupport(a,i);
            case "tensura:protection", "tensura:strength_aspectual", "tensura:agility", "tensura:reinforcement" -> enhancement(a,i,0);
            case "foxablazeultimate:uriel" -> stagedFoxCleanse(a,i);
            case "trnightmare:uriel_lord_of_oath" -> stagedUrielBarrier(a,i) || ScopedTimedControl.candidate(a,i);
            case "trnightmare:asmodeus" -> asmodeus(a,i,3);
            case "foxablazeultimate:fortuna" -> fortuna(a,i,3);
            case "tensura:reinforced_barrier" -> combatArt(a,i) || wardCaster(a,i);
            case "tensura:aura_sword", "tensura:ogre_sword_guillotine" -> NativeCombatArts.swordReady(a,i);
            case "tensura:diamond_path", "tensura:magic_aura",
                 "tensura:sacred_haki" -> combatArt(a,i);
            case "tensura:demon_lord_haki" -> combatArt(a,i)||OriginsHeldFields.candidate(a,i);
            case "foxablazeultimate:velgrynd" -> excitation(a,i);
            case "trnightmare:abyss_dragon_mode","trnightmare:meteor_iron_dragon_mode","trnightmare:miasma_dragon_mode","trnightmare:nature_ruin_dragon_mode" -> ScopedNightmareHybrids.candidate(a,i);
            case "tensura:thunder_rain" -> ScopedThunderCoat.candidate(a,i);
            case "tensura:thunder_orb" -> ScopedThunderOrb.candidate(a,i);
            case "mysticism:corroder" -> ScopedMysticCorroder.candidate(a,i);
            case "mysticism:butcher" -> ScopedNativeSelfStance.candidate(a,i);
            case "mysticism:malleable" -> ScopedMysticHarden.candidate(a,i);
            case "mysticism:constant" -> ScopedMysticConstantHealth.candidate(a,i);
            case "traddon:total_reflection" -> ScopedPrismaticFracture.candidate(a,i);
            case "tensura:solar_rain" -> ScopedNativeLightVolley.candidate(a,i);
            case "tensura:ice_breaker","tensura:icicle_rain" -> ScopedChargeLances.candidate(a,i);
            case "tensura:severer","trnightmare:camael" -> ScopedNativeSevererBlade.candidate(a,i);
            case "trnightmare:convergence" -> ScopedBloodTechniques.candidate(a,i);
            case "trnightmare:melancholy","trnightmare:qeteb" -> ScopedWoeHeavyHeart.candidate(a,i);
            case "tensura:murderer" -> ScopedMurderer.candidate(a,a.getTarget(),i);
            case "tensura:megiddo" -> ScopedNativeMegiddo.candidate(a,i);
            case "tensura:liquidize" -> ScopedLiquidizePillar.candidate(a,i);
            case "trnightmare:rising_dragon" -> ScopedRisingDragon.candidate(a,i);
            case "trnightmare:crystal_pillar" -> ScopedCrystalPillar.candidate(a,i);
            case "trnightmare:heaven_drop" -> ScopedHeavenDrop.candidate(a,i);
            case "trnightmare:fire_dragon_sword_horn" -> ScopedSwordHorn.candidate(a,i);
            case "trnightmare:corpse_bloom","trnightmare:raise_the_fallen" -> ScopedCorpseRites.candidate(a,i);
            case "trnightmare:gravity_collapse" -> ScopedNuclearCollapse.candidate(a,i);
            case "trnightmare:nuclear_flame" -> ScopedNuclearFlame.candidate(a,i);
            case "trnightmare:sticky_charge" -> ScopedStickyCharge.candidate(a,i);
            case "trnightmare:blast_step" -> ScopedBlastStep.candidate(a,i);
            case "trnightmare:sky_dash" -> ScopedSkyDash.candidate(a,i);
            case "trnightmare:shadow_bind" -> ScopedShadowBinding.candidate(a,i);
            case "trnightmare:mental_taunt" -> ScopedMentalTaunt.candidate(a,i);
            case "trnightmare:brilliant_flame" -> ScopedBrilliantFlame.candidate(a,i);
            case "trnightmare:meltdowner","trnightmare:meltdowner_level_5" -> ScopedMeltdownerBeam.candidate(a,i);
            case "trnightmare:chain_reaction" -> ScopedChainReaction.candidate(a,i);
            case "trnightmare:annihilation_bloom" -> ScopedAnnihilationBloom.candidate(a,i);
            case "trnightmare:burning_bullet","trnightmare:draconic_burst" -> ScopedKillingArts.candidate(a,i);
            case "trnightmare:swallow_return" -> ScopedSwallowReturn.candidate(a,i);
            case "trnightmare:triskelion" -> ScopedBenediction.candidate(a,i)||ScopedTriskelionPurification.candidate(a,i);
            case "trnightmare:nuclear_cannon" -> ScopedFireChantBeam.candidate(a,i);
            case "trnightmare:ark","trnightmare:ark_radiance","trnightmare:ark_holy_chest","trnightmare:ark_saints_coat" -> ScopedArkTwin.candidate(a,i);
            case "trnightmare:moonless_draw","trnightmare:night_strike" -> ScopedMoonNightBlade.candidate(a,i);
            case "trnightmare:vortex_punch","trnightmare:spiral_penetrator" -> ScopedBattlewillMotion.candidate(a,i);
            case "trnightmare:destruction_storm","trnightmare:devastating_storm","trnightmare:ruin_tempest" -> ScopedBlackStorms.candidate(a,i);
            case "tensura:ice_blizzard","tensura:blizzard" -> ScopedBlizzardFields.candidate(a,i);
            case "tensura:fire_storm","tensura:flare_circle","tensura:ogre_flame" -> ScopedFlameJails.candidate(a,i);
            case "tensura:water_jail","tensura:airflow_shut" -> ScopedAspectualJails.candidate(a,i);
            case "trnightmare:iron_dragon_sword" -> ScopedIronDragonSword.Input.INPUT.eligible(a,a.getTarget(),i);
            case "tensura:gluttony","tensura:predator" -> ScopedCoreIsolation.candidate(a,i);
            case "foxablazeultimate:beelzebuth" -> ScopedFoxSpecialties.candidate(ScopedFoxSpecialties.ISOLATION,a,i);
            case "foxablazeultimate:samael" -> ScopedFoxSpecialties.candidate(ScopedFoxSpecialties.ANALYSIS,a,i);
            case "trnightmare:hand_of_creation","trnightmare:designer","trnightmare:astarte" -> ScopedFurnaceRecovery.candidate(a,i);
            case "trnightmare:hidden_void" -> ScopedHiddenVoid.candidate(a,i);
            case "mysticism:provider","trnightmare:reprisal","trnightmare:vidar" -> ScopedEarnedPress.candidate(a,i);
            case "trnightmare:lilith" -> ScopedLilithRestoration.candidate(a,i);
            case "tensura:law_manipulation","trnightmare:law_domination" -> ScopedLawCleanse.candidate(a,i);
            case "tensura:infinity_prison","trnightmare:belphegor","trnightmare:uriel_lord_of_vow" -> ScopedTimedControl.candidate(a,i);
            default -> ScopedNativeGrowth.candidate(a,i) || ScopedMerlinPress.candidate(a,i) || ScopedTennoPress.candidate(a,i) || ScopedAuraBullet.candidate(a,i) || ScopedBattlewill.candidate(a,i) || ScopedBattlewillHolds.candidate(a,i) || SchoolControl.candidate(a,i) || SchoolBursts.candidate(a,i) || SchoolShots.candidate(a,i) || ScopedChantedSteel.candidate(a,i) || GrimoireBursts.candidate(a,i) || ScopedLumin.candidate(a,i) || ScopedPaper.candidate(a,i) || ScopedTime.candidate(a,i) || ScopedSkySupport.candidate(a,i) || ScopedPoisonSweeps.candidate(a,i) || SchoolZones.candidate(a,i) || ScopedMoldings.candidate(a,i) || HybridForms.candidate(a,i) || SlayerGravityCones.candidate(a,i) || SlayerSteps.candidate(a,i) || SlayerCoatings.candidate(a,i) || SlayerZones.candidate(a,i) || SlayerBursts.candidate(a,i) || SlayerLines.candidate(a,i) || SlayerSlams.candidate(a,i) || SlayerRushes.candidate(a,i) || SlayerHolds.candidate(a,i) || SlayerChannels.candidate(a,i) || SlayerVolley.candidate(a,i) || DragonContact.candidate(a,i) || SlayerArms.candidate(a,i) || SchoolWards.candidate(a,i);
        };
    }
    static boolean allows(Mob a,ManasSkillInstance i,AciApi.Adapter mode){
        if(mode instanceof NightmareBanishmentChannels b)return b.eligible(a,a.getTarget(),i);
        if(mode instanceof NightmareChargedReleases charged)return charged.eligible(a,a.getTarget(),i);
        if(mode instanceof NightmareThresholdChants chant)return chant.eligible(a,a.getTarget(),i);
        if(mode instanceof ScopedInscribedBursts r)return r.eligible(a,r.select(a,i),i);
        if(mode==ScopedPlantTrap.INPUT)return ScopedPlantTrap.candidate(a,i);
        if(mode instanceof ScopedSoulAttacks r)return r.eligible(a,a.getTarget(),i);
        if(mode instanceof ScopedProjection p)return p.eligible(a,a.getTarget(),i);
        if(mode instanceof ScopedBlasterPress blaster)return blaster.eligible(a,a.getTarget(),i);
        if(mode instanceof ScopedHuntPress hunt)return hunt.eligible(a,a.getTarget(),i);
        if(mode instanceof ScopedCreationRocks rock)return rock.eligible(a,a.getTarget(),i);
        if(mode instanceof ScopedElectricSpear)return mode==ScopedElectricSpear.adapter(i)&&ScopedElectricSpear.candidate(a,i);
        if(mode==ScopedDivineSaiga.INPUT)return ScopedDivineSaiga.candidate(a,i);
        if(mode instanceof ScopedStarvedCorrosion)return ScopedStarvedCorrosion.candidate(a,i);
        if(mode==ScopedZombieBreath.INPUT)return ScopedZombieBreath.candidate(a,i);
        if(mode==ScopedTuskNails.INPUT)return ScopedTuskNails.candidate(a,i);
        if(mode==ScopedSunCircle.INPUT)return ScopedSunCircle.candidate(a,i);
        if(mode==ScopedExterminateRay.INPUT)return ScopedExterminateRay.candidate(a,i);
        if(mode==ScopedHatefulShiver.INPUT)return ScopedHatefulShiver.candidate(a,i);
        if(mode==ScopedZinthosMeditation.INPUT)return ScopedZinthosMeditation.candidate(a,i);
        if(mode==ScopedChainExplosion.INPUT)return ScopedChainExplosion.candidate(a,i);
        if(mode==ScopedSwipe.INPUT)return ScopedSwipe.candidate(a,i);
        if(mode==ScopedPiercingBlood.INPUT)return ScopedPiercingBlood.candidate(a,i);
        if(mode instanceof NativeRecoveryPulses)return NativeRecoveryPulses.candidate(a,i);
        if(mode==SpiritStagSolarBeam.INPUT)return SpiritStagSolarBeam.candidate(a,i);
        if(mode==SpiritStagSolarWave.INPUT)return SpiritStagSolarWave.candidate(a,i);
        if(mode==AquaFrogRain.INPUT)return AquaFrogRain.candidate(a,i);
        if(mode==GravityStep.INPUT)return GravityStep.candidate(a,i);
        if(mode==FlameBreathChannel.WIND)return DaemonWindGuard.ready(a,i);
        if(mode==FlameBreathChannel.FIREBREAK)return SerpentFireBreak.ready(a,i);
        if(mode==ScopedSharedFlameBreath.INPUT)return ScopedSharedFlameBreath.ready(a,i);
        if(mode==FlameBreathChannel.COUNTER)return SalamanderFlameCounter.ready(a,i);
        if(MysticismBreathRoutes.tracked(mode))return mode==MysticismBreathRoutes.adapter(i)&&MysticismBreathRoutes.ready(a,i);
        if(mode==IntrinsicBreaths.INPUT)return IntrinsicBreaths.ready(a,i);
        if(mode==FlameBreathChannel.SPIRITUAL)return SalamanderFireBreath.ready(a,i);
        if(mode==GnomeEarthJail.INPUT)return GnomeEarthJail.candidate(a,i);
        if(mode==GnomeStorm.INPUT)return GnomeStorm.starting(a,i);
        if(mode==BatSonicPress.INPUT)return BatSonicPress.candidate(a,i);
        if(mode==SerpentWindRepel.INPUT)return SerpentWindRepel.candidate(a,i);
        if(DirectVoiceCannon.tracked(mode)&&BladeTigerVoice.candidate(a,i))return true;
        if(mode==WingedCatCover.INPUT)return WingedCatCover.candidate(a,i);
        if(mode==WingedCatBlink.INPUT)return WingedCatBlink.candidate(a,i);
        if(mode==GnomeEarthSpikes.INPUT)return GnomeEarthSpikes.candidate(a,i);
        if(mode==SalamanderFireRay.INPUT)return SalamanderFireRay.candidate(a,i);
        if(ArcaneRecovery.routed(mode))return mode==ArcaneRecovery.adapter(i)&&ArcaneRecovery.candidate(a,i);
        if(AscensionBlood.routed(mode))return mode==AscensionBlood.adapter(i)&&AscensionBlood.candidate(a,i);
        if(AscensionLight.routed(mode))return mode==AscensionLight.adapter(i)&&AscensionLight.candidate(a,i);
        if(MysticismGravity.routed(mode))return MysticismGravity.candidate(a,i);
        if(AntidoteCast.routed(mode))return AntidoteCast.candidate(a,i);
        if(HydraulicCast.routed(mode))return HydraulicCast.candidate(a,i);
        if(ProcessorOverclock.routed(mode))return ProcessorOverclock.candidate(a,i);
        if(mode==GiantBatDrain.INPUT)return GiantBatDrain.eligible(a,i);
        if(mode==ScopedCometAzur.INPUT)return ScopedCometAzur.candidate(a,i);
        if(mode instanceof ScopedSpiritUnion union)return union.eligible(a,a,i);
        if(mode==ScopedSlothRest.INPUT)return ScopedSlothRest.candidate(a,i);
        if(mode==ScopedMysticCounter.INPUT)return ScopedMysticCounter.candidate(a,i);
        if(mode==ScopedCaptivator.UNVEIL)return mode.eligible(a,a.getTarget(),i);
        if(mode==ScopedMysticFixation.INPUT)return ScopedMysticFixation.candidate(a,i);
        if(mode==SpiderCarapace.INPUT)return SpiderCarapace.candidate(a,i);
        if(mode==WaterOrb.INPUT)return WaterOrb.candidate(a,i);
        if(mode==SlimeDigestion.INPUT)return SlimeDigestion.candidate(a,i);
        if(mode==FaunaBodyArmor.INPUT)return FaunaBodyArmor.candidate(a,i);
        if(mode==OriginsHeldFields.INPUT||OriginsHeldFields.heroInput(mode))return mode==OriginsHeldFields.input(i)&&OriginsHeldFields.candidate(a,i);
        if(mode instanceof ScopedHazyPetals r)return r==ScopedHazyPetals.adapter(i)&&ScopedHazyPetals.candidate(a,i);
        if(mode instanceof ScopedNativeBladeDashes r)return r==ScopedNativeBladeDashes.adapter(i)&&ScopedNativeBladeDashes.candidate(a,i);
        if(mode==ScopedFoxHellSniper.INPUT)return ScopedFoxHellSniper.candidate(a,i);
        if(mode==ScopedCoreThunder.INPUT)return ScopedCoreThunder.candidate(a,i);
        if(mode instanceof ScopedCoreMusician music)return music.eligible(a,a.getTarget(),i);
        if(mode instanceof ScopedNativeShields r)return r==ScopedNativeShields.adapter(i)&&ScopedNativeShields.candidate(a,i);
        if(mode==ScopedWindTornado.INPUT)return ScopedWindTornado.candidate(a,i);
        if(mode instanceof ScopedCoreBeams b)return b==ScopedCoreBeams.adapter(i)&&ScopedCoreBeams.candidate(a,i);
        if(mode instanceof ScopedDarknessPair d)return d==ScopedDarknessPair.adapter(i)&&ScopedDarknessPair.candidate(a,i);
        if(mode==ScopedTempoField.INPUT)return ScopedTempoField.candidate(a,i);
        if(mode==ScopedTimeAccelerate.INPUT)return ScopedTimeAccelerate.candidate(a,i);
        if(mode instanceof ScopedGracePulses g)return g.eligible(a,a.getTarget(),i);
        if(mode instanceof ScopedGraceZones g)return g==ScopedGraceZones.adapter(i)&&g.eligible(a,a.getTarget(),i);
        if(mode==ScopedIceEagles.INPUT)return ScopedIceEagles.candidate(a,i);
        if(mode instanceof ScopedLegacyIceDragon r)return r==ScopedLegacyIceDragon.adapter(i)&&r.eligible(a,a.getTarget(),i);
        if(mode==ScopedCoreCube.INPUT)return ScopedCoreCube.candidate(a,i);
        if(mode==ScopedChargedFlight.INPUT)return ScopedChargedFlight.candidate(a,i);
        if(mode instanceof ScopedLavaAssault r)return r.eligible(a,a.getTarget(),i);
        if(mode instanceof ScopedCoreFlight r)return r.eligible(a,a.getTarget(),i);
        if(mode==ScopedDarkChi.INPUT)return ScopedDarkChi.INPUT.eligible(a,a.getTarget(),i);
        if(mode==ScopedDevour.INPUT)return ScopedDevour.INPUT.eligible(a,a.getTarget(),i);
        if(mode==ScopedHaemalCrown.INPUT)return ScopedHaemalCrown.INPUT.eligible(a,a.getTarget(),i);
        if(mode==ScopedCrimsonThorns.INPUT)return ScopedCrimsonThorns.INPUT.eligible(a,a.getTarget(),i);
        if(mode instanceof ScopedBloodTechniques b)return b==ScopedBloodTechniques.adapter(i)&&ScopedBloodTechniques.candidate(a,i);
        if(mode instanceof ScopedDualDragonForms c)return c==ScopedDualDragonForms.adapter(i)&&ScopedDualDragonForms.candidate(a,i);
        if(mode==ScopedSearchEnemy.INPUT)return ScopedSearchEnemy.candidate(a,i);
        if(mode instanceof ScopedCoreClouds c)return c==ScopedCoreClouds.adapter(i)&&ScopedCoreClouds.candidate(a,i);
        if(mode instanceof ScopedNativeCleaves s)return s==ScopedNativeCleaves.adapter(i)&&ScopedNativeCleaves.candidate(a,i);
        if(mode instanceof ScopedCoreSpikes s)return s==ScopedCoreSpikes.adapter(i)&&ScopedCoreSpikes.candidate(a,i);
        if(mode instanceof ScopedFireWalls f)return f==ScopedFireWalls.adapter(i)&&ScopedFireWalls.candidate(a,i);
        if(mode==ScopedAscensionDisintegration.INPUT)return ScopedAscensionDisintegration.candidate(a,i);
        if(mode instanceof ScopedAscensionHalo h)return h==ScopedAscensionHalo.adapter(i)&&h.eligible(a,a.getTarget(),i);
        if(mode==OriginsSpiritCoat.INPUT)return OriginsSpiritCoat.ready(a,i);
        if(mode==XzsHeatBlade.INPUT)return XzsHeatBlade.candidate(a,i);
        if(mode==ScopedKindness.INPUT)return ScopedKindness.candidate(a,i);
        if(mode==ScopedSoulPatience.INPUT)return ScopedSoulPatience.candidate(a,i);
        if(mode==XzsIceHail.INPUT)return XzsIceHail.candidate(a,i);
        if(mode==XzsSovereignRays.INPUT)return XzsSovereignRays.candidate(a,i);
        if(mode==StarlightCones.INPUT)return StarlightCones.candidate(a,i);
        if(mode==StagnatorPulse.INPUT)return StagnatorPulse.candidate(a,i);
        if(mode==MysticPulse.INPUT)return MysticPulse.candidate(a,i);
        if(NightmareMagicShield.routed(mode))return NightmareMagicShield.candidate(a,i);
        if(IsolatedTaunt.routed(mode))return IsolatedTaunt.candidate(a,i);
        if(MultilayerSelfCast.routed(mode))return MultilayerSelfCast.candidate(a,i);
        if(EngorgerCharge.routed(mode))return EngorgerCharge.candidate(a,i);
        if(CursedPoisonCast.routed(mode))return CursedPoisonCast.candidate(a,i);
        if(AddonPressLanes.routed(mode))return AddonPressLanes.candidate(a,i);
        if(ProjectileSpells.fieldSalvo(a,i))return mode==ProjectileSpells.adapter(i);
        if(ScopedFields.tracked(mode))return mode==ScopedFields.adapter(i)&&ScopedFields.candidate(a,i);
        if(SlayerMarks.delayed(mode))return SlayerMarks.candidate(a,i);
        if(mode instanceof HybridForms)return mode==HybridForms.adapter(i)&&HybridForms.candidate(a,i);
        if(mode==ScopedFrostBlizzard.INPUT)return ScopedFrostBlizzard.candidate(a,i);
        if(mode==ScopedTrueDragonFreezingBreath.INPUT)return ScopedTrueDragonFreezingBreath.candidate(a,i);
        if(mode==ScopedWhiteFlame.INPUT)return ScopedWhiteFlame.candidate(a,i);
        if(mode==ScopedStarfallRush.INPUT)return ScopedStarfallRush.candidate(a,i);
        if(mode instanceof ScopedVoidRoutes r)return r==ScopedVoidRoutes.adapter(i)&&r.candidate(a,i);
        if(mode instanceof ScopedKyuremPulse r)return r.candidate(a,i);
        if(mode==SchoolControl.INPUT)return SchoolControl.candidate(a,i);
        if(mode==ScopedNativeMindPress.INPUT)return ScopedNativeMindPress.candidate(a,i);
        if(mode==ScopedMarionette.INPUT)return ScopedMarionette.candidate(a,i);
        if(mode==ScopedNativeDominance.INPUT)return ScopedNativeDominance.candidate(a,i);
        if(mode instanceof ScopedNightmareBodies r)return r==ScopedNightmareBodies.adapter(i)&&ScopedNightmareBodies.candidate(a,i);
        if(mode instanceof ScopedAddonRadial r)return r==ScopedAddonRadial.adapter(i)&&ScopedAddonRadial.candidate(a,i);
        if(mode==ScopedNativeGrowth.INPUT)return ScopedNativeGrowth.candidate(a,i);
        if(mode==SchoolBursts.INPUT)return SchoolBursts.candidate(a,i);
        if(mode==SchoolShots.INPUT)return SchoolShots.candidate(a,i);
        if(mode==ScopedChantedSteel.INPUT)return ScopedChantedSteel.candidate(a,i);
        if(mode instanceof ScopedMerlinPress)return ScopedMerlinPress.candidate(a,i);
        if(mode instanceof ScopedNightmareHybrids h)return h==ScopedNightmareHybrids.adapter(i)&&ScopedNightmareHybrids.candidate(a,i);
        if(mode==ScopedIronDragonSword.Input.INPUT)return ScopedIronDragonSword.Input.INPUT.eligible(a,a.getTarget(),i);
        if(mode instanceof ScopedCoreIsolation)return mode==ScopedCoreIsolation.adapter(i)&&ScopedCoreIsolation.candidate(a,i);
        if(mode instanceof ScopedFoxSpecialties q)return ScopedFoxSpecialties.candidate(q,a,i);
        if(mode==ScopedHiddenVoid.INPUT)return ScopedHiddenVoid.candidate(a,i);
        if(mode instanceof ScopedFurnaceRecovery)return mode==ScopedFurnaceRecovery.adapter(i)&&ScopedFurnaceRecovery.candidate(a,i);
        if(mode instanceof NightmareStatePress r)return r==NightmareStatePress.adapter(i)&&NightmareStatePress.candidate(a,i);
        if(mode instanceof ScopedEarnedPress)return mode==ScopedEarnedPress.adapter(i)&&ScopedEarnedPress.candidate(a,i);
        if(mode instanceof ScopedLilithRestoration)return mode==ScopedLilithRestoration.adapter(i)&&ScopedLilithRestoration.candidate(a,i);
        if(mode instanceof ScopedLawCleanse)return ScopedLawCleanse.adapter(i)==mode&&ScopedLawCleanse.candidate(a,i);
        if(mode==ScopedThunderCoat.INPUT)return ScopedThunderCoat.adapter(i)==mode&&ScopedThunderCoat.candidate(a,i);
        if(mode==ScopedThunderOrb.INPUT)return ScopedThunderOrb.adapter(i)==mode&&ScopedThunderOrb.candidate(a,i);
        if(mode==ScopedMysticCorroder.INPUT)return ScopedMysticCorroder.candidate(a,i);
        if(mode==ScopedNativeSelfStance.BUTCHER)return ScopedNativeSelfStance.candidate(a,i);
        if(mode==ScopedMysticHarden.INPUT)return ScopedMysticHarden.candidate(a,i);
        if(mode==ScopedMysticConstantHealth.INPUT)return ScopedMysticConstantHealth.candidate(a,i);
        if(mode==ScopedPrismaticFracture.INPUT)return ScopedPrismaticFracture.candidate(a,i);
        if(mode==ScopedNativeLightVolley.SOLAR)return ScopedNativeLightVolley.candidate(a,i);
        if(mode instanceof ScopedChargeLances)return ScopedChargeLances.adapter(i)==mode&&ScopedChargeLances.candidate(a,i);
        if(mode instanceof ScopedNativeSevererBlade b)return b==ScopedNativeSevererBlade.adapter(i)&&ScopedNativeSevererBlade.candidate(a,i);
        if(mode==ScopedWoeHeavyHeart.INPUT)return ScopedWoeHeavyHeart.candidate(a,i);
        if(mode==ScopedWrathReactor.INPUT)return ScopedWrathReactor.candidate(a,i);
        if(mode==ScopedMurderer.INPUT)return ScopedMurderer.candidate(a,a.getTarget(),i);
        if(mode instanceof ScopedNativeMegiddo)return ScopedNativeMegiddo.candidate(a,i);
        if(mode==ScopedLiquidizePillar.INPUT)return ScopedLiquidizePillar.candidate(a,i);
        if(mode==ScopedRisingDragon.INPUT)return ScopedRisingDragon.candidate(a,i);
        if(mode==ScopedCrystalPillar.INPUT)return ScopedCrystalPillar.candidate(a,i);
        if(mode==ScopedHeavenDrop.INPUT)return ScopedHeavenDrop.candidate(a,i);
        if(mode==ScopedSwordHorn.INPUT)return ScopedSwordHorn.candidate(a,i);
        if(mode instanceof ScopedCorpseRites)return ScopedCorpseRites.candidate(a,i);
        if(mode==ScopedNuclearCollapse.INPUT)return ScopedNuclearCollapse.candidate(a,i);
        if(mode==ScopedNuclearFlame.INPUT)return ScopedNuclearFlame.candidate(a,i);
        if(mode==ScopedStickyCharge.INPUT)return ScopedStickyCharge.candidate(a,i);
        if(mode==ScopedBlastStep.INPUT)return ScopedBlastStep.candidate(a,i);
        if(mode==ScopedSkyDash.INPUT)return ScopedSkyDash.candidate(a,i);
        if(mode==ScopedShadowBinding.INPUT)return ScopedShadowBinding.candidate(a,i);
        if(mode==ScopedMentalTaunt.INPUT)return ScopedMentalTaunt.candidate(a,i);
        if(mode==ScopedBrilliantFlame.INPUT)return ScopedBrilliantFlame.candidate(a,i);
        if(mode==ScopedMeltdownerBeam.INPUT)return ScopedMeltdownerBeam.candidate(a,i);
        if(mode==ScopedChainReaction.INPUT)return ScopedChainReaction.candidate(a,i);
        if(mode==ScopedAnnihilationBloom.INPUT)return ScopedAnnihilationBloom.candidate(a,i);
        if(mode instanceof ScopedKillingArts)return ScopedKillingArts.adapter(i)==mode&&ScopedKillingArts.candidate(a,i);
        if(mode==ScopedSwallowReturn.INPUT)return ScopedSwallowReturn.candidate(a,i);
        if(mode==ScopedTriskelionPurification.INPUT)return ScopedTriskelionPurification.adapter(i)==mode&&ScopedTriskelionPurification.candidate(a,i);
        if(mode==ScopedBenediction.INPUT)return ScopedBenediction.adapter(i)==mode&&ScopedBenediction.candidate(a,i);
        if(mode==ScopedFireChantBeam.CANNON)return ScopedFireChantBeam.adapter(i)==mode&&ScopedFireChantBeam.candidate(a,i);
        if(mode instanceof ScopedArkTwin)return ScopedArkTwin.adapter(i)==mode&&ScopedArkTwin.candidate(a,i);
        if(mode instanceof ScopedMoonNightBlade)return ScopedMoonNightBlade.adapter(i)==mode&&ScopedMoonNightBlade.candidate(a,i);
        if(mode instanceof ScopedBattlewillMotion)return ScopedBattlewillMotion.adapter(i)==mode&&ScopedBattlewillMotion.candidate(a,i);
        if(mode instanceof ScopedBlackStorms)return ScopedBlackStorms.adapter(i)==mode&&ScopedBlackStorms.candidate(a,i);
        if(mode instanceof ScopedBlizzardFields)return ScopedBlizzardFields.adapter(i)==mode&&ScopedBlizzardFields.candidate(a,i);
        if(mode instanceof ScopedFlameJails)return ScopedFlameJails.adapter(i)==mode&&ScopedFlameJails.candidate(a,i);
        if(mode instanceof ScopedAspectualJails)return ScopedAspectualJails.adapter(i)==mode&&ScopedAspectualJails.candidate(a,i);
        if(mode instanceof ScopedTimedControl)return ScopedTimedControl.candidate(a,i);
        if(mode instanceof ScopedTennoPress)return ScopedTennoPress.candidate(a,i);
        if(ScopedCutShots.shape(i))return mode==ProjectileSpells.adapter(i)&&ScopedCutShots.candidate(a,i);
        if(ScopedAuraBullet.id(i))return mode==ProjectileSpells.adapter(i)&&ScopedAuraBullet.candidate(a,i);
        if(mode instanceof ScopedBattlewillHolds)return ScopedBattlewillHolds.candidate(a,i);
        if(mode instanceof ScopedBattlewill)return ScopedBattlewill.candidate(a,i);
        if(mode instanceof ScopedCoreRadial)return mode==ScopedCoreRadial.adapter(i)&&ScopedCoreRadial.candidate(a,i);
        if(GrimoireBursts.tracked(mode))return GrimoireBursts.candidate(a,i,mode.mode());
        if(mode==ScopedDragonLightning.INPUT)return ScopedDragonLightning.candidate(a,i);
        if(mode instanceof ScopedNightmareRadial rule)return rule==ScopedNightmareRadial.adapter(i)&&ScopedNightmareRadial.candidate(a,i);
        if(mode instanceof ScopedCommandment c)return c==ScopedCommandment.adapter(i)&&ScopedCommandment.candidate(a,i);
        if(mode==ScopedWoodFields.INPUT)return ScopedWoodFields.candidate(a,i);
        if(mode==ScopedRequip.INPUT)return ScopedRequip.candidate(a,i);
        if(mode==ScopedLumin.INPUT)return ScopedLumin.candidate(a,i);
        if(mode==ScopedPaper.INPUT)return ScopedPaper.candidate(a,i);
        if(mode instanceof ScopedTimeReactions r)return r==ScopedTimeReactions.adapter(i)&&ScopedTimeReactions.candidate(a,i);
        if(mode==ScopedTime.INPUT)return ScopedTime.candidate(a,i);
        if(mode instanceof ScopedSkySupport)return mode==ScopedSkySupport.adapter(i)&&ScopedSkySupport.candidate(a,i);
        if(SnakeEyeChannel.tracked(mode))return SnakeEyeChannel.pinnedCandidate(a,i);
        if(mode==ScopedCoreInstantMove.INPUT)return ScopedCoreInstantMove.candidate(a,i);
        if(mode==ScopedForestStampede.INPUT)return ScopedForestStampede.candidate(a,i);
        if(mode instanceof ScopedOrpheusStrikes r)return r.candidate(a,i);
        if(mode==ScopedThousandCuts.INPUT)return ScopedThousandCuts.candidate(a,i);
        if(mode==ScopedNightmareCleaveBody.INPUT)return ScopedNightmareCleaveBody.candidate(a,i);
        if(mode instanceof ScopedBattlewillStrikes r)return r==ScopedBattlewillStrikes.adapter(i)&&ScopedBattlewillStrikes.candidate(a,i);
        if(NightmaresQueuedFields.experiment(mode))return mode==NightmaresQueuedFields.experiment(i)&&NightmaresQueuedFields.candidate(a,i);
        if(mode==ScopedPoisonSweeps.INPUT)return ScopedPoisonSweeps.candidate(a,i);
        if(mode==SchoolZones.INPUT)return SchoolZones.candidate(a,i);
        if(mode==ScopedMoldings.INPUT)return ScopedMoldings.candidate(a,i);
        if(mode==SlayerGravityCones.INPUT)return SlayerGravityCones.candidate(a,i);
        if(mode==SlayerSteps.INPUT)return SlayerSteps.candidate(a,i);
        if(mode==SlayerCoatings.INPUT)return SlayerCoatings.candidate(a,i);
        if(mode instanceof ScopedSoulOffense)return ScopedSoulOffense.candidate(a,i);
        if(mode==ScopedMolecularControl.INPUT)return ScopedMolecularControl.candidate(a,i);
        if(mode==ScopedEscapeAnchor.INPUT)return ScopedEscapeAnchor.candidate(a,i);
        if(mode==ScopedExplosionField.INPUT)return ScopedExplosionField.candidate(a,i);
        if(mode==ScopedMudHands.INPUT)return ScopedMudHands.candidate(a,i);
        if(mode==ScopedMagmaSurge.INPUT)return ScopedMagmaSurge.candidate(a,i);
        if(mode instanceof ScopedEarthConstructs)return ScopedEarthConstructs.candidate(a,i);
        if(mode instanceof ScopedNativeAuraVolleys)return ScopedNativeAuraVolleys.candidate(a,i);
        if(mode==SlayerZones.INPUT)return SlayerZones.candidate(a,i);
        if(mode==ScopedGravityGodOrbit.INPUT)return ScopedGravityGodOrbit.aim(a,a.getTarget(),i);
        if(mode==ScopedGravitySingularity.INPUT)return ScopedGravitySingularity.candidate(a,i);
        if(mode==ScopedDevilZeroth.INPUT)return ScopedDevilZeroth.candidate(a,i);
        if(mode==ScopedArcaneBeams.INPUT)return ScopedArcaneBeams.candidate(a,i);
        if(mode==ScopedSkyCyclones.INPUT)return ScopedSkyCyclones.candidate(a,i);
        if(mode==ScopedSlayerStrikeMarks.INPUT)return ScopedSlayerStrikeMarks.candidate(a,i);
        if(mode==SlayerBursts.INPUT)return SlayerBursts.candidate(a,i);
        if(mode==SlayerLines.INPUT)return SlayerLines.candidate(a,i);
        if(mode==SlayerSlams.INPUT)return SlayerSlams.candidate(a,i);
        if(mode==SlayerRushes.INPUT)return SlayerRushes.candidate(a,i);
        if(mode==SlayerHolds.INPUT)return SlayerHolds.candidate(a,i);
        if(mode==DemonChannels.INPUT)return DemonChannels.candidate(a,i);
        if(mode==DragonDashes.INPUT)return DragonDashes.candidate(a,i);
        if(mode==SlayerChannels.INPUT)return SlayerChannels.candidate(a,i);
        if(mode instanceof SlayerVolley)return mode==SlayerVolley.adapter(i) && SlayerVolley.candidate(a,i);
        if(mode instanceof DragonContact)return mode==DragonContact.adapter(i) && DragonContact.candidate(a,i);
        if(mode==SlayerArms.INPUT)return SlayerArms.candidate(a,i);
        if(mode instanceof NativeRestraint)return mode==NativeRestraint.adapter(i) && NativeRestraint.candidate(a,i);
        if(mode instanceof SpatialRecovery)return mode==SpatialRecovery.adapter(i) && SpatialRecovery.candidate(a,i);
        var ward=FieldWards.adapter(i);
        if(ward!=null && mode==ward) return FieldWards.candidate(a,i);
        var direct=FieldMagic.adapter(i);
        if (direct!=null) return mode==direct.input(i) && FieldMagic.candidate(a,i);
        if (NightmaresSupport.allowsSupport(a,i,mode) || LearnedFamilies.fieldAdapter(a,i,mode)) return true;
        return switch(mode.role()){
            case DAMAGE -> (mode == OppressorPress.BLEVE && oppressorCaster(a,i))
                || (mode == SpiritPulse.INPUT && spiritPulse(a,i)
                    || mode.projectile()&&(projectile(a,i,mode.mode())||mode.pressed()&&blade(a,i,mode.mode())))
                || (FlameBreathChannel.tracked(mode)&&flame(a,i,mode.mode()));
            case HEAL -> (spiritHealer(a,i) && mode.mode()==0 && AdvancedAdapters.get(i).contains(mode))
                || (mode == ChefSelfHeal.INVIGORATE && invigorateCaster(a,i))
                || (mode == ChefSelfHeal.INPUT && chefCaster(a,i))
                || healer(a,i,mode.mode())||asmodeus(a,i,mode.mode())
                || (mode == NativeRecoveryCast.adapter(i) && nativeRecovery(a,i));
            case CONTROL -> (mode == OppressorPress.OPPRESS && oppressorCaster(a,i))
                || ((mode.mode()==0 || mode.mode()==1) && displacementCaster(a,i)
                    && AdvancedAdapters.get(i).contains(mode))
                || (mode == NativeMentalCast.adapter(i) && mentalCast(a,i));
            case BUFF -> (mode==DemonicPower.INPUT && DemonicPower.ready(a,i))
                || (SchoolWards.candidate(a,i) && NightmaresSupport.schoolAdapter(mode))
                || (mode == GuardianWall.INPUT && wallCaster(a,i))
                || (fieldSteel(a,i) && mode.mode()==0 && AdvancedAdapters.get(i).contains(mode))
                || (mode instanceof ReactiveWard && wardCaster(a,i))
                || (StrengthPress.tracked(mode)&&strength(a,i,mode.mode()))
                || (NativeSelfEffectPress.tracked(mode)&&fortuna(a,i,mode.mode()))
                || (NativeSelfEffectPress.elementalAdapter(mode) && ElementalForms.eligible(a,Combat.currentHostile(a),i))
                || (NativeSelfEffectPress.excitationAdapter(mode) && excitation(a,i))
                || (AdvancedAdapters.divineBerserker(mode)&&divineBerserker(a,i,mode.mode()))
                || (mode == AdvancedAdapters.TRANSFORM && AdvancedAdapters.canTransform(a,i))
                || (mode == NativeCombatArts.adapter(i) && combatArt(a,i))
                || (NativeAdapters.barrier(mode)&&barrier(a,i,mode.mode()))
                || (mode.mode() == 0 && approachInvisibility(a,i) && mode == NativeAdapters.get(i))
                || (mode.mode() == 0 && wildSupport(a,i) && mode == NativeAdapters.get(i))
                || (enhancement(a,i,mode.mode()) && mode == NativeAdapters.get(i) && Combat.currentHostile(a) != null)
                || (mode == AdvancedAdapters.uniqueBuff(i) && baseUniqueBuff(a,i))
                || (UltimateAdapters.urielBarrier(mode) && stagedUrielBarrier(a,i))
                || (UltimateAdapters.foxCleanse(mode) && stagedFoxCleanse(a,i));
            default -> false;
        };
    }
    private static String id(ManasSkillInstance i){return i.getSkillId()==null?"":i.getSkillId().toString();}
    private static boolean exactPackZombie(Mob actor,ManasSkillInstance skill,int expectedModes) {
        return Settings.verifiedDefaults && !Settings.legacyNativeAdapters && actor.getClass()==Zombie.class
            && Combat.owner(actor)==null && !skill.isTemporarySkill() && !skill.shouldRemove()
            && !skill.isMastered(actor) && skill.getModes()==expectedModes && !StockCastOwnership.blocksAci(actor)
            && (OfflinePackProjectileProfile.matches()||CombinedReflectionProfile.enablesExactZombieLane(actor,skill));
    }
    static boolean aspectualActor(Mob actor,ManasSkillInstance skill){
        var type=ProjectileSpells.aspectualShape(skill);
        return type!=0 && Settings.aspectualProjectiles && Settings.verifiedDefaults && !Settings.legacyNativeAdapters
            && actor.getClass()==Zombie.class && !actor.isBaby() && !actor.isPassenger() && !actor.isVehicle()
            && !actor.isUsingItem() && !actor.isSleeping() && !actor.isNoAi()
            && !skill.isTemporarySkill() && !skill.shouldRemove() && !skill.isToggled()
            && skill.getMastery()>=0 && !skill.isMastered(actor) && Combat.owner(actor)==null
            && !StockCastOwnership.blocksAci(actor)
            && (PlainCoreInstall.MATCH_250 || OfflinePackProjectileProfile.matches());
    }
    static boolean projectile(Mob a,ManasSkillInstance i,int mode){
        if (mode==0&&WaterOrb.cutterSpecies(a,i))return WaterOrb.cutterReady(a,i);
        if (ProjectileSpells.aspectualShape(i)!=0) return mode==0 && ProjectileSpells.aspectualCast(a,i);
        if (mode==0 && ProjectileSpells.fieldSalvo(a,i))return true;
        if(SerpentWindBlade.lane(a,i))return mode==0&&SerpentWindBlade.candidate(a,i);
        if (isWindProjectile(i)) return mode == 0 && windProjectile(a, i);
        var expected=PROJECTILES.get(id(i));var type=a.getClass().getName();
        if (mode==0&&Settings.skeletonProjectiles
            &&a.getClass()==net.minecraft.world.entity.monster.Skeleton.class
            &&(id(i).equals("tensura:fire_bolt")||id(i).equals("tensura:water_cutter"))
            &&expected!=null&&expected.equals(i.getSkill().getClass().getName())
            &&i.getModes()==1&&Combat.owner(a)==null&&Settings.verifiedDefaults
            &&!i.isMastered(a)&&!StockCastOwnership.blocksAci(a)
            &&OfflinePackProjectileProfile.matches()) return true;
        if(mode==0 && expected!=null && expected.equals(i.getSkill().getClass().getName())
                && exactPackZombie(a,i,1))return true;
        return mode==0&&expected!=null&&expected.equals(i.getSkill().getClass().getName())
            &&(type.equals("net.minecraft.world.entity.monster.Zombie")||type.equals(NATIVE+"LizardmanEntity")&&id(i).equals("tensura:acid_shell"))
            &&!Install.MATCH.fox()&&verifiedProjectileStack(a,i);
    }
    static boolean isWindProjectile(ManasSkillInstance skill) {
        Class<?> type = skill.getSkill().getClass();
        return switch (id(skill)) {
            case "tensura:wind_blade" -> type == WindBladeMagic.class;
            case "tensura:wind_cutter" -> type == WindCutterMagic.class;
            default -> false;
        };
    }

    private static boolean windProjectile(Mob actor, ManasSkillInstance skill) {
        if (actor.getClass() == Zombie.class) {
            if (Combat.owner(actor) != null || skill.getModes() != 1
                    || !PlainCoreInstall.MATCH_250 || !verified(actor, skill)) return false;
        } else if (!fieldCast(actor,skill)) return false;
        return windRequirements(actor,skill);
    }

    private static boolean windRequirements(Mob actor, ManasSkillInstance skill) {
        double warp = actor.getAttributeValue(TensuraAttributes.WARP_SHOT);
        if (!Double.isFinite(warp) || warp > 0) return false;
        if (skill.getSkill() instanceof WindBladeMagic blade) {
            var spirit = TensuraStorages.getSpiritFrom(actor);
            var level = spirit == null ? null : spirit.getSpiritLevel(Element.WIND);
            return level != null && level.compareTo(blade.getLevel()) >= 0;
        }
        return true;
    }

    static boolean flame(Mob a,ManasSkillInstance i,int mode){
        return mode==0&&FlameBreathChannel.exact(i)
            &&a.getClass().getName().equals(NATIVE+"LizardmanEntity")
            &&a instanceof io.github.manasmods.tensura.entity.monster.LizardmanEntity l&&l.getCurrentEvolutionState()>0
            &&!Install.MATCH.nightmare()&&!Install.MATCH.fox()&&verified(a,i);
    }
    static boolean blade(Mob a,ManasSkillInstance i,int mode){
        var type=a.getClass().getName();
        return mode==0&&ProjectileSpells.commonBlade(i)&&i.getModes()==1
            &&(type.equals(NATIVE+"GoblinEntity")||type.equals(NATIVE+"OrcEntity"))
            &&!Install.MATCH.fox()&&verified(a,i);
    }
    static boolean strength(Mob a,ManasSkillInstance i,int mode){
        if(mode==0&&(GuardianStrength.natural(a,i,false)||OrcLordStrength.ready(a,i)))return true;
        var type=a.getClass().getName();
        return mode==0&&id(i).equals("tensura:strength")&&StrengthPress.exact(i)
            &&(type.equals(NATIVE+"GoblinEntity")||type.equals(NATIVE+"LizardmanEntity"))
            &&!Install.MATCH.fox()&&verified(a,i);
    }
    // These self casts require a real mob fight. Do not substitute a nearby owner or
    // treat an unloaded owner as a wild caster. The held path also pins the owner UUID.
    static boolean resistanceProfile() {
        return PlainCoreInstall.MATCH_250 || OfflinePackProjectileProfile.matches() && StockCastOwnership.pinnedPair();
    }
    static boolean swordFighter(Mob actor, ManasSkillInstance skill) {
        return fieldFighter(actor,skill) || (Settings.packArts && OfflinePackProjectileProfile.matches()
            && packFighter(actor,skill,true) && fieldSpecies(actor));
    }
    static boolean combatArt(Mob actor, ManasSkillInstance skill) {
        if (!Settings.nativeCombatArts || skill.isTemporarySkill() || actor.isUsingItem()
                || NativeCombatArts.adapter(skill) == null) return false;
        return fieldFighter(actor, skill) || (Settings.packArts && !Settings.legacyNativeAdapters
            && packFighter(actor,skill,true));
    }

    private static final class NativePair {
        static final boolean PINNED=check();
        private static boolean check(){
            try {
                return NightmareDiscovery.hasDigest("tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                    && NightmareDiscovery.hasDigest("manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d");
            } catch (IOException|GeneralSecurityException|RuntimeException|LinkageError ex){return false;}
        }
    }
    static boolean pinnedCore(){return NativePair.PINNED;}
    static boolean companionFighter(Mob actor, ManasSkillInstance skill) {
        return Combat.owner(actor)==null && packFighter(actor,skill);
    }
    static boolean packFighter(Mob actor, ManasSkillInstance skill) {
        return packFighter(actor,skill,false);
    }
    private static boolean packFighter(Mob actor, ManasSkillInstance skill, boolean checkedArt) {
        if (checkedArt ? NativeCombatArts.adapter(skill)==null : skill.getModes()!=1) return false;
        return packActor(actor,skill);
    }
    private static boolean packActor(Mob actor, ManasSkillInstance skill) {
        return packActor(actor,skill,false);
    }
    static boolean makerActor(Mob actor,ManasSkillInstance skill){
        return MakerRoutes.enabled(skill) && skill.getModes()==1 && extendedActor(actor,skill);
    }
    static boolean zoneFighter(Mob actor,ManasSkillInstance skill) {
        if(!Settings.fieldZones||Settings.legacyNativeAdapters||!pinnedCore()
            ||skill.isTemporarySkill()||skill.shouldRemove()||actor.isUsingItem()||actor.isSleeping()||actor.isNoAi()
            ||!(Combat.currentHostile(actor) instanceof Mob target)||actor.getTarget()!=target
            ||!fieldOpponent(actor,target)||!NativeOwnership.singleOwnerLane(actor,target,Combat.owner(actor)))return false;
        return fieldFighter(actor,skill)||extendedActor(actor,skill);
    }
    static boolean expandedLanceActor(Mob actor,ManasSkillInstance skill){
        if(!Settings.expandedLances||Settings.legacyNativeAdapters||!pinnedCore()
            ||skill.isTemporarySkill()||skill.shouldRemove()||actor.isUsingItem()||actor.isSleeping()||actor.isNoAi()
            ||!(Combat.currentHostile(actor) instanceof Mob target)||actor.getTarget()!=target
            ||actor.distanceToSqr(target)>144||!fieldOpponent(actor,target)
            ||!NativeOwnership.singleOwnerLane(actor,target,Combat.owner(actor)))return false;
        return fieldFighter(actor,skill)||extendedActor(actor,skill);
    }
    static boolean extendedActor(Mob actor,ManasSkillInstance skill) {
        if(!packActor(actor,skill,true))return false;
        var foe=Combat.currentHostile(actor);
        return foe!=null && actor.getTarget()==foe && NativeOwnership.singleOwnerLane(actor,foe,Combat.owner(actor));
    }
    private static boolean packActor(Mob actor, ManasSkillInstance skill,boolean extended) {
        boolean wild=extended && (actor.getClass()==BarghestEntity.class || actor.getClass()==GiantBearEntity.class
                || actor.getClass()==HornedBearEntity.class);
        if (!Settings.verifiedDefaults || !pinnedCore() || !StockCastOwnership.pinnedPair()
                || NativeOrigins.changing(actor)
                || (!wild && !fieldSpecies(actor)) || !(actor instanceof TamableAnimal tame)
                || actor.isBaby() || actor.isVehicle() || actor.isPassenger() || tame.isOrderedToSit()
                || actor.isShiftKeyDown() || actor.isNoAi() || actor.isSleeping() || actor.isUsingItem()
                || skill.isTemporarySkill() || skill.shouldRemove() || skill.isToggled()

                || !(skill.getMastery()>=0) || (!extended && skill.isMastered(actor))
                || StockCastOwnership.blocksAci(actor) || !Combat.ordinaryMovementMob(actor)) return false;
        var data=TensuraStorages.getExistenceFrom(actor);
        if(data==null || data.getTemporaryOwner()!=null || !(Combat.currentHostile(actor) instanceof Mob foe)
            || !fieldOpponent(actor,foe) || actor.distanceToSqr(foe)>144 || !actor.hasLineOfSight(foe))return false;
        var owner=Combat.owner(actor);
        if(wild && owner!=null)return false;
        if(owner==null)return !tame.isTame() && tame.getOwnerUUID()==null && data.getPermanentOwner()==null;
        var live=tame.getOwner();
        return tame.isTame() && owner.equals(tame.getOwnerUUID()) && live!=null && live!=foe
            && owner.equals(live.getUUID()) && live.isAlive() && !live.isRemoved() && !live.isSpectator()
            && live.level()==actor.level() && !live.isAlliedTo(foe) && !foe.isAlliedTo(live)
            && (data.getPermanentOwner()==null || owner.equals(data.getPermanentOwner()));
    
    }
    private static boolean fieldFighter(Mob actor, ManasSkillInstance skill) {
        return fieldSpecies(actor) && nativeFighter(actor,skill);
    }
    private static boolean fieldSpecies(Mob actor) {
        return (actor.getClass() == GoblinEntity.class || actor.getClass() == OrcEntity.class
            || actor.getClass() == LizardmanEntity.class
                && ((LizardmanEntity)actor).getCurrentEvolutionState() > 0);
    }

    static boolean spiritPulse(Mob actor, ManasSkillInstance skill) {
        return SpiritPulse.matches(skill) && !skill.isTemporarySkill() && skill.getMastery() >= 0
            && !skill.shouldRemove() && !actor.isUsingItem() && !actor.isSleeping() && !actor.isNoAi()
            && Combat.owner(actor) == null
            && (nativeFighter(actor,skill) || extendedSpiritPulse(actor,skill) || SpiritPulse.natural(actor,skill));
    }

    static boolean extendedSpiritPulse(Mob actor, ManasSkillInstance skill) {
        return Settings.intrinsicPulses && !Settings.legacyNativeAdapters && pinnedCore()
            && actor.getTarget() instanceof Mob foe && actor.distanceToSqr(foe)<=16
            && (fieldSpecies(actor)&&nativeFighter(actor,skill)||extendedActor(actor,skill))
            && Combat.owner(actor)==null && NativeOwnership.singleOwnerLane(actor,foe,null);
    }

    private static boolean nativeFighter(Mob actor, ManasSkillInstance skill) {
        return PlainCoreInstall.MATCH_250 && eligibleFighter(actor,skill);
    }

    private static boolean eligibleFighter(Mob actor, ManasSkillInstance skill) {
        if (!(actor instanceof TamableAnimal tame) || actor.isBaby() || actor.isPassenger()
                || actor.isVehicle() || tame.isOrderedToSit() || actor.isShiftKeyDown()
                || skill.isToggled() || !verified(actor,skill)
                || !(Combat.currentHostile(actor) instanceof Mob enemy) || !actor.canAttack(enemy)) return false;
        var data = TensuraStorages.getExistenceFrom(actor);
        if (data == null || data.getTemporaryOwner() != null) return false;
        var owner = Combat.owner(actor);
        if (owner == null) return !tame.isTame() && data.getPermanentOwner() == null;
        var live = tame.getOwner();
        return tame.isTame() && owner.equals(tame.getOwnerUUID())
            && (data.getPermanentOwner() == null || owner.equals(data.getPermanentOwner()))
            && live != null && owner.equals(live.getUUID()) && live.isAlive() && !live.isRemoved()
            && live.level() == actor.level() && !live.isSpectator() && live != enemy;
    }

    static boolean evolvedDragon(Mob actor, ManasSkillInstance skill) {
        return Settings.evolvedDragonMode && actor.getClass() == LizardmanEntity.class
            && ((LizardmanEntity)actor).getCurrentEvolutionState() > 0
            && (nativeFighter(actor,skill) || packArtFighter(actor,skill));
    }

    private static boolean packArtFighter(Mob actor,ManasSkillInstance skill) {
        return Settings.packArts && !Settings.legacyNativeAdapters && !NativeOrigins.changing(actor)
            && packFighter(actor,skill);
    }

    static boolean barrierCaster(Mob actor) {
        return Settings.nativeMobBarriers && (actor.getClass() == GoblinEntity.class
            || actor.getClass() == OrcEntity.class);
    }

    static boolean barrier(Mob actor, ManasSkillInstance skill, int mode) {
        if (barrierCaster(actor))
            return mode == 0 && NativeAdapters.barrierSkill(skill)
                && (nativeFighter(actor,skill) || packArtFighter(actor,skill));
        return mode == 0 && NativeAdapters.barrierSkill(skill)
            && actor.getClass() == net.minecraft.world.entity.monster.Zombie.class && Combat.owner(actor) == null
            && (PlainCoreInstall.MATCH || PlainCoreInstall.MATCH_250) && verified(actor, skill);
    }

    private static boolean enhancement(Mob actor, ManasSkillInstance skill, int mode) {
        if (mode != 0 || skill.getModes() != 1) return false;
        if (actor.getClass() != Zombie.class) return fieldEnhancement(actor, skill);
        Class<?> type = skill.getSkill().getClass();
        boolean nativeEnhancement = switch (id(skill)) {
            case "tensura:protection" -> type == ProtectionMagic.class;
            case "tensura:strength_aspectual" -> type == StrengthMagic.class;
            case "tensura:agility" -> type == AgilityMagic.class && !actor.hasEffect(MobEffects.DIG_SPEED);
            case "tensura:reinforcement" -> type == ReinforcementMagic.class && hasDamageableArmor(actor);
            default -> false;
        };
        return nativeEnhancement && Combat.owner(actor) == null && PlainCoreInstall.MATCH_250 && verified(actor, skill);
    }

    // Keep this opt-in lane independent of the old Zombie defaults and legacy adapters.
    // Native releases use self when unsneaking; the shared BUFF path rechecks that
    // state, same owner, skill instance, availability and cost through the cast.
    static boolean wallCaster(Mob actor, ManasSkillInstance skill) {
        return GuardianWall.matches(skill) && Combat.owner(actor)==null && !actor.isNoAi()
            && !actor.isSleeping() && !actor.isUsingItem() && Combat.ordinaryMovementMob(actor)
            && fieldFighter(actor,skill) && Combat.currentHostile(actor) instanceof Mob foe
            && fieldOpponent(actor,foe) && !foe.isInvulnerable() && actor.hasLineOfSight(foe)
            && actor.distanceToSqr(foe)<=36 && actor.getHealth()<=actor.getMaxHealth()*.75f;
    }

    private static boolean fieldEnhancement(Mob actor, ManasSkillInstance skill) {
        if (!Settings.fieldEnhancements || Settings.legacyNativeAdapters || skill.isTemporarySkill()
                || skill.shouldRemove() || !(skill.getMastery() >= 0)
                || !Combat.ordinaryMovementMob(actor) || actor.isUsingItem() || actor.isSleeping()
                || !(fieldFighter(actor,skill) || (Settings.packCasting && packFighter(actor,skill)))
                || !(Combat.currentHostile(actor) instanceof Mob foe)
                || !actor.hasLineOfSight(foe)) return false;
        double distanceSq = actor.distanceToSqr(foe);
        if (!(distanceSq <= 144)) return false;
        Class<?> type = skill.getSkill().getClass();
        return switch (id(skill)) {
            case "tensura:agility" -> type == AgilityMagic.class && distanceSq > 16
                && !actor.hasEffect(MobEffects.DIG_SPEED)
                && !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.WIND_PROTECTION));
            case "tensura:protection" -> type == ProtectionMagic.class && distanceSq <= 36;
            case "tensura:reinforcement" -> type == ReinforcementMagic.class && distanceSq <= 36
                && hasDamageableArmor(actor);
            default -> false;
        };
    }

    private static boolean hasDamageableArmor(Mob actor) {
        for (var item : actor.getArmorSlots()) {
            if (item.isDamageableItem()) return true;
        }
        return false;
    }

    private static boolean nativeRecovery(Mob actor, ManasSkillInstance skill) {
        if (NativeRecoveryCast.adapter(skill) == null) return false;
        if (actor.getClass() == Zombie.class) {
            return !id(skill).equals("tensura:healing") && Combat.owner(actor) == null
                && PlainCoreInstall.MATCH_250 && verified(actor, skill);
        }
        // Keep the existing self-only targeting and clear native ray requirement.
        // Yield to native item use and avoid paying against a severed health cap.
        return Settings.fieldRecovery && !Settings.legacyNativeAdapters && !skill.isTemporarySkill()
            && !actor.isUsingItem() && actor.getHealth() < .75f * actor.getMaxHealth()
            && (fieldFighter(actor,skill) || (Settings.packCasting && packFighter(actor,skill)
                && !SkillUtils.shouldCancelHealing(actor)))
            && ((io.github.manasmods.tensura.entity.template.PlayerLikeEntity)actor).shouldHeal()
            && io.github.manasmods.tensura.storage.effect.EffectStorage.getSeveranceMaxHealth(actor)
                == actor.getMaxHealth();
    }

    private static boolean mentalCast(Mob actor, ManasSkillInstance skill) {
        if (NativeMentalCast.adapter(skill) == null) return false;
        if (actor.getClass() != Zombie.class) return fieldCast(actor,skill);
        return Combat.owner(actor) == null && PlainCoreInstall.MATCH_250 && verified(actor,skill);
    }

    // Neither an elemental identity nor a configured species supplies a learned spell.
    // The contact and tick providers retain their own exact profile, skill and mode gates.
    // Additional bodies only for handlers that recheck the original actor and target at commit.
    // No skill grants, extra scheduling or implicit opt-in to another provider.
    static boolean fieldInput(Mob a,net.minecraft.world.entity.LivingEntity enemy,ManasSkillInstance i){
        if(!Settings.scopedFieldInputs||a==null||i==null||!(enemy instanceof Zombie t)||t.getClass()!=Zombie.class
            ||a.getClass()==GoblinEntity.class||!fieldSpecies(a)||!(a instanceof TamableAnimal tame)
            ||tame.isTame()||tame.getOwnerUUID()!=null||tame.isOrderedToSit()||a.isBaby()||t.isBaby()
            ||a.isVehicle()||a.isPassenger()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()
            ||a.hasInfiniteMaterials()||a.isInvulnerable()||t.isInvulnerable()||a.isNoAi()||t.isNoAi()
            ||!(a.level() instanceof net.minecraft.server.level.ServerLevel w)||!w.getServer().isSameThread()
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||i.getParentSkill()!=null||i.isSubInstance()
            ||i.isToggled()||i.isTemporarySkill()||i.shouldRemove()||!Double.isFinite(i.getMastery())||i.getMastery()<0D
            ||!pinnedCore()||!StockCastOwnership.pinnedPair()||!OfflinePackProjectileProfile.matches()
            ||Combat.operatorDisabled(a)||SpellcraftPriority.blocks(a)||StockCastOwnership.blocksAci(t)
            ||!ScopedNightmareSlotReactions.ordinary(a,t)||Combat.owner(a)!=null||!Combat.ordinaryMovementMob(a)
            ||!fieldOpponent(a,t)||Combat.currentHostile(a)!=t||!a.hasLineOfSight(t)
            ||w.players().stream().anyMatch(p->p.distanceToSqr(a)<=4096||p.distanceToSqr(t)<=4096))return false;
        var b=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(a);
        var data=TensuraStorages.getExistenceFrom(a);
        return b!=null&&b.getOwner()==a&&i.getOwningStorage()==b&&b.getSkill(i.getSkillId()).orElse(null)==i
            &&data!=null&&data.getPermanentOwner()==null&&data.getTemporaryOwner()==null&&data.getSleepModeTime()<=0;
    }
    // Keep the original actor gate separate. Require an operational stock chant veto
    // as well as the shared field checks at admission, payment and effect ownership.
    static boolean fieldAddonInput(Mob actor,Mob foe,ManasSkillInstance skill) {
        return Settings.scopedFieldAddonInputs && Settings.nativeSpellcraftPriority
            && !actor.getPersistentData().contains("trnightmare_taught_spells")
            && fieldInput(actor,foe,skill);
    }
    static boolean fieldResponseBody(Mob actor) {
        return Settings.scopedFieldResponses && actor.getClass()!=GoblinEntity.class && fieldSpecies(actor);
    }
    static boolean fieldResponseFighter(Mob actor,Mob target) {
        if(!fieldResponseBody(actor)||!(actor instanceof TamableAnimal tame)||tame.isOrderedToSit()
            ||tame.isTame()||tame.getOwnerUUID()!=null||Combat.owner(actor)!=null
            ||!Combat.ordinaryMovementMob(actor)||Combat.currentHostile(actor)!=target
            ||!fieldOpponent(actor,target))return false;
        var data=TensuraStorages.getExistenceFrom(actor);
        return data!=null&&data.getPermanentOwner()==null&&data.getTemporaryOwner()==null;
    }

    static boolean goldenRuleField(Mob actor, ManasSkillInstance skill) {
        return Settings.scopedGoldenRuleField && skill.getSkill()!=null && fieldClass(actor,skill)
            && (actor.getClass()==OrcEntity.class || actor.getClass()==LizardmanEntity.class)
            && Combat.currentHostile(actor)==actor.getTarget();
    }

    private static boolean fieldClass(Mob actor, ManasSkillInstance skill) {
        return actor.getClass() == GoblinEntity.class || actor.getClass() == OrcEntity.class
            || actor.getClass() == LizardmanEntity.class && ((LizardmanEntity)actor).getCurrentEvolutionState() > 0
            || actor.getClass() == FeatheredSerpentEntity.class && skill.getSkill().getClass() == WindBladeMagic.class;
    }

    static boolean fieldWind(Mob actor, ManasSkillInstance skill) {
        return Settings.fieldCasters && !Settings.legacyNativeAdapters && !Settings.projectiles
            && fieldClass(actor,skill) && isWindProjectile(skill);
    }

    static boolean registeredFighter(Mob actor,ManasSkillInstance skill) {
        if (!fieldSpecies(actor) || !pinnedCore() || !(actor instanceof TamableAnimal tame)
                || tame.isOrderedToSit() || tame.isTame() || tame.getOwnerUUID()!=null
                || Combat.owner(actor)!=null || !(Combat.currentHostile(actor) instanceof Mob foe)
                || !fieldOpponent(actor,foe)) return false;
        if (net.neoforged.fml.ModList.get().isLoaded("trnightmare")
                || net.neoforged.fml.ModList.get().isLoaded("nightmareutils")) return StockCastOwnership.pinnedPair();
        return PlainCoreInstall.MATCH_250;
    }

    static boolean fieldOpponent(Mob actor, Mob target) {
        return target instanceof Enemy && !(target instanceof NeutralMob) && target.getTarget() == actor
            && Combat.owner(target) == null && Combat.ordinaryMovementMob(target)
            && !target.isPassenger() && !target.isVehicle() && actor.canAttack(target)
            && Combat.stillTargets(actor,target);
    }

    // The two specialist modes require mastery. Keep that exception local to this
    // exact skill and profile. Combined mode still uses the ordinary combat-art gate.
    static boolean wardCaster(Mob actor, ManasSkillInstance skill) {
        if (!Settings.reactiveWards || !Settings.verifiedDefaults || !ReactiveWard.matches(skill)
                || !PlainCoreInstall.MATCH_250 || StockCastOwnership.blocksAci(actor)
                || !skill.isMastered(actor) || skill.isTemporarySkill() || skill.isToggled()
                || !(actor instanceof TamableAnimal tame) || tame.isTame() || tame.isOrderedToSit()
                || actor.isBaby() || actor.isPassenger() || actor.isVehicle() || actor.isShiftKeyDown()
                || actor.isSleeping() || actor.isUsingItem() || Combat.owner(actor)!=null
                || !Combat.ordinaryMovementMob(actor)) return false;
        var type=actor.getClass();
        boolean evolved=type==LizardmanEntity.class && ((LizardmanEntity)actor).getCurrentEvolutionState()>0;
        var data=TensuraStorages.getExistenceFrom(actor);
        return (evolved || type==GoblinEntity.class || type==OrcEntity.class
                || type==BarghestEntity.class || type==FeatheredSerpentEntity.class)
            && data!=null && data.getPermanentOwner()==null && data.getTemporaryOwner()==null
            && Combat.currentHostile(actor) instanceof Mob enemy && fieldOpponent(actor,enemy)
            && actor.distanceToSqr(enemy)<=256;
    }

    // Neither press may borrow an owner, an addon controller or a temporary skill.
    private static boolean fieldPress(Mob actor, ManasSkillInstance i, double reachSq) {
        if (!Settings.verifiedDefaults || Settings.legacyNativeAdapters || !PlainCoreInstall.MATCH_250
                || i.shouldRemove() || i.isTemporarySkill() || i.isToggled() || !(i.getMastery()>=0)
                || StockCastOwnership.blocksAci(actor) || !Combat.ordinaryMovementMob(actor)
                || !(actor instanceof TamableAnimal tame) || tame.isTame() || tame.isOrderedToSit()
                || actor.isBaby() || actor.isVehicle() || actor.isPassenger() || actor.isShiftKeyDown()
                || actor.isSleeping() || actor.isUsingItem() || Combat.owner(actor)!=null) return false;
        var type=actor.getClass();
        boolean evolved=type==LizardmanEntity.class && ((LizardmanEntity)actor).getCurrentEvolutionState()>0;
        return (evolved || type==GoblinEntity.class || type==OrcEntity.class || type==BarghestEntity.class)
            && TensuraStorages.getExistenceFrom(actor)!=null
            && Combat.currentHostile(actor) instanceof Mob enemy && fieldOpponent(actor,enemy)
            && actor.distanceToSqr(enemy)<=reachSq;
    }

    static boolean spiritHealer(Mob actor, ManasSkillInstance i) {
        if (!Settings.spiritHealer || !id(i).equals("tensura:healer") || i.getModes()!=3
                || !(i.getSkill() instanceof HealerSkill skill) || skill.getClass()!=HealerSkill.class
                || !"healer.heal".equals(skill.getModeId(i,0)) || !fieldPress(actor,i,144)
                || !i.isMastered(actor) || !actor.getAttributes().hasAttribute(TensuraAttributes.MAX_SPIRITUAL_HEALTH)
                || !(actor.getHealth()>0 && actor.getHealth()<.75f*actor.getMaxHealth())
                || SkillUtils.shouldCancelHealing(actor)
                || actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.INFECTION))
                || io.github.manasmods.tensura.storage.effect.EffectStorage.getSeveranceMaxHealth(actor)
                    !=actor.getMaxHealth()) return false;
        var cfg=ConfigRegistry.getConfig(UniqueSkillConfig.class).Healer;
        double spirit=TensuraStorages.getExistenceFrom(actor).getSpiritualHealth();
        double missing=actor.getAttributeValue(TensuraAttributes.MAX_SPIRITUAL_HEALTH)-spirit;
        // Native HP and spiritual HP are billed separately. Reject either zero or
        // overflowing integer quote. The existing Healer adapter budgets their sum.
        double hpCost=(actor.getMaxHealth()-actor.getHealth())*cfg.magiculeCostHPMastered;
        double spiritCost=missing*cfg.magiculeCostSHP;
        return spirit>0 && hpCost>=1 && spiritCost>=1 && hpCost+spiritCost<=Integer.MAX_VALUE
            && cfg.magiculeCostHPMastered==40 && cfg.magiculeCostSHP==60 && cfg.cooldownMastered==3
            && skill.getMagiculeCost(actor,i,0)==0 && skill.getAuraCost(actor,i,0)==0;
    }

    static boolean fieldSteel(Mob actor, ManasSkillInstance i) {
        if(GuardianStrength.natural(actor,i,true))return !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.STRENGTHEN));
        return Settings.fieldSteel && id(i).equals("tensura:steel_strength") && i.getModes()==1
            && i.getSkill() instanceof SteelStrengthSkill skill && skill.getClass()==SteelStrengthSkill.class
            && fieldPress(actor,i,16) && !(actor.getMainHandItem().getItem() instanceof ProjectileWeaponItem)
            && !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.STRENGTHEN))
            && skill.getMagiculeCost(actor,i,0)==30 && skill.getAuraCost(actor,i,0)==0;
    }

    static boolean invigorateCaster(Mob a,ManasSkillInstance i){
        if(!ChefSelfHeal.invigorate(i)||!resistanceProfile()||!fieldSpecies(a)||!(PlainCoreInstall.MATCH_250?eligibleFighter(a,i):packActor(a,i))
            ||i.isTemporarySkill()||!(i.getMastery()>=0)||i.isMastered(a)||a.isUsingItem()||a.isSleeping()
            ||!(a.getTarget() instanceof Mob t)||t.getTarget()!=a||!Combat.ordinaryMovementMob(t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||a.distanceToSqr(t)>144||NativeOrigins.changing(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||a.level().getNearestPlayer(a,48)!=null)return false;
        var b=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    static boolean chefCaster(Mob actor, ManasSkillInstance skill) {
        if (!ChefSelfHeal.matches(skill) || skill.isTemporarySkill() || !(skill.getMastery()>=0)
                || Combat.owner(actor)!=null || actor.isUsingItem() || actor.isSleeping()
                || !Combat.ordinaryMovementMob(actor)) return false;
        var type=actor.getClass();
        boolean evolved=type==LizardmanEntity.class && ((LizardmanEntity)actor).getCurrentEvolutionState()>0;
        return (evolved || type==BarghestEntity.class || type==FeatheredSerpentEntity.class)
            && nativeFighter(actor,skill) && Combat.currentHostile(actor) instanceof Mob enemy
            && fieldOpponent(actor,enemy) && actor.distanceToSqr(enemy)<=144;
    }

    static boolean oppressorCaster(Mob actor, ManasSkillInstance skill) {
        return Settings.oppressorPress && oppressorFight(actor,skill);
    }

    static boolean displacementCaster(Mob actor, ManasSkillInstance skill) {
        if (!Settings.oppressorMovement || !actor.onGround() || !oppressorFight(actor,skill)) return false;
        var nativeSkill=(io.github.manasmods.tensura.ability.skill.unique.OppressorSkill)skill.getSkill();
        return "oppressor.repel".equals(nativeSkill.getModeId(skill,0))
            && "oppressor.attract".equals(nativeSkill.getModeId(skill,1));
    }

    private static boolean oppressorFight(Mob actor, ManasSkillInstance skill) {
        if (Settings.legacyNativeAdapters || !OppressorPress.matches(skill)
                || skill.isTemporarySkill() || !(skill.getMastery() >= 0) || Combat.owner(actor)!=null
                || actor.isSleeping() || actor.isUsingItem() || !Combat.ordinaryMovementMob(actor)) return false;
        var type=actor.getClass();
        boolean evolved=type==LizardmanEntity.class && ((LizardmanEntity)actor).getCurrentEvolutionState()>0;
        return (evolved || type==BarghestEntity.class || type==GiantBearEntity.class || type==HornedBearEntity.class)
            && nativeFighter(actor,skill) && Combat.currentHostile(actor) instanceof Mob enemy
            && fieldOpponent(actor,enemy) && !enemy.isInvulnerable() && enemy.onGround();
    }

    private static boolean fieldCast(Mob actor, ManasSkillInstance skill) {
        boolean companionMental = Settings.packCasting && NativeMentalCast.adapter(skill)!=null
            && companionFighter(actor,skill);
        if (!Settings.fieldCasters || Settings.legacyNativeAdapters || (!companionMental && !fieldClass(actor,skill))
                || (isWindProjectile(skill) && Settings.projectiles)
                || skill.getModes()!=1 || skill.isTemporarySkill() || !(skill.getMastery() >= 0)
                || actor.isSleeping() || actor.isUsingItem() || Combat.owner(actor)!=null
                || actor.getMainHandItem().getItem() instanceof ProjectileWeaponItem
                || actor.getOffhandItem().getItem() instanceof ProjectileWeaponItem
                || (!companionMental && !nativeFighter(actor,skill))) return false;
        if (!(Combat.currentHostile(actor) instanceof Mob enemy) || !fieldOpponent(actor,enemy)
                || actor.distanceToSqr(enemy)<=16 || actor.distanceToSqr(enemy)>256) return false;
        if (id(skill).equals("tensura:mental_crush")) {
            var data=TensuraStorages.getExistenceFrom(enemy);
            if (data==null || !(data.getSpiritualHealth()>0)) return false;
        }
        return true;
    }

    // Revalidate flight authority without requiring a second payment or rejecting
    // cooldown/mastery changes caused by the successful release itself.
    static boolean fieldContact(Mob actor, Mob target, ManasSkillInstance learned) {
        if (!fieldWind(actor,learned) || !Settings.verifiedDefaults || !PlainCoreInstall.MATCH_250
                || learned.shouldRemove() || learned.isTemporarySkill() || learned.isToggled()
                || !(actor instanceof TamableAnimal tame) || tame.isTame() || tame.isOrderedToSit()
                || actor.isPassenger() || actor.isVehicle() || actor.isBaby() || Combat.owner(actor)!=null
                || !Combat.eligibleBaseDelayedAttack(actor,target) || !fieldOpponent(actor,target)
                || !windRequirements(actor,learned)) return false;
        var existence=TensuraStorages.getExistenceFrom(actor);
        var storage=io.github.manasmods.manascore.skill.api.SkillAPI.getSkillsFrom(actor);
        return existence!=null && existence.getTemporaryOwner()==null && existence.getPermanentOwner()==null
            && storage!=null && storage.getSkill(learned.getSkillId()).orElse(null)==learned;
    }

    // Ordinary approach only. Leave the mastered concealment branch and
    // any owned wild caster out of this opt-in experiment.
    private static boolean approachInvisibility(Mob actor, ManasSkillInstance skill) {
        if (!Settings.approachInvisibility || !Settings.expandedBuffs || Settings.legacyNativeAdapters
                || !id(skill).equals("tensura:invisible") || skill.getSkill().getClass() != InvisibleMagic.class
                || skill.getModes() != 1 || skill.isTemporarySkill() || skill.shouldRemove()
                || !(skill.getMastery() >= 0) || actor.isNoAi() || actor.isSleeping()
                || actor.isUsingItem() || !Combat.ordinaryMovementMob(actor)
                || actor.hasEffect(MobEffects.INVISIBILITY)
                || actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT)))
            return false;
        if (actor.getClass() == BarghestEntity.class) {
            if (Combat.owner(actor) != null || !nativeFighter(actor, skill)) return false;
        } else if (!fieldFighter(actor, skill)) return false;
        if (!(Combat.currentHostile(actor) instanceof Mob foe) || !fieldOpponent(actor, foe)
                || !actor.hasLineOfSight(foe)) return false;
        double distanceSq = actor.distanceToSqr(foe);
        return distanceSq > 16 && distanceSq <= 100;
    }

    // Rechecked during the native hold. Non-sneaking keeps Lighten on the caster.
    // Healthcare and Wind Protection use the caster directly in native release.
    private static boolean wildSupport(Mob actor, ManasSkillInstance skill) {
        if (!(Settings.wildSupport || Settings.fieldSupport) || !Settings.expandedBuffs || Settings.legacyNativeAdapters
                || skill.getModes()!=1 || skill.isTemporarySkill() || !(skill.getMastery()>=0)
                || actor.isSleeping() || actor.isUsingItem() || Combat.owner(actor)!=null) return false;
        var type=actor.getClass();
        boolean wild = type==BarghestEntity.class || type==GiantBearEntity.class || type==HornedBearEntity.class;
        if (wild ? !Settings.wildSupport : !Settings.fieldSupport || skill.shouldRemove()
                || !Combat.ordinaryMovementMob(actor) || !(fieldFighter(actor,skill) || companionFighter(actor,skill))) return false;
        if ((wild && !nativeFighter(actor,skill)) || !(Combat.currentHostile(actor) instanceof Mob enemy)
                || !fieldOpponent(actor,enemy) || !actor.hasLineOfSight(enemy)) return false;
        double distanceSq=actor.distanceToSqr(enemy);
        if (!(distanceSq<=144)) return false;
        var spell=skill.getSkill().getClass();
        return switch (id(skill)) {
            case "tensura:healthcare" -> spell==HealthcareMagic.class
                && actor.getHealth()<.75f*actor.getMaxHealth() && !SkillUtils.shouldCancelHealing(actor)
                && io.github.manasmods.tensura.storage.effect.EffectStorage.getSeveranceMaxHealth(actor)
                    == actor.getMaxHealth();
            case "tensura:lighten" -> spell==LightenMagic.class && distanceSq>16
                && !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.WIND_PROTECTION));
            case "tensura:wind_protection" -> spell==WindProtectionMagic.class && distanceSq<=16
                && !actor.hasEffect(MobEffects.MOVEMENT_SPEED);
            default -> false;
        };
    }

    static boolean baseUniqueBuff(Mob actor, ManasSkillInstance skill) {
        if (actor.getClass() == Zombie.class)
            return Combat.owner(actor) == null && PlainCoreInstall.MATCH_250 && verified(actor, skill);
        return subordinateUniqueDefense(actor,skill) || wildUnique(actor,skill);
    }

    // Exact self-press modes only; this predicate must not admit transformations.
    private static boolean subordinateUniqueDefense(Mob actor, ManasSkillInstance skill) {
        if (!Settings.subordinateUniqueDefense || Settings.legacyNativeAdapters
                || skill.isTemporarySkill() || skill.shouldRemove() || !(skill.getMastery() >= 0)
                || actor.isNoAi() || actor.isSleeping() || actor.isUsingItem()
                || !Combat.ordinaryMovementMob(actor) || Combat.owner(actor) == null)
            return false;
        String id = id(skill);
        if (!id.equals("tensura:falsifier") && !id.equals("tensura:seer")) return false;
        if (AdvancedAdapters.uniqueBuff(skill) == null || !fieldFighter(actor,skill)
                || !(Combat.currentHostile(actor) instanceof Mob foe) || !fieldOpponent(actor,foe)
                || foe.isInvulnerable() || !actor.hasLineOfSight(foe)
                || !(skill.getSkill() instanceof TensuraSkill nativeSkill)
                || nativeSkill.getAuraCost(actor,skill,0) != 0) return false;
        double distanceSq = actor.distanceToSqr(foe);
        double cost = nativeSkill.getMagiculeCost(actor,skill,0);
        return switch (id) {
            case "tensura:falsifier" -> cost == 200 && distanceSq > 16 && distanceSq <= 100
                && !actor.hasEffect(MobEffects.INVISIBILITY)
                && !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT));
            case "tensura:seer" -> cost == 0 && distanceSq <= 16;
            default -> false;
        };
    }

    // baseUniqueBuff is also consulted for transformations. Require a recognized
    // self press here so neither those nor Absolute Severance gain new casters.
    private static boolean wildUnique(Mob actor, ManasSkillInstance skill) {
        if (!Settings.wildUniques || Settings.legacyNativeAdapters || skill.isTemporarySkill()
                || !(skill.getMastery() >= 0) || actor.isSleeping() || actor.isUsingItem()
                || Combat.owner(actor)!=null || AdvancedAdapters.uniqueBuff(skill)==null
                || !(skill.getSkill() instanceof TensuraSkill nativeSkill)) return false;
        boolean hound=actor.getClass()==BarghestEntity.class;
        if (!hound && actor.getClass()!=GiantBearEntity.class && actor.getClass()!=HornedBearEntity.class)
            return false;
        if (!nativeFighter(actor,skill) || !(Combat.currentHostile(actor) instanceof Mob enemy)
                || !fieldOpponent(actor,enemy) || nativeSkill.getAuraCost(actor,skill,0)!=0) return false;
        double mp=nativeSkill.getMagiculeCost(actor,skill,0);
        double distanceSq=actor.distanceToSqr(enemy);
        // Do not amplify the bears' native area attacks. No mode change or hold.
        return switch (id(skill)) {
            case "tensura:berserk" -> hound && mp==300 && distanceSq<=16;
            case "tensura:falsifier" -> mp==200 && distanceSq>16 && distanceSq<=100;
            case "tensura:seer" -> Settings.experimentalUniqueSelfBuffs && mp==0 && distanceSq<=16;
            default -> false;
        };
    }

    private static final class FoxPack {
        static final boolean MATCH = matches();
        private static boolean matches() {
            try {
                return pinnedCore() && StockCastOwnership.pinnedPair() && ScopedFields.baseVersion()
                    && NativeOwnership.matched()
                    && NightmareDiscovery.hasDigest("foxablazeultimate","90cab0f9274f804e2e6eafac15dd1521385d317a563a0583661e089d911e5472")
                    && NightmareDiscovery.hasDigest("textanimator","fee59166ca0328d3acf9548beaa123ca096cbebbe88c0a50251cfa86ac18d7b0");
            } catch(IOException|GeneralSecurityException|LinkageError|RuntimeException unavailable){return false;}
        }
    }
    static boolean foxPack() {
        return Settings.foxPack && !Settings.legacyNativeAdapters && FoxPack.MATCH;
    }
    static boolean foxFighter(Mob actor,ManasSkillInstance skill) {
        if (!foxPack() || !packActor(actor,skill) || actor.getPersistentData().getBoolean("ego_body")) return false;
        var enemy=Combat.currentHostile(actor);
        return enemy!=null && NativeOwnership.singleOwnerLane(actor,enemy,Combat.owner(actor));
    }

    static boolean stagedFoxCleanse(Mob actor, ManasSkillInstance skill) {
        return Settings.experimentalFoxCleanse && UltimateAdapters.foxCleanse(skill)
            && ((FoxCleanseInstall.MATCH && actor.getClass()==Zombie.class
                && Combat.owner(actor)==null && verified(actor,skill)) || foxFighter(actor,skill));
    }

    static boolean stagedUrielBarrier(Mob actor, ManasSkillInstance skill) {
        return Settings.experimentalUrielBarrier && UrielBarrierInstall.MATCH
            && actor.getClass() == Zombie.class && Combat.owner(actor) == null
            && UltimateAdapters.urielBarrier(skill) && verified(actor, skill);
    }

    static boolean divineBerserker(Mob actor, ManasSkillInstance skill, int mode) {
        return mode == 0 && id(skill).equals("tensura:divine_berserker") && skill.getModes() == 1
            && skill.getSkill().getClass().getName().equals("io.github.manasmods.tensura.ability.skill.unique.DivineBerserkerSkill")
            && actor.getClass() == net.minecraft.world.entity.monster.Zombie.class && Combat.owner(actor) == null
            && PlainCoreInstall.MATCH && verified(actor, skill);
    }

    static boolean healer(Mob a,ManasSkillInstance i,int mode){
        return mode==0&&id(i).equals("tensura:healer")&&i.getSkill().getClass().getName().equals("io.github.manasmods.tensura.ability.skill.unique.HealerSkill")&&HEALERS.contains(a.getClass().getName())
            &&(exactPackZombie(a,i,3) || ((!Install.MATCH.projectileCompanions()||Install.MATCH.healerCompanions())
                &&verifiedProjectileStack(a,i)));
    }
    static boolean asmodeus(Mob a,ManasSkillInstance i,int mode){
        return mode==3&&id(i).equals("trnightmare:asmodeus")&&i.getSkill().getClass().getName().equals("com.github.hvnbael.trnightmare.ability.skill.ultimate.AsmodeusSkill")&&HEALERS.contains(a.getClass().getName())
            &&Install.MATCH.nightmare()&&verified(a,i);
    }
    static boolean excitation(Mob actor, ManasSkillInstance skill) {
        if (!Settings.foxExcitation || skill.isTemporarySkill()
                || !NativeSelfEffectPress.excitationAdapter(NativeSelfEffectPress.adapter(skill))) return false;
        if (actor.getClass() != GoblinEntity.class && actor.getClass() != OrcEntity.class
                && !(actor.getClass() == LizardmanEntity.class
                    && ((LizardmanEntity)actor).getCurrentEvolutionState() > 0)) return false;
        // Native mode 1 propagates to linked avatars. Even an empty or malformed
        // avatar container disqualifies the instance. Never clear or edit it.
        var tag = skill.getTag();
        if (tag != null && tag.contains("VelgryndAvatars")) return false;
        if (actor.isUsingItem() || !((FoxCleanseInstall.MATCH && eligibleFighter(actor,skill)) || foxFighter(actor,skill))) return false;
        var enemy = Combat.currentHostile(actor);
        return enemy instanceof Mob && actor.distanceToSqr(enemy) <= 64;
    }

    // The general Fortuna switch must never admit these two additional casters.
    // Re-evaluated during the scoped debit and installation as well as discovery.
    static boolean frontlineCoat(Mob actor, ManasSkillInstance skill) {
        if (!Settings.foxFrontlineCoat || (actor.getClass() != GoblinEntity.class
                && actor.getClass() != OrcEntity.class)
                || !id(skill).equals("foxablazeultimate:fortuna") || actor.isUsingItem()
                || actor.getMainHandItem().getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem
                || !((FoxCleanseInstall.MATCH && eligibleFighter(actor,skill)) || foxFighter(actor,skill))) return false;
        var enemy = Combat.currentHostile(actor);
        return enemy instanceof Mob && actor.distanceToSqr(enemy) <= 16
            && NativeSelfEffectPress.adapter(skill) != null;
    }

    static boolean fortuna(Mob a,ManasSkillInstance i,int mode){
        if (mode == 3 && frontlineCoat(a,i)) return true;
        return mode==3&&id(i).equals("foxablazeultimate:fortuna")
            &&(a.getClass().getName().equals(NATIVE+"LizardmanEntity")||a.getClass().getName().equals("net.minecraft.world.entity.monster.Zombie"))
            &&Install.MATCH.fox()&&verified(a,i);
    }
    private VerifiedLanes(){}
}
