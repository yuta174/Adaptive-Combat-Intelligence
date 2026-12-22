package dev.tensura.aci.mixin;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import java.util.List;
import java.util.Set;

public final class NightmaresMixinPlugin implements IMixinConfigPlugin {
    public void onLoad(String mixinPackage){}
    public String getRefMapperConfig(){return null;}
    public boolean shouldApplyMixin(String target,String mixin){
        var list=LoadingModList.get();
        if(mixin.endsWith(".NightmareNpcRaceListsMixin")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0")
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d");
        }
        if(mixin.endsWith(".VirtuosoConcentratorLeaseMixin")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"trvirtuoso","2b8f158f2fdb92c88436edd9ec03d156d5ff1d520d168660fa4ca270249d3bbb")
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d");
        }
        if(mixin.contains(".MysticismBorrowedContactMixins$")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3")
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d");
        }
        if(mixin.contains(".ScopedManasCompanionFocusMixins$")||mixin.endsWith(".NightmareStatePressMixin")||mixin.contains(".NightmareSpatialPressMixins$")||mixin.contains(".NightmarePressBatch")||mixin.endsWith(".NightmareSheatheBanks")||mixin.endsWith(".NightmareSheatheBankEntry")||mixin.endsWith(".NightmareStyleInvoker")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null && neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&"21.1.250".equals(x.getVersion().toString()))
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");
        }
        if(mixin.contains(".ScopedPhotonBladeMixins$")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0")
                &&sameBytes(list,"traddon","38def0f47748e11a5d153a9dde57892c53f396a78dff97c9aaebf3ba631ece83");
        }
        if(mixin.contains(".ScopedAbnormallyLuckyMixins$")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0")
                &&sameBytes(list,"trstarlight","7dd4342d931daeec3befcc0cdfdf354bdc4b7b73171b124d7b0196d8e055fdee")
                &&sameBytes(list,"apothic_attributes","7f84ee803e9d4fef2858db28f552724dc0ea6c3943db111cc947d70aa2c9c159")
                &&sameBytes(list,"ars_nouveau","45c1b6022d8e63464177c1f822bda22c3d6fb66970857fd7677e4e3ccffd259f");
        }
        if(mixin.contains(".ScopedSoulPlundererMixins$")||mixin.contains(".ScopedSpiritSorcererMixins$")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0")
                &&sameBytes(list,"trstarlight","7dd4342d931daeec3befcc0cdfdf354bdc4b7b73171b124d7b0196d8e055fdee")
                &&sameBytes(list,"malum","38f4fa53e8da9e3d67aa5f54f98fd7c83cb342f0463ce5c63a6864229c88efa8")
                &&sameBytes(list,"lodestone","cc961af6a77391628378c1c838e521415fa895062b13def493d27234ca527f3e");
        }
        if(mixin.endsWith(".ScopedMeleeMitigationMixins$Azathoth")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0")
                &&sameBytes(list,"foxablazeultimate","90cab0f9274f804e2e6eafac15dd1521385d317a563a0583661e089d911e5472");
        }
        if(mixin.endsWith(".ScopedVanityLearnerMixin")||mixin.endsWith(".ScopedSpellImpactMixin")||mixin.endsWith(".ScopedAgainstOddsMixin")||mixin.endsWith(".ScopedOvercomeOddsMixin")||mixin.endsWith(".ScopedFighterCoefficientMixin")||mixin.endsWith(".ScopedMartialCoefficientMixin")||mixin.endsWith(".ScopedAntiGuardMixin")||mixin.endsWith(".ScopedLilithRestorationMixin")||mixin.endsWith(".ScopedBlockadeReliefMixin")||mixin.endsWith(".ScopedGoldenRuleMixin")||mixin.endsWith(".ScopedShrineImmunityMixin")||mixin.endsWith(".ScopedFortunePurgeMixin")||mixin.contains(".ScopedLifeReturnsMixins$")||mixin.endsWith(".ScopedShapeForgottenProviderMixin")||mixin.contains(".ScopedCurrentUnbrokenMixins$")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0")
                &&sameBytes(list,"trstarlight","7dd4342d931daeec3befcc0cdfdf354bdc4b7b73171b124d7b0196d8e055fdee");
        }
        if(mixin.contains(".ScopedRetainedTouchMixins$")||mixin.endsWith(".ScopedGourmandContactMixin")||mixin.contains(".ScopedHiddenVoidMixins$")||mixin.endsWith(".ScopedUsurperContactMixin")||mixin.endsWith(".ScopedYogSothothContactMixin")||mixin.endsWith(".ScopedYogSotohortContactMixin")||mixin.contains(".ScopedInscriptionMixins$")||mixin.contains(".ScopedPlantMixins$")||mixin.contains(".ScopedSoulAttackMixins$")||mixin.contains(".ScopedProjectionMixins$")||mixin.contains(".ScopedBlasterMixins$")||mixin.contains(".ScopedHuntMixins$")||mixin.contains(".ScopedCreationMixins$")||mixin.endsWith(".ScopedElectricSpearMixins$Input")||mixin.endsWith(".ScopedElectricSpearMixins$Contact")||mixin.endsWith(".ScopedMeltContactMixin")||mixin.contains(".ScopedAxoDragonArmorMixins$")||mixin.contains(".ScopedSpiritUnionMixins$")||mixin.endsWith(".ScopedAssaultModeMixin")||mixin.contains(".ScopedDivineSaigaMixins$")||mixin.contains(".ScopedConstellationMarkMixins$")||mixin.endsWith(".ScopedAmaterasuPetalsMixin")||mixin.contains(".ScopedSteelAxoHakiMixins$")||mixin.endsWith(".ScopedBoundlessNeverZeroMixin")||mixin.contains(".ScopedCriticalBlessingMixins$")||mixin.contains(".ScopedDelivererLightMixins$")||mixin.contains(".ScopedAgniWaveMixins$")||mixin.contains(".ScopedConcertoAriaMixins$")||mixin.contains(".ScopedPatienceFortitudeMixins$")||mixin.contains(".ScopedMoodBoosterMixins$")||mixin.endsWith(".ScopedConcentratorMixin")||mixin.contains(".ScopedHeavyMetalMixins$")||mixin.contains(".ScopedZinthosMeditationMixins$")||mixin.contains(".ScopedElegyRefinementMixins$")||mixin.contains(".ScopedHatefulShiverMixins$")||mixin.contains(".ScopedTruthDuelMixins$")||mixin.contains(".ScopedStripesObjectMixins$")||mixin.contains(".ScopedZombieBreathMixins$")||mixin.contains(".ScopedAstarothPhantasmalMixins$")||mixin.contains(".ScopedSarielFortitudeDrainMixins$")||mixin.contains(".ScopedVacuityMixins$")||mixin.contains(".ScopedAzraelRetributionMixins$")||mixin.contains(".ScopedCrystalPillar")||mixin.endsWith(".ScopedImaginatorAnalysisMixin")||mixin.contains(".ScopedMeleeMitigationMixins$")||mixin.contains(".ScopedIronDragonSword")||mixin.contains(".ScopedCoreIsolationMixins$")||mixin.contains(".ScopedChangingStar")||mixin.contains(".ScopedBreakerMitigation")||mixin.contains(".ScopedLionVessel")
            ||mixin.contains(".ScopedDevour")||mixin.contains(".ScopedHaemalCrown")||mixin.contains(".ScopedNuclearCollapseMixins$")||mixin.endsWith(".ScopedManasNativeInputMixin")||mixin.contains(".ScopedNuclearFlameMixins$")||mixin.endsWith(".ScopedNuclearProtectionMixin")||mixin.contains(".ScopedStickyChargeMixins$")||mixin.contains(".ScopedBlastStepMixins$")||mixin.contains(".ScopedSkyDashMixins$")||mixin.contains(".ScopedShadowBinding")||mixin.contains(".ScopedMentalTauntMixins$")||mixin.contains(".ScopedTuskNailMixins$")||mixin.contains(".ScopedSunCleaverMixins$")||mixin.endsWith(".ScopedSunCircleAccess")||mixin.contains(".ScopedSunCircleMixins$")||mixin.contains(".ScopedExterminateRayMixins$")||mixin.contains(".ScopedBrilliantFlameMixins$")||mixin.endsWith(".ScopedBrilliantFlameAccess")||mixin.contains(".ScopedMeltdownerBeamMixins$")||mixin.endsWith(".ScopedChainReactionAccess")||mixin.contains(".ScopedChainReactionMixins$")||mixin.contains(".ScopedDarkChi")||mixin.endsWith(".ScopedAnnihilationBloomAccess")||mixin.contains(".ScopedAnnihilationBloomMixins$")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");
        }
        if(mixin.contains(".ScopedAscensionBloodAmplifierMixins$")||mixin.contains(".ScopedAscensionPricklyMixins$")||mixin.contains(".ScopedAscensionVenomMixins$")||mixin.contains(".ScopedDisintegrationProviderMixins$")||mixin.contains(".ScopedDisintegrationCoreMixins$")||mixin.endsWith(".ScopedDisintegrationKindnessMixin")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6")
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d");
        }
        if(mixin.contains(".ScopedCookTouchMixins$")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6")
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d");
        }
        if(mixin.contains(".ScopedAscensionContactMixins$")||mixin.endsWith(".ScopedAscensionSealerProviderMixin")||mixin.endsWith(".ScopedAscensionSealerManasMixin")
            ||mixin.endsWith(".ScopedSealerShadowObservationMixin")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6")
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d");
        }
        if(mixin.endsWith(".ScopedDreamerTickMixin")||mixin.endsWith(".ScopedSubjugatorLoyaltyMixin")||mixin.endsWith(".ScopedGatekeeperLuckMixin")||mixin.endsWith(".ScopedPayForwardMixin")||mixin.endsWith(".ScopedCultivatorCoefficientMixin")||mixin.endsWith(".ScopedCorroderGuardMixin")||mixin.endsWith(".ScopedRestrictedGuardMixin")||mixin.contains(".ScopedFourthWallMixins$")||mixin.contains(".ScopedMysticSparkMixins$")||mixin.contains(".ScopedJinchurikiGainMixins$")||mixin.contains(".ScopedMysticDefenseMixins$")||mixin.contains(".ScopedMysticConstantMixins$")||mixin.contains(".ScopedGardenerMealMixins$")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0")
                &&sameBytes(list,"mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3");
        }
        if(mixin.contains(".ScopedWhiteFlameMixins$")||mixin.contains(".ScopedNativeFrostMixins$")||mixin.endsWith(".ScopedTrueDragonFreezingBreathMixin")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");
        }
        if(mixin.contains(".ScopedNativeSummonCastMixins$")||mixin.contains(".ScopedNativePegasus")||mixin.contains(".ScopedNativeBasilisk")||mixin.contains(".ScopedNativeHound")||mixin.contains(".ScopedNativeAquaFrog")||mixin.contains(".ScopedNativeUndeadMixins$")||mixin.contains(".ScopedSwipeMixins$")||mixin.contains(".ScopedChainExplosionMixins$")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0")
                &&sameBytes(list,"smartbrainlib","fe0d5b2be0d721828526507a1bf0912782b8c3daf195839901550a576dc78cbf");
        }
        if(mixin.contains(".ScopedWrathReactorMixins$")||mixin.contains(".ScopedStarvedCorrosionMixins$")||mixin.contains(".ScopedPrideCopyMixins$")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&neo.getMods().stream().anyMatch(x->x.getModId().equals("neoforge")&&x.getVersion().toString().equals("21.1.250"))
                &&sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");
        }
        if(mixin.contains(".ScopedTrueDragonPassivesMixins$")){
            return sameBytes(list,"tensura","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549")
                &&sameBytes(list,"manascore","29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d")
                &&sameBytes(list,"trnightmare","46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");
        }
        if(mixin.endsWith(".ScopedManasPhaserTickMixin")||mixin.endsWith(".ScopedNightmareStancesSaveMixin")||mixin.endsWith(".ScopedCorePaidDodgeManasMixin")||mixin.contains(".ScopedHeroHakiManas")||mixin.endsWith(".ScopedMurdererMixins$Store")||mixin.endsWith(".ScopedMurdererMixins$Attribute")){
            var manas=list==null?null:list.getModFileById("manascore");
            if(manas==null)return false;
            try{
                var path=manas.getFile().getFilePath();if(!java.nio.file.Files.isRegularFile(path))return false;
                var digest=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),digest)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(digest.digest()).equals(
                    "29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException e){return false;}
        }
        if(mixin.endsWith(".ScopedHolyChildDamageBoundaryMixin")){
            var neo=list==null?null:list.getModFileById("neoforge");
            return neo!=null&&list.getModFileById("trarcane")!=null&&neo.getMods().stream().anyMatch(
                m->m.getModId().equals("neoforge")&&m.getVersion().toString().equals("21.1.250"));
        }
        if(mixin.endsWith(".ScopedArcaneHolyHITProviderMixin")){
            var provider=list==null?null:list.getModFileById("trarcane");
            if(provider==null)return false;
            try{
                var path=provider.getFile().getFilePath();if(!java.nio.file.Files.isRegularFile(path))return false;
                var d=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),d)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(d.digest()).equals(
                    "95244f59c6b0e6848527d9f2123ba3dd454488a5e659c5c9f6a7dada14b7b6d6");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException unavailable){return false;}
        }
        if(mixin.endsWith(".ScopedVirtuosoCancelMixin")){
            var provider=list==null?null:list.getModFileById("trvirtuoso");
            if(provider==null)return false;
            try{
                var path=provider.getFile().getFilePath();if(!java.nio.file.Files.isRegularFile(path))return false;
                var d=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),d)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(d.digest()).equals(
                    "2b8f158f2fdb92c88436edd9ec03d156d5ff1d520d168660fa4ca270249d3bbb");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException unavailable){return false;}
        }
        if(mixin.endsWith(".ScopedPetalsSenseMixin")){
            var petals=list==null?null:list.getModFileById("petalsdereincarnation_tensura_addon");
            if(petals==null)return false;
            try{
                var path=petals.getFile().getFilePath();if(!java.nio.file.Files.isRegularFile(path))return false;
                var d=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),d)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(d.digest()).equals("8cb31faa8d514f5d04b5ded344ba2571616e4d0fbc419e52076b34f75231ce16");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return false;}
        }
        if(mixin.endsWith(".ScopedCorePhaserThoughtMixin")||mixin.contains(".ScopedCoreFrostChill")||mixin.contains(".ScopedFrostStatusAdmission")||mixin.contains(".ScopedMurderer")||mixin.endsWith(".ScopedNativeSevererBladeMixins$Storm")||mixin.endsWith(".ScopedNativeSevererBladeMixins$Flight")||mixin.contains(".ScopedNativeMegiddoMixins")||mixin.endsWith(".ScopedRisingDragonMixins$OriginalMelee")||mixin.endsWith(".ScopedLiquidizePillarMixin")||mixin.endsWith(".ScopedDarknessPairTimingMixins$OriginalMelee")||mixin.endsWith(".ScopedDarknessPairSplitMixins$Double")||mixin.contains(".ScopedCorePaidDodge")||mixin.contains(".ScopedGravitySmash")||mixin.contains(".ScopedThunderCoat")||mixin.contains(".ScopedThunderOrb")||mixin.contains(".ScopedChargeLances")||mixin.contains(".ScopedWindTornado")||mixin.contains(".ScopedDeathGain")||mixin.contains(".ScopedReaperEater")||mixin.contains(".ScopedNativeExplosionFieldMixins")||mixin.contains(".ScopedReflectorEcho")||mixin.contains(".ScopedSharedFlameBreath")||mixin.contains(".ScopedBlizzard")||mixin.contains(".ScopedFlameJail")||mixin.contains(".ScopedOgreFlame")||mixin.contains(".ScopedFlameBurn")||mixin.endsWith(".ScopedFireJailBodyMixin")||mixin.endsWith(".ScopedFlareCircleBodyMixin")||mixin.endsWith(".ScopedFlameNativeBurnMixin")||mixin.contains(".ScopedAspectualJail")||mixin.contains(".AspectualJail")||mixin.endsWith(".ScopedCoreMortalFearMixin")||mixin.endsWith(".ScopedMortalFearDamageMixin")||mixin.endsWith(".ScopedLawCleanseCoreMixin")||mixin.endsWith(".ScopedTimedControlPrisonMixin")||mixin.endsWith(".ScopedTimedControlPrisonEffectMixin")||mixin.endsWith(".ScopedTimedControlDrowsinessMixin")||mixin.contains(".ScopedHazyPetal")||mixin.contains(".ScopedNativeBladeDash")||mixin.contains(".ScopedMasteredAnalyst")||mixin.contains(".ScopedCoreUniversalSense")||mixin.endsWith(".ScopedCoreDodgeReadMixin")||mixin.contains(".ScopedCoreFlight")||mixin.contains(".ScopedCoreCube")||mixin.contains(".ScopedCoreThunder")||mixin.contains(".ScopedCoreMusician")||mixin.contains(".ScopedNativeShield")||mixin.contains(".ScopedCoreDarkBeam")||mixin.contains(".ScopedCoreBloodBeam")||mixin.contains(".ScopedCoreBeam")||mixin.contains(".ScopedCoreCloud")||mixin.endsWith(".ScopedCoreSleepReleaseMixin")||mixin.endsWith(".ScopedIcicleSpearMixin")||mixin.endsWith(".ScopedMudSpearsMixin")||mixin.endsWith(".ScopedCoreSlothRestMixin")||mixin.contains(".ScopedCoreHaki")||mixin.endsWith(".ScopedCoreHolyMeleeOwnerMixin")||mixin.endsWith(".ArcaneSenseForeignMixin")||mixin.contains(".ScopedGravityBurden")||mixin.endsWith(".ScopedGravityFloatLaunchMixin")||mixin.contains(".ScopedFireWall")||mixin.contains(".ScopedCutConfigs")||mixin.endsWith(".ScopedSlashLaunchMixin")||mixin.endsWith(".ScopedCutLaunchMixin")
                ||mixin.endsWith(".ScopedCannonLaunchMixin")||mixin.endsWith(".ScopedFireBallLaunchMixin")||mixin.contains(".ScopedCoreRadial")||mixin.contains(".ScopedAuraBullet")||mixin.contains(".ScopedCoreReverser")||mixin.contains(".ScopedCoreInstantMove")||mixin.contains(".ScopedBattlewill")||mixin.endsWith(".IntrinsicBreathInputMixin")||mixin.endsWith(".ScopedIceBreathImpactMixin")||mixin.endsWith(".BlackFlameBreathInputMixin")||mixin.endsWith(".BlackFlameBreathBodyMixin")){
            var mod=list==null?null:list.getModFileById("tensura");
            if(mod==null)return false;
            try{
                var path=mod.getFile().getFilePath();
                if(!java.nio.file.Files.isRegularFile(path))return false;
                var hash=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),hash)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(hash.digest()).equals(
                    "e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException e){return false;}
        }
        if(mixin.contains(".ScopedTrAddonCrystalDust")||mixin.contains(".ScopedTrAddonDevastatorRadial")||mixin.endsWith(".ScopedTrAddonPrismaticFractureMixin")){
            var mod=list==null?null:list.getModFileById("traddon");
            if(mod==null)return false;
            try{
                var path=mod.getFile().getFilePath();
                if(!java.nio.file.Files.isRegularFile(path))return false;
                var hash=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),hash)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(hash.digest()).equals(
                    "38def0f47748e11a5d153a9dde57892c53f396a78dff97c9aaebf3ba631ece83");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException unavailable){return false;}
        }
        if(mixin.contains(".ScopedTenno")){
            var mod=list==null?null:list.getModFileById("tennogamenolife");
            if(mod==null)return false;
            try{
                var path=mod.getFile().getFilePath();if(!java.nio.file.Files.isRegularFile(path))return false;
                var hash=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),hash)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(hash.digest()).equals(
                    "5af095aac6fa7d7414fd520d2fa4a88cc0899bf43af3820c2fb50ff03016eecb");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException e){return false;}
        }
        if(mixin.endsWith(".BloodWispBladePressMixin")||mixin.contains(".ScopedAscensionBloodArea")||(mixin.contains(".ScopedAscensionHalo")||mixin.contains(".ScopedAscensionJester"))||mixin.endsWith(".ScopedPurpleLightningMixin")){
            var mod=list==null?null:list.getModFileById("ascension");
            if(mod==null)return false;
            try {
                var path=mod.getFile().getFilePath();
                if(!java.nio.file.Files.isRegularFile(path))return false;
                var d=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),d)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(d.digest()).equals(
                    "e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException unavailable){return false;}
        }
        if(mixin.endsWith(".StarlightConesMixin")||mixin.endsWith(".StarlightConesSplitMixin")){
            var provider=list==null?null:list.getModFileById("trstarlight");
            if(provider==null)return false;
            try{
                var path=provider.getFile().getFilePath();
                if(!java.nio.file.Files.isRegularFile(path))return false;
                var d=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),d)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(d.digest()).equals(
                    "7dd4342d931daeec3befcc0cdfdf354bdc4b7b73171b124d7b0196d8e055fdee");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException unavailable){return false;}
        }
        if(mixin.contains(".XzsSovereignRays")||mixin.contains(".XzsHeatBlade")||mixin.contains(".XzsIceHail")){
            var provider=list==null?null:list.getModFileById("tensuraxzs");
            if(provider==null)return false;
            try{
                var path=provider.getFile().getFilePath();
                if(!java.nio.file.Files.isRegularFile(path))return false;
                var d=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),d)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(d.digest()).equals(
                    "2b1953c83fcacdd9da0b468d766b08d577e56d840fd37bce823cb88895bbe6ea");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException unavailable){return false;}
        }
        if(mixin.endsWith(".OriginsHeldFieldSkillMixin")||mixin.endsWith(".OriginsHeldFieldEntityMixin")){
            var origins=list==null?null:list.getModFileById("trorigins");
            if(origins==null)return false;
            try{
                var path=origins.getFile().getFilePath();
                if(!java.nio.file.Files.isRegularFile(path))return false;
                var d=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),d)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(d.digest()).equals(
                    "0eb8d2c57a782c6a88df3ffc2e6bc9f38f6569a0c5e1ab78d5f4a00f00e9fa3a");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException unavailable){return false;}
        }
        if(mixin.endsWith(".ScopedMysticPhaserMixin")||mixin.endsWith(".MysticDischargePressMixin")||mixin.endsWith(".MysticDissonancePressMixin")||mixin.endsWith(".MysticZekromPressMixin")
                ||mixin.endsWith(".StagnatorPulseMixin")||mixin.endsWith(".MysticPulseMixin")||mixin.endsWith(".MysticCorrosionPulseMixin")||mixin.endsWith(".ScopedMysticButcherMixin")||mixin.endsWith(".ScopedMysticHardenMixin")||mixin.endsWith(".ScopedMysticCorroderMixin")||mixin.contains(".ScopedMysticCounter")||mixin.endsWith(".ScopedMysticKyuremPulseMixin")||mixin.contains(".ScopedMysticGriefRadial")||mixin.endsWith(".ScopedCaptivatorMixin")||mixin.contains(".ScopedMysticFixation")||mixin.endsWith(".MysticismBreathPressedMixin")
                ||mixin.endsWith(".MysticismBreathHeldMixin")||mixin.endsWith(".ReshiramNativeFinishMixin")){
            var mod=list==null?null:list.getModFileById("mysticism");
            if(mod==null)return false;
            try {
                var path=mod.getFile().getFilePath();
                if(!java.nio.file.Files.isRegularFile(path))return false;
                var d=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),d)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(d.digest()).equals(
                    "61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException unavailable){return false;}
        }
        if(mixin.endsWith(".FortunaCoatMixin") || mixin.endsWith(".ExcitationMixin") || (mixin.endsWith(".FoxStanceMammonMixin")||mixin.endsWith(".ScopedFoxVeldoraBreathMixin")||mixin.contains(".ScopedFoxHellSniperMixins$")||mixin.contains(".ScopedFoxSpecialtyMixins$"))){
            var fox=list==null?null:list.getModFileById("foxablazeultimate");
            if(fox==null||fox.getMods().stream().noneMatch(i->i.getModId().equals("foxablazeultimate")&&i.getVersion().toString().equals("1.0.6.6")))return false;
            try {
                var path=fox.getFile().getFilePath();
                if(!java.nio.file.Files.isRegularFile(path)||java.nio.file.Files.size(path)>16_000_000)return false;
                var d=java.security.MessageDigest.getInstance("SHA-256");
                try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),d)){
                    in.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(d.digest()).equals(
                    "90cab0f9274f804e2e6eafac15dd1521385d317a563a0583661e089d911e5472");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException e){return false;}
        }
        var mod=list==null?null:list.getModFileById("trnightmare");
        if(mixin.endsWith(".ScopedBalinProminenceMixin")||mixin.contains(".ScopedHeavenDrop")||mixin.contains(".ScopedSwordHorn")||mixin.contains(".ScopedHachimanAura")||mixin.contains(".ScopedCorpseRite")||mixin.contains(".ScopedZeroGravityMixins$")||mixin.contains(".ScopedKillingArts")||mixin.contains(".ScopedCompanionDragonForceMixins$")||mixin.contains(".ScopedWitchesWrath")||mixin.contains(".ScopedArkProtectionMixins$")||mixin.contains(".ScopedEarthConstructMixins$")||mixin.contains(".ScopedBenedictionMixin")||mixin.contains(".ScopedFireChantBeamMixins")||mixin.contains(".ScopedArkTwin")||mixin.contains(".ScopedMultidimensionalBarrier")||mixin.contains(".ScopedNightmareStances")||mixin.endsWith(".ScopedBloodConvergenceChargeMixin")||mixin.contains(".ScopedWoeHeavyHeartMixins")||mixin.contains(".ScopedWoeRest")||mixin.contains(".ScopedNativeSevererBladeMixins$Warp")||mixin.contains(".ScopedRisingDragon")||mixin.contains(".ScopedSwallow")||mixin.contains(".ScopedSpellcraftPriority")||mixin.contains(".ScopedMoonNightBladeMixins")||mixin.contains(".ScopedBattlewillMotionMixins")||mixin.contains(".ScopedDarknessPair")||mixin.contains(".ScopedBlackStormMixins")||mixin.contains(".ScopedNightmareSense")||mixin.contains(".ScopedNightmareFrostBlizzard")||mixin.contains(".ScopedNightmareStarfall")||mixin.contains(".ScopedNightmareVoid")||mixin.contains(".ScopedKindnessMixins$")||mixin.contains(".ScopedSoulPatience")||mixin.contains(".ScopedNightmareHeroHaki")||mixin.contains(".ScopedNightmareDefense")||mixin.endsWith(".ScopedLawCleanseNightMixin")||mixin.endsWith(".ScopedTimedControlUrielMixin")||mixin.endsWith(".ScopedTimedControlSleepMixin")||mixin.contains(".ScopedGrace")||mixin.contains(".ScopedDualDragon")||mixin.contains(".ScopedNightmareHybrid")||mixin.contains(".ScopedBloodTechnique")||mixin.contains(".ScopedBloodDeferred")||mixin.contains(".ScopedPiercingBloodMixins")||mixin.contains(".ScopedCrimsonThorns")||mixin.endsWith(".NightmaresSlayerMarksMixin")||mixin.endsWith(".NightmaresCursedPoisonMixin")
            ||mixin.endsWith(".GrimoirePaymentMixin")||mixin.endsWith(".GlacialCoffinTargetMixin")
            ||mixin.endsWith(".GrimoireSealObserverMixin")||mixin.contains(".SlayerChannel")||mixin.contains(".ScopedDevilZeroth")||mixin.contains(".ScopedGravitySingularity")||mixin.contains(".ScopedSlayerHazard")||mixin.contains(".ScopedSlayerStrike")||mixin.contains(".ScopedSkyCyclone")||mixin.contains(".ScopedMushroomFallout")||mixin.contains(".ScopedArcaneBeam")||mixin.contains(".ScopedNightmarePhoton")||mixin.contains(".ScopedNightmareDrill")||mixin.contains(".ScopedGravityGodOrbit")||mixin.endsWith(".ScopedRecoveryWatersMixin")||mixin.endsWith(".DragonForceTickMixin")||mixin.contains(".PairedDragonDrive")||mixin.endsWith(".DragonDashNativeMixin")||mixin.contains(".ScopedGokuencho")||mixin.endsWith(".DemonArtReleaseMixin")||mixin.endsWith(".DemonArtSchedulerMixin")||mixin.endsWith(".ScopedGreyDemonFieldsMixin")||mixin.endsWith(".AppetiteCleanseInvoker")||mixin.endsWith(".SlayerHoldReleaseMixin")||mixin.endsWith(".SlayerFormsHoldMixin")||mixin.endsWith(".SchoolDarkHoldMixin")||mixin.endsWith(".SlayerFormsRushMixin")||mixin.endsWith(".SlayerFormsSlamMixin")||mixin.endsWith(".SlayerFormsLineMixin")||mixin.endsWith(".SlayerFormsBurstMixin")||mixin.endsWith(".SlayerFormsZoneMixin")||mixin.endsWith(".SlayerInvertScopeMixin")||mixin.endsWith(".SlayerCoatingMixin")||mixin.endsWith(".SlayerCoatingPendingMixin")||mixin.endsWith(".SlayerSchoolStepMixin")||mixin.endsWith(".SlayerFormsGravityConeMixin")||mixin.contains(".Molding")||mixin.endsWith(".SchoolSlayerZoneMixin")||mixin.endsWith(".SchoolSlayerShotMixin")||mixin.endsWith(".SchoolSlayerBurstMixin")||mixin.endsWith(".SlayerWardStateAccessor")||mixin.endsWith(".SlayerWardQuietHitMixin")||mixin.endsWith(".GodWindControlMixin")||mixin.endsWith(".SchoolControlMixin")||mixin.contains(".ScopedSteel")||mixin.contains(".ScopedLavaAssault")||mixin.contains(".GrimoireBurst")||mixin.contains(".GrimoireTomb")||mixin.contains(".GrimoireLava")||mixin.contains(".ScopedNativeCleaves")||mixin.contains(".ScopedDragonLightning")||mixin.contains(".ScopedNightmareRadial")||mixin.contains(".ScopedCommandment")||mixin.contains(".ScopedReticence")||mixin.contains(".ScopedSandalphon")||mixin.contains(".ScopedNightmareSlotReactions")||mixin.contains(".ScopedWood")||mixin.contains(".ScopedRequip")||mixin.contains(".ScopedLumin")||mixin.contains(".ScopedPaper")||mixin.contains(".ScopedJuliusReaction")||mixin.contains(".ScopedTime")||mixin.contains(".ScopedTempoField")||mixin.contains(".ScopedSky")||mixin.contains(".ScopedGoldDevil")||mixin.contains(".GrimoireSeeker")||mixin.contains(".ScopedOrpheus")||mixin.contains(".ScopedForestStampede")||mixin.contains(".ScopedNightmareCleave")||mixin.contains(".ScopedNightmareStrike")||mixin.contains(".ScopedPoison")||mixin.contains(".GrimoireScheduled")||mixin.contains(".GrimoirePressure")||mixin.contains(".GrimoireSoul")||mixin.contains(".GrimoireSonic")||mixin.contains(".GrimoireWeather")||mixin.endsWith(".GrimoireCometHeldMixin")||mixin.contains(".GrimoireSphere")||mixin.endsWith(".GrimoireWrathMixin")||mixin.contains(".GrimoireLine")||mixin.contains(".ScopedGravityChants")||mixin.contains(".ScopedCrushingDomain")||mixin.contains(".ScopedShadowChants")||mixin.contains(".ScopedBubbleFields")||mixin.contains(".ScopedStellar")||mixin.contains(".ScopedCrystal")||mixin.contains(".ScopedVoidMagic")||mixin.contains(".ScopedElementalDragon")||mixin.contains(".ScopedElementalSpecial")||mixin.contains(".ScopedShadowDragon")||mixin.contains(".ScopedShadowSacredGrief")||mixin.contains(".ScopedWhiteDragon")||mixin.contains(".ScopedMerlin")){
            if(mod==null)return false;
            try {
                var path=mod.getFile().getFilePath();
                if(!java.nio.file.Files.isRegularFile(path))return false;
                var digest=java.security.MessageDigest.getInstance("SHA-256");
                try(var input=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),digest)){
                    input.transferTo(java.io.OutputStream.nullOutputStream());
                }
                return java.util.HexFormat.of().formatHex(digest.digest()).equals(
                    "46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");
            }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException unavailable){return false;}
        }
        if(mixin.contains(".NightmaresSteel")||mixin.contains(".NightmaresMiasma")){
            var base=list==null?null:list.getModFileById("tensura");
            if(base==null||base.getMods().stream().noneMatch(i->i.getModId().equals("tensura")
                &&i.getVersion().toString().equals("2.0.1.5")))return false;
        }
        return mod!=null&&mod.getMods().stream().anyMatch(i->i.getModId().equals("trnightmare")
            &&i.getVersion().toString().equals("1.0.6.6-neoforge-1.21.1"));
    }
    private static boolean sameBytes(LoadingModList list,String id,String expected){
        var mod=list==null?null:list.getModFileById(id);if(mod==null)return false;
        try{
            var path=mod.getFile().getFilePath();if(!java.nio.file.Files.isRegularFile(path))return false;
            var hash=java.security.MessageDigest.getInstance("SHA-256");
            try(var in=new java.security.DigestInputStream(java.nio.file.Files.newInputStream(path),hash)){
                in.transferTo(java.io.OutputStream.nullOutputStream());
            }
            return java.util.HexFormat.of().formatHex(hash.digest()).equals(expected);
        }catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException unavailable){return false;}
    }
    public void acceptTargets(Set<String> mine,Set<String> others){}
    public List<String> getMixins(){return null;}
    public void preApply(String name,ClassNode target,String mixin,IMixinInfo info){}
    public void postApply(String name,ClassNode target,String mixin,IMixinInfo info){}
}
