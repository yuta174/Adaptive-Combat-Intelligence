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
        if(mixin.endsWith(".ScopedCorePaidDodgeManasMixin")||mixin.contains(".ScopedHeroHakiManas")){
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
        if(mixin.contains(".ScopedCorePaidDodge")||mixin.contains(".ScopedGravitySmash")||mixin.contains(".ScopedThunderCoat")||mixin.contains(".ScopedThunderOrb")||mixin.contains(".ScopedChargeLances")||mixin.contains(".ScopedWindTornado")||mixin.contains(".ScopedDeathGain")||mixin.contains(".ScopedReflectorEcho")||mixin.contains(".ScopedSharedFlameBreath")||mixin.contains(".ScopedBlizzard")||mixin.contains(".ScopedFlameJail")||mixin.contains(".ScopedFlameBurn")||mixin.endsWith(".ScopedFireJailBodyMixin")||mixin.endsWith(".ScopedFlareCircleBodyMixin")||mixin.endsWith(".ScopedFlameNativeBurnMixin")||mixin.contains(".ScopedAspectualJail")||mixin.contains(".AspectualJail")||mixin.endsWith(".ScopedCoreMortalFearMixin")||mixin.endsWith(".ScopedMortalFearDamageMixin")||mixin.endsWith(".ScopedLawCleanseCoreMixin")||mixin.endsWith(".ScopedTimedControlPrisonMixin")||mixin.endsWith(".ScopedTimedControlPrisonEffectMixin")||mixin.endsWith(".ScopedTimedControlDrowsinessMixin")||mixin.contains(".ScopedHazyPetal")||mixin.contains(".ScopedNativeBladeDash")||mixin.contains(".ScopedMasteredAnalyst")||mixin.contains(".ScopedCoreUniversalSense")||mixin.endsWith(".ScopedCoreDodgeReadMixin")||mixin.contains(".ScopedCoreFlight")||mixin.contains(".ScopedCoreCube")||mixin.contains(".ScopedCoreThunder")||mixin.contains(".ScopedCoreMusician")||mixin.contains(".ScopedNativeShield")||mixin.contains(".ScopedCoreDarkBeam")||mixin.contains(".ScopedCoreBloodBeam")||mixin.contains(".ScopedCoreBeam")||mixin.contains(".ScopedCoreCloud")||mixin.endsWith(".ScopedCoreSleepReleaseMixin")||mixin.endsWith(".ScopedIcicleSpearMixin")||mixin.endsWith(".ScopedMudSpearsMixin")||mixin.endsWith(".ScopedCoreSlothRestMixin")||mixin.contains(".ScopedCoreHaki")||mixin.endsWith(".ArcaneSenseForeignMixin")||mixin.contains(".ScopedGravityBurden")||mixin.endsWith(".ScopedGravityFloatLaunchMixin")||mixin.contains(".ScopedFireWall")||mixin.contains(".ScopedCutConfigs")||mixin.endsWith(".ScopedSlashLaunchMixin")||mixin.endsWith(".ScopedCutLaunchMixin")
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
        if(mixin.contains(".ScopedTrAddonCrystalDust")){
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
        if(mixin.endsWith(".BloodWispBladePressMixin")||mixin.contains(".ScopedAscensionBloodArea")||mixin.contains(".ScopedAscensionHalo")){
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
        if(mixin.endsWith(".MysticDischargePressMixin")||mixin.endsWith(".MysticDissonancePressMixin")||mixin.endsWith(".MysticZekromPressMixin")
                ||mixin.endsWith(".StagnatorPulseMixin")||mixin.endsWith(".MysticPulseMixin")||mixin.endsWith(".MysticCorrosionPulseMixin")||mixin.contains(".ScopedMysticCounter")||mixin.contains(".ScopedMysticFixation")||mixin.endsWith(".MysticismBreathPressedMixin")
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
        if(mixin.endsWith(".FortunaCoatMixin") || mixin.endsWith(".ExcitationMixin") || mixin.endsWith(".FoxStanceMammonMixin")){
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
        if(mixin.contains(".ScopedSoulPatience")||mixin.contains(".ScopedNightmareHeroHaki")||mixin.contains(".ScopedNightmareDefense")||mixin.endsWith(".ScopedLawCleanseNightMixin")||mixin.endsWith(".ScopedTimedControlUrielMixin")||mixin.endsWith(".ScopedTimedControlSleepMixin")||mixin.contains(".ScopedGrace")||mixin.contains(".ScopedDualDragon")||mixin.contains(".ScopedNightmareHybrid")||mixin.contains(".ScopedBloodTechnique")||mixin.contains(".ScopedBloodDeferred")||mixin.contains(".ScopedCrimsonThorns")||mixin.endsWith(".NightmaresSlayerMarksMixin")||mixin.endsWith(".NightmaresCursedPoisonMixin")
            ||mixin.endsWith(".GrimoirePaymentMixin")||mixin.endsWith(".GlacialCoffinTargetMixin")
            ||mixin.endsWith(".GrimoireSealObserverMixin")||mixin.contains(".SlayerChannel")||mixin.contains(".ScopedDevilZeroth")||mixin.contains(".ScopedGravitySingularity")||mixin.contains(".ScopedGravityGodOrbit")||mixin.endsWith(".ScopedRecoveryWatersMixin")||mixin.endsWith(".DragonForceTickMixin")||mixin.contains(".PairedDragonDrive")||mixin.endsWith(".DragonDashNativeMixin")||mixin.contains(".ScopedGokuencho")||mixin.endsWith(".DemonArtReleaseMixin")||mixin.endsWith(".DemonArtSchedulerMixin")||mixin.endsWith(".ScopedGreyDemonFieldsMixin")||mixin.endsWith(".AppetiteCleanseInvoker")||mixin.endsWith(".SlayerHoldReleaseMixin")||mixin.endsWith(".SlayerFormsHoldMixin")||mixin.endsWith(".SchoolDarkHoldMixin")||mixin.endsWith(".SlayerFormsRushMixin")||mixin.endsWith(".SlayerFormsSlamMixin")||mixin.endsWith(".SlayerFormsLineMixin")||mixin.endsWith(".SlayerFormsBurstMixin")||mixin.endsWith(".SlayerFormsZoneMixin")||mixin.endsWith(".SlayerInvertScopeMixin")||mixin.endsWith(".SlayerCoatingMixin")||mixin.endsWith(".SlayerCoatingPendingMixin")||mixin.endsWith(".SlayerSchoolStepMixin")||mixin.endsWith(".SlayerFormsGravityConeMixin")||mixin.contains(".Molding")||mixin.endsWith(".SchoolSlayerZoneMixin")||mixin.endsWith(".SchoolSlayerShotMixin")||mixin.endsWith(".SchoolSlayerBurstMixin")||mixin.endsWith(".SlayerWardStateAccessor")||mixin.endsWith(".SlayerWardQuietHitMixin")||mixin.endsWith(".GodWindControlMixin")||mixin.endsWith(".SchoolControlMixin")||mixin.contains(".ScopedSteel")||mixin.contains(".ScopedLavaAssault")||mixin.contains(".GrimoireBurst")||mixin.contains(".GrimoireTomb")||mixin.contains(".GrimoireLava")||mixin.contains(".ScopedNativeCleaves")||mixin.contains(".ScopedDragonLightning")||mixin.contains(".ScopedNightmareRadial")||mixin.contains(".ScopedCommandment")||mixin.contains(".ScopedReticence")||mixin.contains(".ScopedSandalphon")||mixin.contains(".ScopedWood")||mixin.contains(".ScopedRequip")||mixin.contains(".ScopedLumin")||mixin.contains(".ScopedPaper")||mixin.contains(".ScopedJuliusReaction")||mixin.contains(".ScopedTime")||mixin.contains(".ScopedSky")||mixin.contains(".ScopedGoldDevil")||mixin.contains(".GrimoireSeeker")||mixin.contains(".ScopedOrpheus")||mixin.contains(".ScopedForestStampede")||mixin.contains(".ScopedNightmareCleave")||mixin.contains(".ScopedNightmareStrike")||mixin.contains(".ScopedPoison")||mixin.contains(".GrimoireScheduled")||mixin.contains(".GrimoirePressure")||mixin.contains(".GrimoireSoul")||mixin.contains(".GrimoireSonic")||mixin.contains(".GrimoireWeather")||mixin.endsWith(".GrimoireCometHeldMixin")||mixin.contains(".GrimoireSphere")||mixin.endsWith(".GrimoireWrathMixin")||mixin.contains(".GrimoireLine")||mixin.contains(".ScopedGravityChants")||mixin.contains(".ScopedShadowChants")||mixin.contains(".ScopedBubbleFields")||mixin.contains(".ScopedStellar")||mixin.contains(".ScopedCrystal")||mixin.contains(".ScopedVoidMagic")||mixin.contains(".ScopedElementalDragon")||mixin.contains(".ScopedElementalSpecial")||mixin.contains(".ScopedShadowDragon")||mixin.contains(".ScopedWhiteDragon")||mixin.contains(".ScopedMerlin")){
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
    public void acceptTargets(Set<String> mine,Set<String> others){}
    public List<String> getMixins(){return null;}
    public void preApply(String name,ClassNode target,String mixin,IMixinInfo info){}
    public void postApply(String name,ClassNode target,String mixin,IMixinInfo info){}
}
