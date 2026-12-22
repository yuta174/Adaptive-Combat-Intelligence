package dev.tensura.aci;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;

import com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareLavaMagicConfig;
import com.github.hvnbael.trnightmare.ability.magic.fire.lava.LavaMagic;
import dev.tensura.aci.mixin.GrimoireLavaState;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareGreatTombMagicConfig;
import dev.tensura.aci.mixin.GrimoireTombState;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareVoidMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareStellarMagicConfig;
import com.github.hvnbael.trnightmare.ability.magic.space.star.StellarMagic;
import com.github.hvnbael.trnightmare.ability.magic.crystal.CrystalMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareCrystalMagicConfig;
import dev.tensura.aci.mixin.ScopedCrystalState;
import com.github.hvnbael.trnightmare.ability.magic.space.star.StarConstellation;
import dev.tensura.aci.mixin.ScopedStellarState;
import com.github.hvnbael.trnightmare.entity.voidserpent.GravityWellEntity;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.StormSurge;
import com.github.hvnbael.trnightmare.ability.magic.wind.skydragon.SkyDragonMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSkyDragonMagicConfig;
import dev.tensura.aci.mixin.ScopedSkyStrikeState;
import dev.tensura.aci.mixin.ScopedElementalSpecialState;
import com.github.hvnbael.trnightmare.ability.magic.dualdragon.DualDragon;
import com.github.hvnbael.trnightmare.ability.magic.fire.firedragon.FireDragonMagic;
import com.github.hvnbael.trnightmare.ability.magic.lightning.lightningdragon.LightningDragonMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareFireDragonMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareLightningDragonMagicConfig;
import dev.tensura.aci.mixin.ScopedElementalDragonKitState;
import dev.tensura.aci.mixin.ScopedElementalDragonFireState;
import dev.tensura.aci.mixin.ScopedElementalDragonLightningState;
import com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareShadowDragonMagicConfig;
import dev.tensura.aci.mixin.ScopedShadowDragonState;
import io.github.manasmods.tensura.ability.SkillUtils;
import com.github.hvnbael.trnightmare.ability.magic.light.dragon.WhiteDragonMagic;
import com.github.hvnbael.trnightmare.ability.magic.earth.wood.WoodMagic;
import com.github.hvnbael.trnightmare.ability.magic.earth.steel.SteelMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareWhiteDragonMagicConfig;
import dev.tensura.aci.mixin.ScopedWhiteDragonState;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import com.github.hvnbael.trnightmare.ability.magic.shadow.ShadowMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareShadowMagicConfig;
import dev.tensura.aci.mixin.ScopedShadowChantsState;
import dev.tensura.aci.mixin.ScopedBubbleFieldsState;
import com.github.hvnbael.trnightmare.ability.magic.water.bubble.BubbleMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareBubbleMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareGravityMagicConfig;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSeekers;
import dev.tensura.aci.mixin.GrimoireSeekerState;
import dev.tensura.aci.mixin.GrimoirePressureState;
import dev.tensura.aci.mixin.GrimoireSphereState;
import dev.tensura.aci.mixin.ScopedGravityChantsBulletState;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import net.minecraft.world.damagesource.DamageSource;
import com.github.hvnbael.trnightmare.ability.magic.misc.MiscSpellTargets;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareGrimoireMagicConfig;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.phys.AABB;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;

/** Source-only draft. Native Grimoire debit, cast, damage, FX and scheduler; only the original mob foe is eligible. */
public enum GrimoireBursts implements AciApi.Adapter {
    INPUT(0), BARRAGE(1);
    private final int slotMode;
    GrimoireBursts(int mode){slotMode=mode;}
    public static final String CRYSTAL="com.github.hvnbael.trnightmare.ability.magic.crystal.";
    public static final String STELLAR="com.github.hvnbael.trnightmare.ability.magic.space.star.";
    public static final String VOID="com.github.hvnbael.trnightmare.ability.magic.voidmagic.";
    public static final String VOID_ENTITIES="com.github.hvnbael.trnightmare.entity.voidserpent.";
    public static final String FIRE_DRAGON="com.github.hvnbael.trnightmare.ability.magic.fire.firedragon.";
    public static final String LIGHTNING_DRAGON="com.github.hvnbael.trnightmare.ability.magic.lightning.lightningdragon.";
    public static final String SHADOW_DRAGON="com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.";
    public static final String WHITE="com.github.hvnbael.trnightmare.ability.magic.light.dragon.";
    public static final String BUBBLE="com.github.hvnbael.trnightmare.ability.magic.water.bubble.";
    public static final String SHADOW="com.github.hvnbael.trnightmare.ability.magic.shadow.";
    public static final String GRAVITY="com.github.hvnbael.trnightmare.ability.magic.gravity.";
    public static final String LAVA="com.github.hvnbael.trnightmare.ability.magic.fire.lava.";
    public static final String TOMB="com.github.hvnbael.trnightmare.ability.magic.greattomb.";
    private static final String PREFIX="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$";
    private record Lane(String type,int windup,double cost,int cooldown,double range,int span,int jobs){
        boolean lava(){return lavaPool()||type.equals("LavaFlowMagic");}
        boolean lavaPool(){return type.equals("LavaPoolMagic");}
        boolean tomb(){return tombHeart()||type.equals("ChainDragonLightningMagic");}
        boolean tombHeart(){return type.equals("GraspHeartMagic");}
        int seekers(){return switch(type){case "AncientDeathRancor","HomingSoulmass"->5;case "StarsOfRuin"->12;default->0;};}
        boolean orbit(){return type.equals("HomingSoulmass");}
        boolean grounded(){return type.equals("Judradjim")||type.equals("ChaosStorm");}
        boolean crystalStorm(){return type.equals("CrystalShardStormMagic");}
        boolean crystalPrism(){return type.equals("PrismBeamMagic");}
        boolean crystal(){return crystalStorm()||crystalPrism();}
        int delayedBurstKind(){return crystalStorm()?4:stellar();}
        int stellar(){return switch(type){case "BlackStarMagic"->1;case "FallingHeavenMagic"->2;case "SevenStarJudgementMagic"->3;default->0;};}
        double starRange(){return stellar()==1?32:stellar()==2?48:40;}
        double starRadius(){return stellar()==1?10:stellar()==2?21:stellar()==3?13:12;}
        boolean voidMagic(){return voidRay()||voidCrush()||voidWell()||zeroGravity();}
        boolean zeroGravity(){return type.equals("ZeroGravityMagic");}
        boolean voidRay(){return type.equals("VoidRayMagic");}
        boolean voidCrush(){return type.equals("GravitonCrushMagic");}
        boolean voidWell(){return type.equals("GravityWellMagic");}
        double voidReach(){return voidRay()?40:voidCrush()?28:30;}
        boolean extraDragon(){return fireWhip()||ragingBolt();}
        boolean fireWhip(){return type.equals("FireDragonWingAttackMagic");}
        boolean ragingBolt(){return type.equals("RagingBoltMagic");}
        boolean portableStrike(){return skyStrike()||extraDragon();}
        boolean skyStrike(){return skyDrill()||skyRoar()||type.equals("SkyDragonWingAttackMagic");}
        boolean skyDrill(){return type.equals("SkyDrillMagic");}
        boolean skyRoar(){return type.equals("SkyDragonRoarMagic");}
        boolean elementalDragon(){return fireDragon()||lightningDragon();}
        boolean fireDragon(){return type.equals("FireDragonRoarMagic")||lotus()||fireBall();}
        boolean lotus(){return type.equals("CrimsonLotusFlameBladeMagic");}
        boolean fireBall(){return type.equals("FireDragonBrilliantFlameMagic");}
        boolean newFireChant(){return lotus()||fireBall();}
        boolean halberd(){return type.equals("HeavenlyHalberdMagic");}
        boolean thunder(){return type.equals("RoaringThunderMagic");}
        boolean newLightningChant(){return halberd()||thunder();}
        boolean boundedDragonChant(){return newFireChant()||newLightningChant()||skyDrill();}
        int dragonCharge(){return lotus()?8:fireBall()?4:thunder()?16:skyDrill()?2097152:0;}
        boolean exactDebit(){return zeroGravity()||crushing()||soulZone()||sonic()||weather()||wrath()||sphere()||boundedDragonChant()||shadowStep()||whiteClaw()||darkDragonCrash()||darkDragonGrief();}
        int fireMaxPulses(){return lotus()?5:4;}
        double fireLength(){return lotus()?16:10;}
        double fireHalf(){return lotus()?25:20;}
        double fireScope(){return fireLength()+2;}
        float fireDamage(){return lotus()?140f:55f;}

        boolean lightningDragon(){return type.equals("LightningDragonRoarMagic")||newLightningChant();}
        boolean shadowDragon(){return darkDragonRoar()||darkDragonWing()||darkDragonSlash()||darkDragonCrash()||darkDragonGrief();}
        boolean darkDragonRoar(){return type.equals("ShadowDragonRoarMagic");}
        boolean darkDragonWing(){return type.equals("ShadowDragonWingAttackMagic");}
        boolean darkDragonSlash(){return type.equals("ShadowDragonSlashMagic");}
        boolean darkDragonCrash(){return type.equals("ShadowDragonCrashMagic");}
        boolean darkDragonGrief(){return type.equals("ShadowDragonSacredGriefMagic");}
        boolean white(){return whiteRoar()||whiteNova()||whiteBreath()||whiteRay()||whiteClaw();}
        boolean whiteClaw(){return type.equals("WhiteDragonClawMagic");}
        boolean whiteRoar(){return type.equals("WhiteDragonRoarMagic");}
        boolean whiteNova(){return type.equals("WhiteDragonHolyNovaMagic");}
        boolean whiteRay(){return type.equals("WhiteDragonHolyRayMagic");}
        boolean whiteBreath(){return type.equals("WhiteDragonHolyBreathMagic");}
        boolean bubble(){return bubbleShot()||abyss()||type.equals("SeaOfFoamMagic");}
        boolean bubbleShot(){return type.equals("BubbleShotMagic");}
        boolean abyss(){return type.equals("AbyssalBubbleMagic");}
        boolean shadowStep(){return type.equals("ShadowStepMagic");}
        boolean shadow(){return tide()||shadowStep()||type.equals("ShadowSpikesMagic");}
        boolean tide(){return type.equals("UmbralTideMagic");}
        boolean gravity(){return crushing()||press()||graviton()||weightless()||type.equals("RepulseMagic");}
        boolean crushing(){return type.equals("CrushingDomainMagic");}
        boolean weightless(){return type.equals("WeightlessZoneMagic");}
        boolean graviton(){return type.equals("GravitonBulletMagic");}
        boolean press(){return type.equals("GravityPressMagic");}
        boolean line(){return type.equals("Zoltraak");}
        int mode(){return line()&&jobs>0?1:0;}
        boolean toll(){return type.equals("SoulToll");}
        boolean danse(){return type.equals("DanseMacabre");}
        boolean soulZone(){return toll()||danse();}
        boolean zone(){return zero()||type.equals("Silence")||soulZone();}
        boolean resonance(){return type.equals("Resonance");}
        boolean shatter(){return type.equals("ShatterNote");}
        boolean sphere(){return type.equals("FairySphere");}
        boolean wrath(){return type.equals("WrathOfTheGods");}
        boolean sonic(){return resonance()||shatter();}
        boolean rain(){return type.equals("ViolentRain");}
        boolean swarm(){return type.equals("SwarmOfFlies");}
        boolean weather(){return rain()||swarm();}
        String zoneKind(){return toll()?"TOLL":danse()?"DANSE":zero()?"ZERO":"SILENCE";}
        double zoneRadius(){return toll()?14:danse()?12:zero()?12:10;}
        boolean zero(){return type.equals("AbsoluteZero");}
        int rootJobs(){return swarm()?4:grounded()?type.equals("Judradjim")?7:12:line()?jobs:jobs>0?1:0;}
        int nativeStrikes(){return swarm()||grounded()||line()&&jobs>0?rootJobs():1;}
        boolean nested(){return type.equals("FairyLaw")||type.equals("ChaosStorm");}
        double nativeAim(){return switch(type){
            case "ChainDragonLightningMagic"->32;case "GraspHeartMagic"->25;case "DarkMoon"->32;case "FairyGlitter"->48;case "Vollzanbel"->28;
            case "AncientDeathRancor","StarsOfRuin"->40;case "HomingSoulmass"->14;case "Judradjim"->32;case "Silence","GravityPressMagic","WeightlessZoneMagic"->24;case "Zoltraak"->40;case "Resonance"->32;case "ShatterNote"->28;case "GravitonBulletMagic"->28;case "UmbralTideMagic","AbyssalBubbleMagic"->32;case "SeaOfFoamMagic","BubbleShotMagic"->28;default->0;};}
    }
    private static final Map<String,Lane> LANES=Map.ofEntries(
        Map.entry("frost_nova",new Lane("FrostNova",20,20000,25,8,0,0)),
        Map.entry("dark_moon",new Lane("DarkMoon",60,70000,90,24,26,1)),
        Map.entry("fairy_glitter",new Lane("FairyGlitter",60,150000,120,24,30,1)),
        Map.entry("fairy_law",new Lane("FairyLaw",100,200000,300,24,38,2)),
        Map.entry("vollzanbel",new Lane("Vollzanbel",40,45000,30,24,14,1)),
        Map.entry("ancient_death_rancor",new Lane("AncientDeathRancor",40,35000,35,23,200,0)),
        Map.entry("homing_soulmass",new Lane("HomingSoulmass",25,18000,30,13,700,0)),
        Map.entry("stars_of_ruin",new Lane("StarsOfRuin",30,30000,25,23,80,0)),
        Map.entry("judradjim",new Lane("Judradjim",30,30000,20,22,24,7)),
        Map.entry("chaos_storm",new Lane("ChaosStorm",35,35000,35,9,56,24)),
        Map.entry("silence",new Lane("Silence",30,30000,90,22,200,0)),
        Map.entry("absolute_zero",new Lane("AbsoluteZero",30,35000,90,10,200,0)),
        Map.entry("soul_toll",new Lane("SoulToll",30,25000,60,10,400,0)),
        Map.entry("danse_macabre",new Lane("DanseMacabre",30,40000,60,10,400,0)),
        Map.entry("resonance",new Lane("Resonance",15,12000,25,7,200,0)),
        Map.entry("shatter_note",new Lane("ShatterNote",6,8000,3,22,0,0)),
        Map.entry("swarm_of_flies",new Lane("SwarmOfFlies",12,10000,6,8,15,4)),
        Map.entry("violent_rain",new Lane("ViolentRain",20,8000,10,8,600,0)),
        Map.entry("fairy_sphere",new Lane("FairySphere",40,120000,180,18,160,0)),
        Map.entry("wrath_of_the_gods",new Lane("WrathOfTheGods",30,30000,30,6.5,0,0)),
        Map.entry("zoltraak",new Lane("Zoltraak",8,3000,3,28,0,0)),
        Map.entry("gravity_press",new Lane("GravityPressMagic",10,1000,6,22,0,0)),
        Map.entry("repulse",new Lane("RepulseMagic",1,800,8,5.5,0,0)),
        Map.entry("graviton_bullet",new Lane("GravitonBulletMagic",10,1200,4,23,50,0)),
        Map.entry("weightless_zone",new Lane("WeightlessZoneMagic",30,16000,25,21,160,0)),
        Map.entry("crushing_domain",new Lane("CrushingDomainMagic",60,70000,90,10,200,0)),
        Map.entry("shadow_step",new Lane("ShadowStepMagic",1,1000,6,12,40,0)),
        Map.entry("shadow_spikes",new Lane("ShadowSpikesMagic",10,1200,6,9,0,0)),
        Map.entry("umbral_tide",new Lane("UmbralTideMagic",60,63000,90,24,200,0)),
        Map.entry("sea_of_foam",new Lane("SeaOfFoamMagic",50,49000,60,24,240,0)),
        Map.entry("abyssal_bubble",new Lane("AbyssalBubbleMagic",60,70000,90,27,120,0)),
        Map.entry("bubble_shot",new Lane("BubbleShotMagic",10,800,3,24,44,0)),
        Map.entry("sky_drill",new Lane("SkyDrillMagic",40,78000,60,22,40,0)),
        Map.entry("sky_dragon_roar",new Lane("SkyDragonRoarMagic",10,12000,10,11,20,0)),
        Map.entry("sky_dragon_wing_attack",new Lane("SkyDragonWingAttackMagic",1,1400,4,5.5,6,0)),
        Map.entry("white_dragon_claw",new Lane("WhiteDragonClawMagic",1,1200,2,4.4,0,0)),
        Map.entry("white_dragon_roar",new Lane("WhiteDragonRoarMagic",20,14000,10,23,0,0)),
        Map.entry("white_dragon_holy_nova",new Lane("WhiteDragonHolyNovaMagic",10,9000,8,4.4,0,0)),
        Map.entry("white_dragon_holy_breath",new Lane("WhiteDragonHolyBreathMagic",15,10000,12,7.25,80,0)),
        Map.entry("white_dragon_holy_ray",new Lane("WhiteDragonHolyRayMagic",40,75000,60,24,40,0)),
        Map.entry("shadow_dragon_roar",new Lane("ShadowDragonRoarMagic",20,12000,10,9,40,0)),
        Map.entry("shadow_dragon_wing_attack",new Lane("ShadowDragonWingAttackMagic",1,1000,2,3.5,0,0)),
        Map.entry("shadow_dragon_slash",new Lane("ShadowDragonSlashMagic",1,1200,3,10,0,0)),
        Map.entry("shadow_dragon_crash",new Lane("ShadowDragonCrashMagic",10,15000,12,16,14,0)),
        Map.entry("shadow_dragon_sacred_grief",new Lane("ShadowDragonSacredGriefMagic",40,75000,60,22,56,0)),
        Map.entry("fire_dragon_wing_attack",new Lane("FireDragonWingAttackMagic",1,1400,4,4.5,6,0)),
        Map.entry("raging_bolt",new Lane("RagingBoltMagic",1,18000,12,25,30,0)),
        Map.entry("fire_dragon_roar",new Lane("FireDragonRoarMagic",10,12000,10,9,40,0)),
        Map.entry("crimson_lotus_exploding_flame_blade",new Lane("CrimsonLotusFlameBladeMagic",40,75000,60,14,20,0)),
        Map.entry("fire_dragon_brilliant_flame",new Lane("FireDragonBrilliantFlameMagic",20,15000,12,24,32,0)),
        Map.entry("lightning_dragon_roar",new Lane("LightningDragonRoarMagic",10,14000,10,23,0,0)),
        Map.entry("lightning_dragon_heavenly_halberd",new Lane("HeavenlyHalberdMagic",10,16000,10,26,18,0)),
        Map.entry("roaring_thunder",new Lane("RoaringThunderMagic",40,78000,60,5.5,10,0)),
        Map.entry("crystal_shard_storm",new Lane("CrystalShardStormMagic",50,56000,60,23,100,0)),
        Map.entry("prism_beam",new Lane("PrismBeamMagic",10,1200,5,20,0,0)),
        Map.entry("chain_dragon_lightning",new Lane("ChainDragonLightningMagic",20,25000,15,26,0,0)),
        Map.entry("grasp_heart",new Lane("GraspHeartMagic",40,90000,60,20,20,1)),
        Map.entry("lava_pool",new Lane("LavaPoolMagic",20,12000,20,20,200,0)),
        Map.entry("lava_flow",new Lane("LavaFlowMagic",20,14000,15,14,30,0)),
        Map.entry("black_star",new Lane("BlackStarMagic",30,16000,15,22,60,0)),
        Map.entry("falling_heaven",new Lane("FallingHeavenMagic",100,80000,120,24,40,0)),
        Map.entry("seven_star_judgement",new Lane("SevenStarJudgementMagic",60,63000,60,23,48,0)),
        Map.entry("starless_ray",new Lane("VoidRayMagic",60,8000,6,24,0,0)),
        Map.entry("graviton_crush",new Lane("GravitonCrushMagic",40,6000,10,23,0,0)),
        Map.entry("gravity_well",new Lane("GravityWellMagic",60,12000,15,24,80,0)),
        Map.entry("zero_gravity",new Lane("ZeroGravityMagic",40,5000,12,8,0,0)));
    private static final Lane ZOLTRAAK_BARRAGE=new Lane("Zoltraak",8,4000,4,24,15,6);
    private static final Set<ResourceLocation> ZOMBIE_CASTS=Set.of(
        ResourceLocation.parse("tensura:fire_bolt"),ResourceLocation.parse("tensura:water_cutter"),
        ResourceLocation.parse("tensura:acid_shell"),ResourceLocation.parse("tensura:healer"));
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    public interface FlightRecord {
        Frame aci$flight();
        void aci$flight(Frame f);
    }
    public interface PressureRecord {
        Frame aci$pressure();
        void aci$pressure(Frame f);
        LivingEntity aci$caster();
        ServerLevel aci$level();
        Vec3 aci$center();
        double aci$radius();
    }
    public interface GravityField extends PressureRecord {long aci$until();}
    public interface ShadowField extends GravityField {ShadowMagic.Hit aci$hit();}
    public interface BubbleField extends GravityField {BubbleMagic.Hit aci$hit();}
    public interface StellarRecord {
        Frame aci$stars();
        void aci$stars(Frame value);
        LivingEntity aci$stellarOwner();
        ServerLevel aci$stellarLevel();
        DamageSource aci$stellarDamage();
    }
    public interface VoidWell {
        Frame aci$voidWell();
        void aci$voidWell(Frame f);
        UUID aci$owner();
        DamageSource aci$source();
        float aci$damage();
        float aci$implode();
        double aci$pull();
        int aci$life();
        float aci$radius();
    }
    public interface LavaRecord {
        Frame aci$lavaFrame();
        void aci$lavaFrame(Frame f);
        LavaMagic.Striker aci$lavaStriker();
        ServerLevel aci$lavaWorld();
        long aci$lavaStart();
        Vec3 aci$lavaSpot();
    }
    public interface SkyStrikeRecord {
        Frame aci$skyStrike();
        void aci$skyStrike(Frame f);
        DragonSlayerKit.Striker aci$skyStriker();
        ServerLevel aci$skyWorld();
        long aci$skyStart();
        default LivingEntity aci$markedFoe(){return null;}
    }
    public interface LightningDragonOccupant {
        DragonSlayerKit.Striker aci$lightStriker();
    }
    public interface LightningDragonRecord extends LightningDragonOccupant {
        Frame aci$lightScope();
        void aci$lightScope(Frame f);
        ServerLevel aci$lightWorld();
    }
    public interface LightningSpear extends LightningDragonRecord {
        Vec3 aci$lightPos();
        Vec3 aci$lightDir();
        double aci$lightTravel();
        Set<Integer> aci$nativeHits();
    }
    public interface LightningDome extends LightningDragonRecord {
        LivingEntity aci$nativeCenter();
        Vec3 aci$nativePoint();
        long aci$nativeDue();
    }
    public interface FireDragonBall {
        Frame aci$ballScope();
        void aci$ballScope(Frame f);
        DragonSlayerKit.Striker aci$ballStriker();
        ServerLevel aci$ballWorld();
        Vec3 aci$ballPos();
        Vec3 aci$ballDir();
        double aci$ballTravel();
    }
    public interface FireDragonBreath {
        Frame aci$elementalCast();
        void aci$elementalCast(Frame f);
        DragonSlayerKit.Striker aci$striker();
        ServerLevel aci$level();
        long aci$start();
        int aci$span();
        int aci$interval();
        double aci$length();
        double aci$half();
        float aci$damage();
        int aci$maxHits();
        float aci$burn();
        double aci$knockback();
        boolean aci$lotus();
    }
    public interface DarkDragonRoar {
        Frame aci$darkDragon();
        void aci$darkDragon(Frame f);
        ShadowDragonMagic.Cast aci$cast();
        ServerLevel aci$level();
        long aci$start();
        float aci$damage();
    }
    public interface WhiteRay {
        Frame aci$whiteRay();
        void aci$whiteRay(Frame f);
        WhiteDragonMagic.Cast aci$cast();
        List<?> aci$targets();
        List<?> aci$lances();
        ServerLevel aci$level();
        float aci$lanceDamage();
        float aci$cap();
    }
    public interface WhiteLance {
        LivingEntity aci$target();
        Vec3 aci$pos();
        Vec3 aci$vel();
        long aci$born();
        void aci$cancel();
    }
    public interface WhiteBreath {
        Frame aci$whiteBreath();
        void aci$whiteBreath(Frame f);
        WhiteDragonMagic.Cast aci$cast();
        ServerLevel aci$level();
        long aci$start();
        float aci$perPulse();
    }
    public interface BubbleShot {
        Frame aci$shot();
        void aci$shot(Frame frame);
        ServerLevel aci$level();
        BubbleMagic.Hit aci$hit();
        Vec3 aci$position();
        Vec3 aci$direction();
        double aci$speed();
        double aci$reach();
        float aci$damage();
    }
    public interface GravityProjectile {
        Frame aci$graviton();
        void aci$graviton(Frame frame);
        ServerLevel aci$level();
        LivingEntity aci$caster();
        DamageSource aci$source();
        Vec3 aci$position();
        Vec3 aci$direction();
        double aci$speed();
        double aci$reach();
        boolean aci$rock();
        float aci$damage();
    }
    private static final class ProfileChanged extends RuntimeException {ProfileChanged(){super(null,null,false,false);}}
    public static final class Frame {
        Object sphere;
        final Mob actor,foe;final ManasSkillInstance skill;final Lane lane;final ServerLevel world;final long born;final int key;
        boolean paying,paid,accepted,revoked,body,orbit,nestedJob,burnIssued;int jobs,roots,depth,strikes,launched,lines; boolean firingLine,gravityWork,gravityMoved; Vec3 anchor;
        GrimoireSeekers.Spec spec; PressureRecord zone; GravityProjectile graviton; Vec3 blastPoint; DamageSource firstGravity, secondGravity; ShadowMagic.Hit shadowHit; boolean shadowWork,bubbleImplode; BubbleMagic.Hit bubbleHit; int bubbleShots;
        StellarRecord stellarRecord; Vec3 stellarOrigin; DamageSource stellarSource;
        GravityWellEntity voidWell; Vec3 voidAnchor; boolean voidClip; ScopedZeroGravity.Lift zeroLift;
        ScopedCrushingGravity.Body crushingDomain;
        LavaRecord lavaRecord; long lavaTick=Long.MIN_VALUE;
        SkyStrikeRecord skyStrike;
        FireDragonBreath fireDragon; DragonSlayerKit.Striker dragonStriker; long dragonPulse=Long.MIN_VALUE;
        FireCharge charge; boolean chargeStopped; FireDragonBall fireBall; Vec3 ballImpact;
        Vec3 shadowStepOrigin,shadowStepSpot; boolean shadowStepEntered,shadowStepped,shadowAmbushed;
        Object shadowAmbush;
        LightningDragonRecord lightningRecord;
        DamageSource fireSplitOne,fireSplitTwo;
        DarkDragonRoar darkRoar; ScopedShadowDragonCrash.Body darkCrash; ScopedShadowSacredGrief.Body darkGrief; ShadowDragonMagic.Cast darkCast; MobEffectInstance darkBlind;
        long darkPulse=Long.MIN_VALUE; Vec3 darkLanding; boolean darkMoved;
        DamageSource soulZoneSource; boolean danseSpentChecked,soulDeathQueued;
        Object resonance; DamageSource resonanceSource; boolean resonantBurst,shockNoted;
        Object rain; DamageSource rainSource; long rainUpkeep=Long.MIN_VALUE,rainPulse=Long.MIN_VALUE,swarmPulse=Long.MIN_VALUE;
        int swarmBleed;
        boolean wrathPush;
        WhiteClawMark whiteClaw; boolean whiteClawLethal; WhiteBreath whiteBreath; WhiteRay whiteRay; WhiteLance whiteLance; WhiteDragonMagic.Cast whiteCast; MobEffectInstance whiteWeakness; long whiteLast=Long.MIN_VALUE;
        Frame(Mob actor,Mob foe,ManasSkillInstance skill,Lane lane,ServerLevel world,int key){
            this.actor=actor;this.foe=foe;this.skill=skill;this.lane=lane;this.world=world;this.key=key;this.born=world.getGameTime();
        }
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>(), ACI_FLIGHT=new ThreadLocal<>();
    private static final class FireCharge {
        final Mob actor,foe;final ManasSkillInstance skill;final Lane lane;final ServerLevel world;final int key;
        final long born;
        long[] value;int prior=-1;boolean charged,foreign;
        FireCharge(Mob actor,Mob foe,ManasSkillInstance skill,Lane lane,ServerLevel world,int key){
            this.actor=actor;this.foe=foe;this.skill=skill;this.lane=lane;this.world=world;this.key=key;this.born=world.getGameTime();
        }
    }
    private static final Map<LivingEntity,FireCharge> FIRE_CHARGES=new WeakHashMap<>();
    private static boolean SKY_DRILL_USED, DARK_CRASH_USED, DARK_GRIEF_USED;
    private static final ThreadLocal<FireCharge> CHARGE_INPUT=new ThreadLocal<>();
    private static final Map<Mob,Frame> PENDING=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&(Settings.grimoireBursts||Settings.grimoireSeekers||Settings.grimoireScheduled||Settings.grimoirePressure||Settings.grimoireSoulZones||Settings.grimoireSonicMarks||Settings.grimoireWeather||Settings.grimoireWrath||Settings.grimoireFairySphere||Settings.grimoireBeams||Settings.grimoireBarrage||Settings.scopedGravityChants||Settings.scopedCrushingDomain||Settings.scopedShadowChants||Settings.scopedShadowStep||Settings.scopedBubbleFields||Settings.scopedWhiteDragon||Settings.scopedWhiteClaw||Settings.scopedShadowDragon||Settings.scopedShadowDragonCrash||Settings.scopedShadowSacredGrief||Settings.scopedElementalDragon||Settings.scopedFireChants||Settings.scopedLightningChants||Settings.scopedVoidMagic||Settings.scopedZeroGravity||Settings.scopedStellar||Settings.scopedCrystals||Settings.scopedSkyStrikes||Settings.scopedSkyDrill||Settings.scopedGreatTomb||Settings.scopedElementalStrikes||Settings.scopedLavaFields)
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair();}
    private static Lane route(ManasSkillInstance i,int mode){
        var id=i==null?null:i.getSkillId();
        if(!enabled()||id==null||!"trnightmare".equals(id.getNamespace()))return null;
        var r=LANES.get(id.getPath());
        if(r==null||!i.getSkill().getClass().getName().equals((r.gravity()?GRAVITY:r.shadow()?SHADOW:r.bubble()?BUBBLE:r.white()?WHITE:r.shadowDragon()?SHADOW_DRAGON:r.fireDragon()||r.fireWhip()?FIRE_DRAGON:r.lightningDragon()||r.ragingBolt()?LIGHTNING_DRAGON:r.voidMagic()?VOID:r.stellar()!=0?STELLAR:r.crystal()?CRYSTAL:r.skyStrike()?ScopedSkySupport.PKG:r.tomb()?TOMB:r.lava()?LAVA:PREFIX)+r.type))return null;
        if(r.line()){
            if(i.getModes()!=2)return null;
            return mode==0&&Settings.grimoireBeams?r:mode==1&&Settings.grimoireBarrage?ZOLTRAAK_BARRAGE:null;
        }
        return mode==0&&i.getModes()==1&&(r.crushing()?Settings.scopedCrushingDomain&&VerifiedLanes.pinnedCore():r.gravity()?Settings.scopedGravityChants:r.shadowStep()?Settings.scopedShadowStep:r.shadow()?Settings.scopedShadowChants:r.bubble()?Settings.scopedBubbleFields:r.whiteClaw()?Settings.scopedWhiteClaw&&VerifiedLanes.pinnedCore():r.white()?Settings.scopedWhiteDragon:r.darkDragonCrash()?Settings.scopedShadowDragonCrash&&VerifiedLanes.pinnedCore():r.darkDragonGrief()?Settings.scopedShadowSacredGrief&&VerifiedLanes.pinnedCore():r.shadowDragon()?Settings.scopedShadowDragon:r.newFireChant()?Settings.scopedFireChants:r.newLightningChant()?Settings.scopedLightningChants:r.elementalDragon()?Settings.scopedElementalDragon:r.zeroGravity()?Settings.scopedZeroGravity&&VerifiedLanes.pinnedCore():r.voidMagic()?Settings.scopedVoidMagic:r.stellar()!=0?Settings.scopedStellar:r.crystal()?Settings.scopedCrystals:r.skyStrike()?(r.skyDrill()?Settings.scopedSkyDrill&&VerifiedLanes.pinnedCore():Settings.scopedSkyStrikes):r.extraDragon()?Settings.scopedElementalStrikes:r.tomb()?Settings.scopedGreatTomb:r.lava()?Settings.scopedLavaFields:r.sphere()?Settings.grimoireFairySphere&&VerifiedLanes.pinnedCore():r.wrath()?Settings.grimoireWrath&&VerifiedLanes.pinnedCore():r.weather()?Settings.grimoireWeather&&VerifiedLanes.pinnedCore():r.sonic()?Settings.grimoireSonicMarks&&VerifiedLanes.pinnedCore():r.soulZone()?Settings.grimoireSoulZones&&VerifiedLanes.pinnedCore():r.zone()?Settings.grimoirePressure:r.grounded()?Settings.grimoireScheduled
                     :r.seekers()!=0?Settings.grimoireSeekers:Settings.grimoireBursts)?r:null;
    }
    static List<AciApi.Adapter> adapters(ManasSkillInstance i){
        var a=route(i,0);var b=route(i,1);
        if(a!=null&&b!=null)return List.of(BARRAGE,INPUT);
        return a!=null?List.of(INPUT):b!=null?List.of(BARRAGE):List.of();
    }
    static boolean tracked(AciApi.Adapter a){return a==INPUT||a==BARRAGE;}
    private static boolean config(Lane r){
        var c=NightmareGrimoireMagicConfig.get();
        return switch(r.type){
            case "FairySphere" -> c.FairySphere.castTicks==40&&c.FairySphere.magiculeCost==120000
                &&c.FairySphere.cooldown==180&&c.FairySphere.radius==14&&c.FairySphere.durationTicks==160;
            case "FrostNova" -> c.FrostNova.castTicks==20&&c.FrostNova.magiculeCost==20000&&c.FrostNova.cooldown==25
                &&c.FrostNova.radius==10&&c.FrostNova.damage==180&&c.FrostNova.freezeTicks==80;
            case "DarkMoon" -> c.DarkMoon.castTicks==60&&c.DarkMoon.magiculeCost==70000&&c.DarkMoon.cooldown==90
                &&c.DarkMoon.range==32&&c.DarkMoon.fallTicks==26&&c.DarkMoon.damage==1600&&c.DarkMoon.radius==9
                &&c.DarkMoon.weakenTicks==200&&c.DarkMoon.frostTicks==100;
            case "FairyGlitter" -> c.FairyGlitter.castTicks==60&&c.FairyGlitter.magiculeCost==150000&&c.FairyGlitter.cooldown==120
                &&c.FairyGlitter.range==48&&c.FairyGlitter.convergeTicks==30&&c.FairyGlitter.damage==9000
                &&c.FairyGlitter.splashRadius==4&&c.FairyGlitter.splashShare==.25;
            case "FairyLaw" -> c.FairyLaw.castTicks==100&&c.FairyLaw.magiculeCost==200000&&c.FairyLaw.cooldown==300
                &&c.FairyLaw.radius==40&&c.FairyLaw.chargeTicks==14&&c.FairyLaw.spreadTicks==24&&c.FairyLaw.damage==4000;
            case "Vollzanbel" -> c.Vollzanbel.castTicks==40&&c.Vollzanbel.magiculeCost==45000&&c.Vollzanbel.cooldown==30
                &&c.Vollzanbel.range==28&&c.Vollzanbel.blastDelay==14&&c.Vollzanbel.damage==1200
                &&c.Vollzanbel.radius==7&&c.Vollzanbel.burnTicks==100;
            case "AncientDeathRancor" -> c.AncientDeathRancor.range==40&&c.AncientDeathRancor.spirits==5&&c.AncientDeathRancor.riseTicks==20
                &&c.AncientDeathRancor.speed==.55&&c.AncientDeathRancor.turn==.1&&c.AncientDeathRancor.damage==280&&c.AncientDeathRancor.lifeTicks==200&&c.AncientDeathRancor.cooldown==35;
            case "HomingSoulmass" -> c.HomingSoulmass.orbs==5&&c.HomingSoulmass.hoverTicks==600&&c.HomingSoulmass.launchRange==14
                &&c.HomingSoulmass.launchInterval==12&&c.HomingSoulmass.speed==.8&&c.HomingSoulmass.turn==.25&&c.HomingSoulmass.damage==150
                &&c.HomingSoulmass.lifeTicks==100&&c.HomingSoulmass.cooldown==30;
            case "StarsOfRuin" -> c.StarsOfRuin.range==40&&c.StarsOfRuin.stars==12&&c.StarsOfRuin.starInterval==3
                &&c.StarsOfRuin.speed==1.3&&c.StarsOfRuin.turn==.22&&c.StarsOfRuin.damage==110&&c.StarsOfRuin.lifeTicks==80&&c.StarsOfRuin.cooldown==25;
            case "Judradjim" -> c.Judradjim.range==32&&c.Judradjim.bolts==7&&c.Judradjim.boltInterval==4
                &&c.Judradjim.spread==8&&c.Judradjim.damage==300&&c.Judradjim.boltRadius==2.5&&c.Judradjim.cooldown==20;
            case "ChaosStorm" -> c.ChaosStorm.radius==10&&c.ChaosStorm.pillars==12&&c.ChaosStorm.pillarInterval==4
                &&c.ChaosStorm.warnTicks==12&&c.ChaosStorm.pillarRadius==2&&c.ChaosStorm.damage==260&&c.ChaosStorm.burnTicks==80&&c.ChaosStorm.cooldown==35;
            case "LavaPoolMagic" -> {
                var g=NightmareLavaMagicConfig.get();var q=g.LavaPool;
                yield g.General.elementShare==.3f&&q.castTicks==20&&q.magiculeCost==12000&&q.cooldown==20&&q.aimRange==24
                    &&q.radius==6&&q.durationTicks==200&&q.damagePerSecond==29f&&q.burnSeconds==3f&&q.slownessAmplifier==1;
            }
            case "LavaFlowMagic" -> {
                var g=NightmareLavaMagicConfig.get();var q=g.LavaFlow;
                yield g.General.elementShare==.3f&&q.castTicks==20&&q.magiculeCost==14000&&q.cooldown==15&&q.width==5
                    &&q.length==16&&q.durationTicks==30&&q.damage==72.5f&&q.burnSeconds==5f&&q.pushStrength==.55;
            }
            case "ChainDragonLightningMagic" -> {
                var q=NightmareGreatTombMagicConfig.get().ChainDragonLightning;
                yield q.castTicks==20&&q.magiculeCost==25000&&q.cooldown==15&&q.damage==280f&&q.damageLossPerJump==.1
                    &&q.maxTargets==8&&q.range==32&&q.jumpRange==12&&q.jumpDelay==3;
            }
            case "GraspHeartMagic" -> {
                var q=NightmareGreatTombMagicConfig.get().GraspHeart;
                yield q.castTicks==40&&q.magiculeCost==90000&&q.cooldown==60&&q.range==25&&q.damage==500f
                    &&q.killEpRatio==.4&&q.killsPlayers&&!q.killsBosses&&q.stunTicks==60&&q.crushDelay==20;
            }
            case "CrystalShardStormMagic" -> {
                var q=NightmareCrystalMagicConfig.get().CrystalShardStorm;
                yield q.castTicks==50&&q.magiculeCost==56000&&q.cooldown==60&&q.aimRange==32&&q.radius==10
                    &&q.durationTicks==100&&q.hitInterval==10&&q.damage==36f&&q.maxHitsPerTarget==10&&q.burstRadius==4
                    &&q.burstDamage==160f&&q.burstKnockback==.8;
            }
            case "PrismBeamMagic" -> {
                var q=NightmareCrystalMagicConfig.get().PrismBeam;
                yield q.castTicks==10&&q.magiculeCost==1200&&q.cooldown==5&&q.range==24&&q.splitRange==16
                    &&q.splitCount==3&&q.splitAngle==30&&q.damage==67.5f&&q.splitDamage==42.19f&&q.beamRadius==.35;
            }
            case "BlackStarMagic" -> {
                var q=NightmareStellarMagicConfig.get().BlackStar;
                yield q.castTicks==30&&q.magiculeCost==16000&&q.cooldown==15&&q.aimRange==32&&q.hoverHeight==1.5
                    &&q.pullTicks==60&&q.pullRadius==8&&q.pullStrength==.32&&q.implosionRadius==5&&q.damage==217.5f;
            }
            case "FallingHeavenMagic" -> {
                var q=NightmareStellarMagicConfig.get().FallingHeaven;
                yield q.castTicks==100&&q.magiculeCost==80000&&q.cooldown==120&&q.aimRange==48&&q.fallTicks==40
                    &&q.spawnHeight==48&&q.size==3.5f&&q.damage==800f&&q.radius==10&&q.shockwaveRadius==18
                    &&q.shockwaveDamage==120f&&q.knockback==1.6;
            }
            case "SevenStarJudgementMagic" -> {
                var q=NightmareStellarMagicConfig.get().SevenStarJudgement;
                yield q.castTicks==60&&q.magiculeCost==63000&&q.cooldown==60&&q.aimRange==40&&q.spread==7
                    &&q.height==14&&q.pillarRadius==2.5&&q.damage==160f&&q.firstPillarDelay==24&&q.pillarInterval==4;
            }
            case "VoidRayMagic" -> {
                var q=NightmareVoidMagicConfig.get().VoidRay;
                yield q.castTime==3&&q.magiculeCost==8000&&q.cooldown==6&&q.range==40&&q.damage==70&&q.damageMastered==140;
            }
            case "GravitonCrushMagic" -> {
                var q=NightmareVoidMagicConfig.get().GravitonCrush;
                yield q.castTime==2&&q.magiculeCost==6000&&q.cooldown==10&&q.range==28&&q.radius==7
                    &&q.damage==40&&q.damageMastered==80&&q.pinDuration==4&&q.pinLevel==1;
            }
            case "ZeroGravityMagic" -> {
                var q=NightmareVoidMagicConfig.get().ZeroGravity;
                yield q.castTime==2&&q.magiculeCost==5000&&q.cooldown==12&&q.radius==10F&&q.duration==3&&q.slamDamageMastered==50F;
            }
            case "GravityWellMagic" -> {
                var q=NightmareVoidMagicConfig.get().GravityWell;
                yield q.castTime==3&&q.magiculeCost==12000&&q.cooldown==15&&q.range==30&&q.radius==9
                    &&q.duration==4&&q.pulseDamage==8&&q.implodeDamage==60&&q.implodeDamageMastered==120;
            }
            case "FireDragonWingAttackMagic" -> {
                var q=NightmareFireDragonMagicConfig.get().WingAttack;
                yield q.magiculeCost==1400&&q.cooldown==4&&q.reach==5&&q.arcDegrees==160&&q.sweepTicks==6
                    &&q.damage==70f&&q.knockback==1.4&&q.burnSeconds==3;
            }
            case "RagingBoltMagic" -> {
                var q=NightmareLightningDragonMagicConfig.get().RagingBolt;
                yield q.magiculeCost==18000&&q.cooldown==12&&q.range==32&&q.delayTicks==30&&q.damage==300f
                    &&q.splashRadius==3&&q.splashDamage==80f;
            }
            case "FireDragonBrilliantFlameMagic" -> {
                var q=NightmareFireDragonMagicConfig.get().BrilliantFlame;
                yield q.castTicks==20&&q.magiculeCost==15000&&q.cooldown==12&&q.speed==1.4&&q.range==40
                    &&q.hitRadius==1&&q.damage==220f&&q.explosionRadius==5&&q.explosionDamage==80f&&q.burnSeconds==5f&&q.knockback==1.2;
            }
            case "CrimsonLotusFlameBladeMagic" -> {
                var q=NightmareFireDragonMagicConfig.get().CrimsonLotus;
                yield q.castTicks==40&&q.magiculeCost==75000&&q.cooldown==60&&q.length==16&&q.coneDegrees==50
                    &&q.durationTicks==20&&q.pulseTicks==4&&q.totalDamage==700f&&q.burnSeconds==8&&q.knockback==.3;
            }
            case "FireDragonRoarMagic" -> {
                var q=NightmareFireDragonMagicConfig.get().Roar;
                yield q.castTicks==10&&q.magiculeCost==12000&&q.cooldown==10&&q.length==10&&q.coneDegrees==40
                    &&q.durationTicks==40&&q.pulseTicks==10&&q.pulseDamage==55&&q.burnSeconds==5&&q.knockback==.25;
            }
            case "HeavenlyHalberdMagic" -> {
                var q=NightmareLightningDragonMagicConfig.get().HeavenlyHalberd;
                yield q.castTicks==10&&q.magiculeCost==16000&&q.cooldown==10&&q.speed==2.5&&q.range==40&&q.hitRadius==.9&&q.damage==260f;
            }
            case "RoaringThunderMagic" -> {
                var q=NightmareLightningDragonMagicConfig.get().RoaringThunder;
                yield q.castTicks==40&&q.magiculeCost==78000&&q.cooldown==60&&q.reach==6&&q.radius==8&&q.delayTicks==10
                    &&q.centerDamage==750f&&q.damage==300f&&q.knockback==.8;
            }
            case "LightningDragonRoarMagic" -> {
                var q=NightmareLightningDragonMagicConfig.get().Roar;
                yield q.castTicks==10&&q.magiculeCost==14000&&q.cooldown==10&&q.range==25&&q.hitRadius==1
                    &&q.damage==250&&q.chainRange==6&&q.chainTargets==2&&q.chainDamage==125&&q.beamTicks==12;
            }
            case "ShadowDragonCrashMagic" -> ScopedShadowDragonCrash.config();
            case "ShadowDragonSacredGriefMagic" -> ScopedShadowSacredGrief.config();
            case "ShadowDragonRoarMagic" -> {
                var q=NightmareShadowDragonMagicConfig.get().ShadowDragonRoar;
                yield q.castTicks==20&&q.magiculeCost==12000&&q.cooldown==10&&q.length==10&&q.coneAngle==20
                    &&q.durationTicks==40&&q.pulseTicks==10&&q.pulseDamage==55&&q.masteredPulseDamage==82.5f&&q.blindnessTicks==60;
            }
            case "ShadowDragonWingAttackMagic" -> {
                var q=NightmareShadowDragonMagicConfig.get().ShadowDragonWingAttack;
                yield q.magiculeCost==1000&&q.cooldown==2&&q.reach==4&&q.arcDegrees==150&&q.height==2.5
                    &&q.damage==75&&q.masteredDamage==112.5f&&q.knockback==.6;
            }
            case "ShadowDragonSlashMagic" -> {
                var q=NightmareShadowDragonMagicConfig.get().ShadowDragonSlash;
                yield q.magiculeCost==1200&&q.cooldown==3&&q.range==12&&q.gap==.8&&q.damage==110&&q.masteredDamage==165;
            }
            case "SkyDrillMagic" -> ScopedSkyDrill.config();
            case "SkyDragonRoarMagic" -> {
                var q=NightmareSkyDragonMagicConfig.get().Roar;
                yield q.castTicks==10&&q.magiculeCost==12000&&q.cooldown==10&&q.durationTicks==20&&q.pulseTicks==5
                    &&q.length==12&&q.coneDegrees==35&&q.pulseDamage==55f&&q.knockback==.6&&q.deflectProjectiles&&q.deleteSpells;
            }
            case "SkyDragonWingAttackMagic" -> {
                var q=NightmareSkyDragonMagicConfig.get().WingAttack;
                yield q.magiculeCost==1400&&q.cooldown==4&&q.reach==6&&q.arcDegrees==160&&q.sweepTicks==6
                    &&q.bladeDamage==75f&&q.pull==.4;
            }
            case "WhiteDragonClawMagic" -> {
                var q=NightmareWhiteDragonMagicConfig.get().WhiteDragonClaw;
                yield q.magiculeCost==1200&&q.cooldown==2&&q.reach==4.5&&q.sweepAngle==40
                    &&q.damage==100f&&q.masteredDamage==150f&&q.markSeconds==10&&q.leashDistance==6&&q.leashPull==.35;
            }
            case "WhiteDragonRoarMagic" -> {
                var q=NightmareWhiteDragonMagicConfig.get().WhiteDragonRoar;
                yield q.castTicks==20&&q.magiculeCost==14000&&q.cooldown==10&&q.range==25&&q.beamRadius==1
                    &&q.damage==240&&q.masteredDamage==360&&q.darkMultiplier==1.5f;
            }
            case "WhiteDragonHolyNovaMagic" -> {
                var q=NightmareWhiteDragonMagicConfig.get().HolyNova;
                yield q.castTicks==10&&q.magiculeCost==9000&&q.cooldown==8&&q.reach==4.5
                    &&q.damage==240&&q.masteredDamage==360&&q.knockback==2;
            }
            case "WhiteDragonHolyRayMagic" -> {
                var q=NightmareWhiteDragonMagicConfig.get().HolyRay;
                yield q.castTicks==40&&q.magiculeCost==75000&&q.cooldown==60&&q.range==32&&q.lances==12
                    &&q.lanceDamage==60&&q.masteredLanceDamage==90&&q.targetCap==700&&q.masteredTargetCap==1050
                    &&q.speed==1.3&&q.maxFlightTicks==40;
            }
            case "WhiteDragonHolyBreathMagic" -> {
                var q=NightmareWhiteDragonMagicConfig.get().HolyBreath;
                yield q.castTicks==15&&q.magiculeCost==10000&&q.cooldown==12&&q.length==8&&q.coneAngle==25
                    &&q.durationTicks==80&&q.pulseTicks==10&&q.damagePerSecond==40&&q.masteredDamagePerSecond==60
                    &&q.weaknessAmplifier==1&&q.weaknessTicks==60;
            }
            case "BubbleShotMagic" -> {
                var q=NightmareBubbleMagicConfig.get().BubbleShot;
                yield q.castTicks==10&&q.magiculeCost==800&&q.cooldown==3&&q.bubbleCount==6&&q.fanDegrees==24
                    &&q.speed==.8&&q.range==28&&q.hitRadius==.35&&q.damage==33.75f&&q.knockback==.3;
            }
            case "AbyssalBubbleMagic" -> {
                var q=NightmareBubbleMagicConfig.get().AbyssalBubble;
                yield q.castTicks==60&&q.magiculeCost==70000&&q.cooldown==90&&q.aimRange==32&&q.radius==7
                    &&q.durationTicks==120&&q.damagePerSecond==48&&q.implosionDamage==400&&q.horizontalDamping==.35&&q.implosionPull==.9;
            }
            case "SeaOfFoamMagic" -> {
                var q=NightmareBubbleMagicConfig.get().SeaOfFoam;
                yield q.castTicks==50&&q.magiculeCost==49000&&q.cooldown==60&&q.aimRange==28&&q.radius==12
                    &&q.durationTicks==240&&q.damagePerSecond==24&&q.slownessAmplifier==2&&q.slideStrength==.32
                    &&q.slideInterval==5&&q.allySpeedAmplifier==0&&q.allyDolphinsGrace;
            }
            case "ShadowStepMagic" -> {
                var q=NightmareShadowMagicConfig.get().ShadowStep;
                yield q.castTicks==0&&q.magiculeCost==1000&&q.cooldown==6&&q.range==24&&q.gap==.4
                    &&q.ambushMultiplier==1.4f&&q.ambushTicks==40;
            }
            case "ShadowSpikesMagic" -> {
                var q=NightmareShadowMagicConfig.get().ShadowSpikes;
                yield q.castTicks==10&&q.magiculeCost==1200&&q.cooldown==6&&q.radius==10&&q.damage==40.5f
                    &&q.slownessTicks==40&&q.slownessAmplifier==0;
            }
            case "UmbralTideMagic" -> {
                var q=NightmareShadowMagicConfig.get().UmbralTide;
                yield q.castTicks==60&&q.magiculeCost==63000&&q.cooldown==90&&q.aimRange==32&&q.radius==12&&q.durationTicks==200
                    &&q.damagePerSecond==32&&q.slownessAmplifier==2&&q.blindnessTicks==40&&q.lashIntervalTicks==20
                    &&q.lashDamage==48&&q.sinkPull==.12;
            }
            case "CrushingDomainMagic" -> {
                var g=NightmareGravityMagicConfig.get().CrushingDomain;
                yield g!=null&&g.castTicks==60&&g.magiculeCost==70000&&g.cooldown==90&&g.radius==12D&&g.durationTicks==200
                    &&g.damagePerSecond==40F&&g.slownessAmplifier==3&&g.downwardSpeed==.8D&&g.bossPinTicks==60;
            }
            case "WeightlessZoneMagic" -> {
                var g=NightmareGravityMagicConfig.get().WeightlessZone;
                yield g.castTicks==30&&g.magiculeCost==16000&&g.cooldown==25&&g.aimRange==24
                    &&g.radius==8&&g.durationTicks==160&&g.hoverHeight==2&&g.horizontalDamping==.15
                    &&g.weaknessAmplifier==0&&g.allyJumpAmplifier==2&&g.allyFallImmunityTicks==60
                    &&g.bossAffectTicks==60;
            }
            case "GravitonBulletMagic" -> {
                var g=NightmareGravityMagicConfig.get().GravitonBullet;
                yield g.castTicks==10&&g.magiculeCost==1200&&g.cooldown==4&&g.speed==.6&&g.range==28
                    &&g.dragRadius==3&&g.dragStrength==.18&&g.hitRadius==.45&&g.damage==75.94f
                    &&g.blastRadius==3.5&&g.blastKnockback==.4;
            }
            case "GravityPressMagic" -> {
                var g=NightmareGravityMagicConfig.get().GravityPress;
                yield g.castTicks==10&&g.magiculeCost==1000&&g.cooldown==6&&g.range==24&&g.damage==59.06f
                    &&g.slownessTicks==60&&g.bossSlownessTicks==20&&g.slownessAmplifier==2&&g.slamSpeed==2.5;
            }
            case "RepulseMagic" -> {
                var g=NightmareGravityMagicConfig.get().Repulse;
                yield g.castTicks==0&&g.magiculeCost==800&&g.cooldown==8&&g.radius==6&&g.damage==25.31f
                    &&g.knockback==1.8&&g.lift==.45&&g.affectProjectiles&&g.deflectProjectiles&&g.deflectSpeedMultiplier==1;
            }
            case "Zoltraak" -> c.Zoltraak.castTicks==8&&c.Zoltraak.range==40&&c.Zoltraak.blastMagiculeCost==3000
                &&c.Zoltraak.blastCooldown==3&&c.Zoltraak.blastDamage==220&&c.Zoltraak.blastWidth==.8
                &&c.Zoltraak.barrageMagiculeCost==4000&&c.Zoltraak.barrageCooldown==4&&c.Zoltraak.barrageShots==6
                &&c.Zoltraak.barrageInterval==3&&c.Zoltraak.barrageDamage==60;
            case "Silence" -> c.Silence.castTicks==30&&c.Silence.magiculeCost==30000&&c.Silence.cooldown==90
                &&c.Silence.radius==10&&c.Silence.durationTicks==200&&c.Silence.range==24;
            case "WrathOfTheGods" -> c.WrathOfTheGods.castTicks==30&&c.WrathOfTheGods.magiculeCost==30000&&c.WrathOfTheGods.cooldown==30
                &&c.WrathOfTheGods.radius==8&&c.WrathOfTheGods.damage==550&&c.WrathOfTheGods.knockback==2.6&&c.WrathOfTheGods.lift==.7;
            case "SwarmOfFlies" -> c.SwarmOfFlies.castTicks==12&&c.SwarmOfFlies.magiculeCost==10000&&c.SwarmOfFlies.cooldown==6
                &&c.SwarmOfFlies.range==9&&c.SwarmOfFlies.coneDot==.8&&c.SwarmOfFlies.pulses==4&&c.SwarmOfFlies.pulseTicks==5
                &&c.SwarmOfFlies.damagePerPulse==35&&c.SwarmOfFlies.bleedPerPulse==20&&c.SwarmOfFlies.bleedThreshold==100
                &&c.SwarmOfFlies.bleedHealthShare==.15&&c.SwarmOfFlies.bleedMaxDamage==800;
            case "ViolentRain" -> c.ViolentRain.castTicks==20&&c.ViolentRain.magiculeCost==8000&&c.ViolentRain.cooldown==10
                &&c.ViolentRain.radius==10&&c.ViolentRain.depth==4&&c.ViolentRain.height==10&&c.ViolentRain.durationTicks==600
                &&c.ViolentRain.pulseTicks==10&&c.ViolentRain.damagePerWeight==15&&c.ViolentRain.maxWeight==5&&c.ViolentRain.upkeepPerWeight==400;
            case "Resonance" -> c.Resonance.castTicks==15&&c.Resonance.magiculeCost==12000&&c.Resonance.cooldown==25
                &&c.Resonance.range==32&&c.Resonance.durationTicks==200&&c.Resonance.maxHits==8&&c.Resonance.damagePerHit==60&&c.Resonance.burstRadius==4;
            case "ShatterNote" -> c.ShatterNote.castTicks==6&&c.ShatterNote.magiculeCost==8000&&c.ShatterNote.cooldown==3
                &&c.ShatterNote.range==28&&c.ShatterNote.damage==150&&c.ShatterNote.notesToBreak==4&&c.ShatterNote.noteSeconds==12&&c.ShatterNote.barrierReach==4;
            case "SoulToll" -> c.SoulToll.castTicks==30&&c.SoulToll.magiculeCost==25000&&c.SoulToll.cooldown==60
                &&c.SoulToll.radius==14&&c.SoulToll.durationTicks==400&&c.SoulToll.maxSouls==10&&c.SoulToll.powerPerSoul==.1;
            case "DanseMacabre" -> c.DanseMacabre.castTicks==30&&c.DanseMacabre.magiculeCost==40000&&c.DanseMacabre.cooldown==60
                &&c.DanseMacabre.radius==12&&c.DanseMacabre.durationTicks==400&&c.DanseMacabre.damagePerSecond==40
                &&c.DanseMacabre.magiculeDrainPerSecond==500&&c.DanseMacabre.undeadSpeedLevel==2&&c.DanseMacabre.undeadStrengthLevel==1;
            case "AbsoluteZero" -> c.AbsoluteZero.castTicks==30&&c.AbsoluteZero.magiculeCost==35000
                &&c.AbsoluteZero.cooldown==90&&c.AbsoluteZero.radius==12&&c.AbsoluteZero.durationTicks==200
                &&c.AbsoluteZero.projectileDrag==.55&&c.AbsoluteZero.chillLevel==1;
            default -> false;
        };
    }
    private static boolean loaded(ServerLevel w,Vec3 p,double radius){return loadedExtent(w,p,radius,40);}
    private static boolean loadedExtent(ServerLevel w,Vec3 p,double radius,double maximum){
        if(p==null||!Double.isFinite(p.x)||!Double.isFinite(p.y)||!Double.isFinite(p.z)
            ||!Double.isFinite(radius)||radius<0||radius>maximum)return false;
        int minX=(int)Math.floor((p.x-radius)/16),maxX=(int)Math.floor((p.x+radius)/16);
        int minZ=(int)Math.floor((p.z-radius)/16),maxZ=(int)Math.floor((p.z+radius)/16);
        var manager=w.getChunkSource();
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)if(!manager.hasChunk(x,z))return false;
        return true;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i,Lane r,ServerLevel w){
        return r!=null&&live(a,t,i,r,w,r.range);
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i,Lane r,ServerLevel w,double range){
        return live(a,t,i,r,w,range,false);
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i,Lane r,ServerLevel w,double range,boolean retainNativeMastery){
        if(r==null||route(i,r.mode())!=r||!config(r)||a.getClass()!=(r.danse()?Zombie.class:GoblinEntity.class)
            ||t.getClass()!=(r.danse()?GoblinEntity.class:(r.type.equals("ChaosStorm")||r.zero())?Skeleton.class:Zombie.class)
            ||a.level()!=w||t.level()!=w||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()||t.isInvulnerable()||a.isBaby()||t.isBaby()
            ||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isShiftKeyDown()||a.isUsingItem()||NativeOrigins.changing(a)
            ||a.getTarget()!=t||t.getTarget()!=a||t.isNoAi()||!t.isPickable()||!Combat.eligibleBaseDelayedAttack(a,t)
            ||StockCastOwnership.blocksAci(a)||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)>range*range||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||Grimoire.isThrall(a)||Grimoire.isThrall(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isSubInstance()||i.getMastery()<0
            ||i.isToggled()||i.isMastered(a)&&!retainNativeMastery||!i.canInteractSkill(a))return false;
        var storage=SkillAPI.getSkillsFrom(a);return storage!=null&&storage.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean boundedGround(ServerLevel w,Vec3 p,double radius){
        return loaded(w,p,radius)&&w.getWorldBorder().isWithinBounds(new AABB(p,p).inflate(radius,6,radius));
    }
    private static boolean initialGround(ServerLevel w,Mob a,Mob target,Lane r){
        return !r.grounded()||boundedGround(w,r.type.equals("ChaosStorm")?a.position():target.position(),15);
    }
    private static boolean qualifiedPressure(ServerLevel w,Mob a,Mob t,Lane r){
        if(!r.zone())return true;
        var center=r.zero()||r.soulZone()?a.position():t.position();
        if(r.soulZone()){
            if(!boundedGround(w,center,r.zoneRadius())||!a.onGround()||!t.onGround()
                ||r.toll()&&(t.getHealth()>t.getMaxHealth()*.50f||Grimoire.souls(a)>=10)
                ||r.danse()&&(Grimoire.souls(a)!=0||t.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD)))return false;
            return GrimoirePressureState.aci$zones().stream().noneMatch(e->e instanceof PressureRecord q
                &&q.aci$level()==w&&(q.aci$caster()==a||q.aci$pressure()!=null&&q.aci$pressure().foe==t));
        }
        var status=r.zero()?TensuraMobEffects.getReference(TensuraMobEffects.CHILL)
            :TensuraMobEffects.getReference(TensuraMobEffects.SILENCE);
        if(t.hasEffect(status)||!boundedGround(w,center,r.zero()?12:10))return false;
        // Silence is selected for spell-capable native foes; merely being a Zombie is not enough.
        if(!r.zero()){
            var storage=SkillAPI.getSkillsFrom(t);
            if(storage==null||ZOMBIE_CASTS.stream().noneMatch(id->storage.getSkill(id)
                .filter(x->x.getMastery()>=0&&!x.isSubInstance()&&!x.isTemporarySkill()&&!x.shouldRemove()).isPresent()))return false;
        }
        for(Object effect:GrimoirePressureState.aci$zones())if(effect instanceof PressureRecord q
            &&q.aci$level()==w&&(q.aci$caster()==a||q.aci$pressure()!=null&&q.aci$pressure().foe==t))return false;
        return true;
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane r){
        int mode=r.mode();
        if(!(i.getSkill() instanceof Magic m)||i.onCoolDown(mode)||m.getCastingTime(i,a)!=r.windup
            ||m.getMagiculeCost(a,i,mode)!=r.cost||m.getAuraCost(a,i,mode)!=0||!i.canActivateSkill(a,mode))return false;
        var hp=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return hp!=null&&Double.isFinite(max)&&Double.isFinite(hp.getMagicule())&&hp.getMagicule()>=r.cost+(r.rain()?12000:0)+Math.max(1,max*.10);
    }
    static boolean busy(Mob a){
        var f=PENDING.get(a);if(f==null)return false;
        if(f.revoked||!live(a,f.foe,f.skill,f.lane,f.world,f.lane.range,f.lane.darkDragonCrash()||f.lane.darkDragonGrief())){PENDING.remove(a);f.revoked=true;return false;}
        if(f.world.getGameTime()-f.born>f.lane.span+4){
            PENDING.remove(a);if(!f.lane.swarm())f.revoked=true;return false;
        }
        return true;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return candidate(a,i,0)||candidate(a,i,1);}
    static boolean candidate(Mob a,ManasSkillInstance i,int mode){
        var r=route(i,mode);
        return r!=null&&a.getTarget() instanceof Mob t&&a.level() instanceof ServerLevel w&&!busy(a)
            &&w.getGameTime()>=NEXT.getOrDefault(a,0L)&&live(a,t,i,r,w)&&budget(a,i,r)&&qualifiedPressure(w,a,t,r)&&gravityOpportunity(w,a,t,r)&&shadowOpportunity(w,a,t,r)&&bubbleOpportunity(w,a,t,r)&&whiteOpportunity(w,a,t,r)&&darkDragonOpportunity(w,a,t,r)&&elementalOpportunity(w,a,t,r)&&voidOpportunity(w,a,t,r)&&starOpportunity(w,a,t,r)&&crystalOpportunity(w,a,t,r)&&skyOpportunity(w,a,t,r)&&tombOpportunity(a,t,r)&&extraDragonOpportunity(w,a,t,r)&&lavaOpportunity(w,a,t,r)
            &&sphereOpportunity(w,a,t,r)&&wrathOpportunity(w,a,t,r)&&weatherOpportunity(w,a,t,i,r)&&sonicOpportunity(w,a,t,r)&&(!r.line()||a.distanceToSqr(t)>=16&&boundedGround(w,a.position(),r.mode()==1?40:28))
            &&(r.seekers()==0||(!r.orbit()||!GrimoireSeekerState.aci$orbits().containsKey(a.getUUID()))&&loaded(w,a.position(),40))
            &&loaded(w,a.position(),r.type.equals("FairyLaw")?40:0)&&loaded(w,t.position(),r.type.equals("DarkMoon")?9:7)&&initialGround(w,a,t,r);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i,int mode){
        if(a.getTarget()!=t||!candidate(a,i,mode))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        var r=route(i,mode);
        if(r==null||t.level()!=a.level())return false;
        double nativeAim=r.nativeAim();
        if(nativeAim!=0&&MiscSpellTargets.aimedEnemy(a,nativeAim)!=t)return false;
        if(r.weightless()){
            var aimed=io.github.manasmods.tensura.util.ObjectSelectionHelper.getTargetingEntity(
                LivingEntity.class,a,24,1.5,true,true,true);
            if(aimed!=null&&aimed!=t)return false;
        }
        if(r.crystal()&&a.level() instanceof ServerLevel crystalWorld&&crystalPoint(crystalWorld,a,(Mob)t,r)==null)return false;
        if(r.stellar()!=0&&a.level() instanceof ServerLevel starWorld&&starPoint(starWorld,a,(Mob)t,r)==null)return false;
        if(r.voidMagic()&&a.level() instanceof ServerLevel voidWorld&&!voidAim(voidWorld,a,(Mob)t,r))return false;
        if(r.lava()&&a.level() instanceof ServerLevel lavaWorld&&!lavaAim(lavaWorld,a,(Mob)t,r))return false;
        if(r.shadowStep()&&a.level() instanceof ServerLevel sw&&shadowStepAim(sw,a,(Mob)t)==null)return false;
        if(r.skyStrike()&&!skyAim(a,(Mob)t,r))return false;
        if(r.ragingBolt()&&DragonSlayerKit.lookTarget(a,32)!=t)return false;
        if(r.elementalDragon()&&!elementalAim(a,(Mob)t,r))return false;
        if(r.white()&&!whiteAim(a,(Mob)t,r))return false;
        if(r.shadowDragon()&&a.level() instanceof ServerLevel darkLevel&&!darkDragonAim(darkLevel,a,(Mob)t,r))return false;
        if(r.graviton()&&a.level() instanceof ServerLevel w){
            var dir=a.getLookAngle().normalize();
            var from=a.getEyePosition().add(dir.scale(.9)).add(0,-.2,0);
            return boundedGround(w,from,30)&&t.getBoundingBox().inflate(.45).clip(from,from.add(dir.scale(28))).isPresent();
        }
        return true;
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return slotMode;}
    @Override public double priority(){return slotMode==1?86.5:86;}
    @Override public double range(Mob a,ManasSkillInstance i){var r=route(i,slotMode);return r==null?0:r.range;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){var r=route(i,slotMode);return r==null?0:r.windup;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i,slotMode);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,int mode,Runnable original){
        if(ACTIVE.get()!=null||!aim(a,t,i,mode)||!(t instanceof Mob foe)||!(a.level() instanceof ServerLevel w))return false;
        var f=new Frame(a,foe,i,route(i,mode),w,key);
        if(f.lane.dragonCharge()!=0){
            var q=FIRE_CHARGES.get(a);
            if(!ownsCharging(q)||q.foe!=foe||q.skill!=i||q.key!=key||q.prior!=f.lane.windup-1)return false;
            f.charge=q;
        }
        ACTIVE.set(f);
        try{
            original.run();
            f.accepted=f.paid&&f.body&&i.onCoolDown(mode)
                &&(!(f.lane.boundedDragonChant()||f.lane.darkDragonCrash()||f.lane.darkDragonGrief())||i.getCoolDown(mode)==f.lane.cooldown)
                &&(!f.lane.zeroGravity()||f.zeroLift!=null&&i.getCoolDown(mode)==12)
                &&(!f.lane.whiteClaw()||i.getCoolDown(mode)==2&&(f.whiteClawLethal||f.whiteClaw!=null))
                &&(f.charge==null||f.chargeStopped)
                &&(f.lane.crushing()?f.crushingDomain!=null&&i.getCoolDown(mode)==90:f.lane.shadowStep()?f.shadowStepped&&i.getCoolDown(mode)==6:f.lane.sphere()?f.sphere!=null:f.lane.lava()?f.lavaRecord!=null:f.lane.portableStrike()?f.skyStrike!=null:f.lane.delayedBurstKind()!=0?f.stellarRecord!=null:f.lane.voidWell()?f.voidWell!=null:f.lane.resonance()?f.resonance!=null:f.lane.rain()?f.rain!=null:f.lane.newLightningChant()?f.lightningRecord!=null:f.lane.fireBall()?f.fireBall!=null:f.lane.fireDragon()?f.fireDragon!=null:f.lane.darkDragonCrash()?!f.revoked&&ScopedShadowDragonCrash.started(f.darkCrash):f.lane.darkDragonGrief()?!f.revoked&&f.darkGrief!=null:f.lane.darkDragonRoar()?f.darkRoar!=null:f.lane.darkDragonSlash()?f.darkMoved&&f.strikes==1:f.lane.whiteBreath()?f.whiteBreath!=null:f.lane.whiteRay()?f.whiteRay!=null:(f.lane.zone()||f.lane.weightless()||f.lane.tide()||f.lane.bubble()&&!f.lane.bubbleShot())?f.zone!=null:f.lane.bubbleShot()?f.bubbleShots==6:f.lane.graviton()?f.graviton!=null:f.lane.seekers()>0?(f.lane.orbit()?f.orbit:f.launched==f.lane.seekers()):(f.lane.jobs==0?f.strikes==1:f.roots==f.lane.rootJobs()));
            if(f.accepted&&(f.lane.jobs>0||f.lane.seekers()>0||f.lane.zone()||f.lane.graviton()||f.lane.weightless()||f.lane.crushing()||f.lane.tide()||f.lane.bubble()||f.lane.whiteBreath()||f.lane.whiteRay()||f.lane.darkDragonRoar()||f.lane.darkDragonCrash()||f.lane.darkDragonGrief()||f.lane.fireDragon()||f.lane.newLightningChant()||f.lane.voidWell()||f.lane.delayedBurstKind()!=0||f.lane.portableStrike()||f.lane.lava()||f.lane.resonance()||f.lane.rain()||f.lane.sphere()||f.lane.shadowStep()&&f.shadowAmbush!=null))PENDING.put(a,f);
            return f.accepted;
        } catch(ProfileChanged declined){return false;} finally{
            ACTIVE.remove();
            if(f.zeroLift!=null)ScopedZeroGravity.end(f.zeroLift,f.accepted);
            if(!f.accepted){f.revoked=true;if(f.paid)NEXT.put(a,w.getGameTime()+20L*f.lane.cooldown);}
        }
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null||f.actor!=a)return original.getAsBoolean();
        var slots=TensuraStorages.getAbilityFrom(a);
        if(mode!=f.lane.mode()||i!=f.skill||f.depth!=0||f.paid||f.paying||!aim(f.actor,f.foe,i,mode)
            ||f.lane.dragonCharge()!=0&&!f.chargeStopped
            ||f.lane.skyDrill()&&!ScopedSkyDrill.airReady(f.world,f.foe)
            ||slots==null||!slots.isAbilityInActivePreset(f.key,i.getSkill(),mode))return true;
        f.paying=true;
        try{
            var ep=f.lane.exactDebit()?TensuraStorages.getExistenceFrom(a):null;
            if((f.lane.exactDebit())&&(ep==null||!Double.isFinite(ep.getAura())||!Double.isFinite(ep.getMagicule())))return true;
            double mp=ep==null?0:ep.getMagicule(),ap=ep==null?0:ep.getAura();
            boolean fail=original.getAsBoolean();
            f.paid=!fail&&(!(f.lane.exactDebit())||ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-ep.getMagicule()-f.lane.cost)<1.e-5&&ep.getAura()==ap);
            return !f.paid;
        }finally{f.paying=false;}
    }
    public static void body(ServerLevel w,ManasSkillInstance i,LivingEntity caster,int mode,Runnable original){
        var f=ACTIVE.get();if(f==null||caster!=f.actor){original.run();return;}
        if(f.world!=w||i!=f.skill||mode!=f.lane.mode()||f.body||!f.paid||!live(f.actor,f.foe,i,f.lane,w))return;
        if(f.lane.grounded()&&!initialGround(w,f.actor,f.foe,f.lane))return;
        if(f.lane.sonic()&&!sonicOpportunity(w,f.actor,f.foe,f.lane))return;
        if(f.lane.sphere()&&!sphereOpportunity(w,f.actor,f.foe,f.lane))return;
        if(f.lane.wrath()&&!wrathOpportunity(w,f.actor,f.foe,f.lane))return;
        if(f.lane.weather()&&!weatherOpportunity(w,f.actor,f.foe,f.skill,f.lane))return;
        if(f.lane.type.equals("ChaosStorm"))f.anchor=f.actor.position();
        if(f.lane.zone()){
            if(!qualifiedPressure(w,f.actor,f.foe,f.lane))return;
            if(f.lane.zero()||f.lane.soulZone())f.anchor=f.actor.position();
        }
        if(f.lane.crystal()){
            if(!crystalOpportunity(w,f.actor,f.foe,f.lane)||(f.stellarOrigin=crystalPoint(w,f.actor,f.foe,f.lane))==null)
                throw new ProfileChanged();
        }
        if(f.lane.stellar()!=0){
            if(!starOpportunity(w,f.actor,f.foe,f.lane)||(f.stellarOrigin=starPoint(w,f.actor,f.foe,f.lane))==null)
                throw new ProfileChanged();
        }
        if(f.lane.voidMagic()&&(!voidOpportunity(w,f.actor,f.foe,f.lane)||!voidAim(w,f.actor,f.foe,f.lane)))return;
        if(f.lane.shadowStep()){
            if(!shadowOpportunity(w,f.actor,f.foe,f.lane)||(f.shadowStepSpot=shadowStepAim(w,f.actor,f.foe))==null)throw new ProfileChanged();
            f.shadowStepOrigin=f.actor.position();
        }
        if(f.lane.lava()&&(!lavaOpportunity(w,f.actor,f.foe,f.lane)||!lavaAim(w,f.actor,f.foe,f.lane)))throw new ProfileChanged();
        if(f.lane.tomb()&&(!tombOpportunity(f.actor,f.foe,f.lane)||MiscSpellTargets.aimedEnemy(f.actor,f.lane.nativeAim())!=f.foe))
            throw new ProfileChanged();
        if(f.lane.extraDragon()&&(!extraDragonOpportunity(w,f.actor,f.foe,f.lane)
            ||f.lane.ragingBolt()&&DragonSlayerKit.lookTarget(f.actor,32)!=f.foe))throw new ProfileChanged();
        if(f.lane.skyStrike()&&(!skyOpportunity(w,f.actor,f.foe,f.lane)||!skyAim(f.actor,f.foe,f.lane)))throw new ProfileChanged();
        if(f.lane.elementalDragon()&&(!elementalOpportunity(w,f.actor,f.foe,f.lane)||!elementalAim(f.actor,f.foe,f.lane)))return;
        if(f.lane.shadowDragon()&&(!darkDragonOpportunity(w,f.actor,f.foe,f.lane)||!darkDragonAim(w,f.actor,f.foe,f.lane)))return;
        if(f.lane.white()&&(!whiteOpportunity(w,f.actor,f.foe,f.lane)||!whiteAim(f.actor,f.foe,f.lane)))return;
        f.body=true;
        if(!f.lane.darkDragonCrash()){original.run();return;}
        try{original.run();}
        catch(ProfileChanged changed){f.body=false;f.revoked=true;} // Let native Manas finish its held-input cleanup.
    }
    public interface SphereRecord{
        Frame aci$sphereScope();void aci$sphereScope(Frame frame);
        ServerLevel aci$sphereWorld();LivingEntity aci$sphereCaster();Vec3 aci$sphereCenter();
        double aci$sphereRadius();long aci$sphereUntil();
    }
    private static boolean sphereOpportunity(ServerLevel w,Mob a,Mob foe,Lane r){
        if(!r.sphere())return true;
        return a.getHealth()<a.getMaxHealth()*.8F&&a.onGround()&&foe.onGround()&&a.distanceToSqr(foe)<=36
            &&boundedGround(w,a.position().add(0,1,0),16)
            &&!GrimoireSphereState.aci$spheres().containsKey(a.getUUID());
    }
    public static Object sphereRecord(Map<UUID,Object> nativeMap,Object key,Object raw,Supplier<Object> put){
        var f=ACTIVE.get();
        if(f==null)return put.get();
        if(!f.lane.sphere()||!authority(f)||f.sphere!=null||nativeMap!=GrimoireSphereState.aci$spheres()
            ||!f.actor.getUUID().equals(key)||nativeMap.containsKey(key)||!(raw instanceof SphereRecord body)
            ||body.aci$sphereScope()!=null||body.aci$sphereCaster()!=f.actor||body.aci$sphereWorld()!=f.world
            ||body.aci$sphereRadius()!=14D||body.aci$sphereUntil()!=GrimoireSphereState.aci$clock()+160
            ||!body.aci$sphereCenter().equals(f.actor.position().add(0,1,0))
            ||!sphereOpportunity(f.world,f.actor,f.foe,f.lane))throw new ProfileChanged();
        body.aci$sphereScope(f);f.sphere=raw;
        Object displaced=put.get();
        if(displaced!=null||nativeMap.get(f.actor.getUUID())!=raw)throw new ProfileChanged();
        return null;
    }
    public static boolean sphereOwned(Object raw){
        return raw instanceof SphereRecord r&&r.aci$sphereScope()!=null;
    }
    private static boolean sphereLive(SphereRecord r){
        Frame f=r.aci$sphereScope();
        if(f==null||!f.accepted||PENDING.get(f.actor)!=f||!authority(f)||f.sphere!=r
            ||GrimoireSphereState.aci$spheres().get(f.actor.getUUID())!=r||r.aci$sphereUntil()<=GrimoireSphereState.aci$clock()
            ||!boundedGround(f.world,r.aci$sphereCenter(),16)||f.actor.position().distanceToSqr(r.aci$sphereCenter())>=13*13)return false;
        return !f.actor.isInLiquid()&&!f.foe.isInLiquid()&&!f.foe.isPassenger()&&!f.foe.isVehicle();
    }
    public static long sphereExpiry(Object raw,long until){
        if(!sphereOwned(raw))return until;
        return sphereLive((SphereRecord)raw)?until:Long.MIN_VALUE;
    }
    public static boolean sphereEject(Object raw,Entity t){
        if(!sphereOwned(raw))return true;
        var r=(SphereRecord)raw;
        return t==r.aci$sphereScope().foe&&sphereLive(r);
    }
    public static <T extends Entity> List<T> sphereEntities(Object raw,Predicate<? super T> predicate,
                            Function<Predicate<? super T>,List<T>> nativeList){
        if(!sphereOwned(raw))return nativeList.apply(predicate);
        var r=(SphereRecord)raw;
        if(!sphereLive(r))return List.of();
        return nativeList.apply(e->e==r.aci$sphereScope().foe&&predicate.test(e));
    }
    public static boolean sphereDamage(Object raw,net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent damage){
        if(!sphereOwned(raw))return true;
        var r=(SphereRecord)raw;var f=r.aci$sphereScope();var source=damage.getSource();
        return damage.getEntity()==f.actor&&source.getEntity()==f.foe&&source.getDirectEntity()==f.foe
            &&source.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK)&&sphereLive(r);
    }
    private static boolean authority(Frame f){
        return f.body&&f.paid&&!f.revoked&&f.world.getGameTime()-f.born<=f.lane.span+4
            &&(f.depth==0||f.accepted&&PENDING.get(f.actor)==f)
            &&live(f.actor,f.foe,f.skill,f.lane,f.world);
    }
    public static void schedule(int delay,Runnable original,BiConsumer<Integer,Runnable> nativeQueue){
        var f=ACTIVE.get();if(f==null){nativeQueue.accept(delay,original);return;}
        if(!authority(f)||f.jobs>=f.lane.jobs||delay<0||delay>f.lane.span
            ||f.lane.grounded()&&!boundedGround(f.world,f.anchor,15))return;
        if(f.depth==0){
            if(f.roots>=f.lane.rootJobs()||f.lane.swarm()&&delay!=5*f.roots||f.lane.grounded()&&delay!=4*f.roots||f.lane.line()&&delay!=3*f.roots||f.lane.tombHeart()&&delay!=20)return;
            f.roots++;
        }else{
            if(!f.lane.nested()||f.depth!=1||f.nestedJob||f.lane.grounded()&&delay!=12)return;
            f.nestedJob=true;
        }
        f.jobs++;
        nativeQueue.accept(delay,()->{
            if(ACTIVE.get()!=null||f.revoked||!f.accepted||PENDING.get(f.actor)!=f||!authority(f)
                ||f.lane.grounded()&&!boundedGround(f.world,f.anchor,15))return;
            var saveNested=f.nestedJob;f.nestedJob=false;
            ACTIVE.set(f);f.depth++;
            try{original.run();}catch(ProfileChanged stop){f.revoked=true;}
            finally{f.depth--;ACTIVE.remove();f.nestedJob=saveNested;}
        });
    }
    public static List<LivingEntity> targets(ServerLevel world,LivingEntity caster,Vec3 center,double radius,
                                             Supplier<List<LivingEntity>> original){
        var f=ACTIVE.get();if(f==null||f.actor!=caster)return original.get();
        if(world!=f.world||!authority(f)||!loaded(world,center,radius))return new ArrayList<>();
        var scoped=new ArrayList<LivingEntity>(1);
        for(var x:original.get())if(x==f.foe){scoped.add(x);break;}
        return scoped;
    }
    public static boolean effect(LivingEntity target){
        var f=ACTIVE.get();return f==null||target==f.foe&&authority(f);
    }
    public static void strike(LivingEntity target,Runnable original){
        if(!effect(target))return;
        var f=ACTIVE.get();if(f!=null){if(f.strikes>=f.lane.nativeStrikes())return;f.strikes++;}
        original.run();
    }
    private static void invalidate(Entity entity,Predicate<Frame> matcher){
        var a=ACTIVE.get();if(a!=null&&matcher.test(a))a.revoked=true;
        for(var f:PENDING.values())if(f.world==entity.level()&&matcher.test(f))f.revoked=true;
        for(var f:WHITE_CLAWS)if(f.world==entity.level()&&matcher.test(f))f.revoked=true;
        for(var h:SHATTER.values())if(h.frame.world==entity.level()&&matcher.test(h.frame))h.frame.revoked=true;
        for(var h:SWARM_BLEED.values())if(h.own.world==entity.level()&&matcher.test(h.own))h.own.revoked=true;
    }
    private static void cancelCharges(Predicate<FireCharge> predicate){
        for(var q:new ArrayList<>(FIRE_CHARGES.values()))if(predicate.test(q))finishFireHold(q.actor,q.skill);
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        if(SKY_DRILL_USED&&e.getLevel() instanceof ServerLevel dw&&dw.getServer().isSameThread())ScopedSkyDrill.changed(e.getEntity(),null,true);
        if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())cancelCharges(q->q.actor==e.getEntity()||q.foe==e.getEntity());
        if(e.getLevel() instanceof ServerLevel l&&l.getServer().isSameThread())
            invalidate(e.getEntity(),f->f.actor==e.getEntity()||f.foe==e.getEntity());
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(SKY_DRILL_USED&&!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel dw&&dw.getServer().isSameThread())ScopedSkyDrill.changed(e.getEntity(),e.getNewAboutToBeSetTarget(),false);
        if(!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel w&&w.getServer().isSameThread())
            cancelCharges(q->q.actor==e.getEntity()&&q.foe!=e.getNewAboutToBeSetTarget()
                ||q.foe==e.getEntity()&&q.actor!=e.getNewAboutToBeSetTarget());
        if(!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel l&&l.getServer().isSameThread())
            invalidate(e.getEntity(),f->f.actor==e.getEntity()&&f.foe!=e.getNewAboutToBeSetTarget()
                ||f.foe==e.getEntity()&&f.actor!=e.getNewAboutToBeSetTarget());
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        if(SKY_DRILL_USED)ScopedSkyDrill.stopped(e.getServer());
        if(DARK_CRASH_USED)ScopedShadowDragonCrash.stopped(e.getServer());
        if(DARK_GRIEF_USED)ScopedShadowSacredGrief.stopped(e.getServer());
        cancelCharges(q->q.world.getServer()==e.getServer());
        PENDING.values().removeIf(f->{if(f.world.getServer()!=e.getServer())return false;f.revoked=true;return true;});
        NEXT.keySet().removeIf(a->a.level().getServer()==e.getServer());
        SOULS_DUE.removeIf(q->q.cast().world.getServer()==e.getServer());
        SHATTER.values().removeIf(q->q.frame.world.getServer()==e.getServer());
        SWARM_BLEED.values().removeIf(q->q.own.world.getServer()==e.getServer());
        WHITE_CLAWS.removeIf(f->{if(f.world.getServer()!=e.getServer())return false;f.revoked=true;return true;});
    }
    public static Vec3 groundAnchor(ServerLevel w,LivingEntity a,double range,Supplier<Vec3> stock){
        var f=ACTIVE.get();if(f==null||f.actor!=a)return stock.get();
        if(!f.lane.type.equals("Judradjim")||w!=f.world||range!=32||!authority(f)
            ||MiscSpellTargets.aimedEnemy(a,range)!=f.foe||!initialGround(w,f.actor,f.foe,f.lane))throw new ProfileChanged();
        var result=stock.get();var target=f.foe.position();
        if(result==null||Math.abs(result.x-target.x)>.001||Math.abs(result.z-target.z)>.001
            ||Math.abs(result.y-target.y)>4||!boundedGround(w,result,15))throw new ProfileChanged();
        f.anchor=result;return result;
    }
    public static void groundStrike(LivingEntity t,DamageSource d,float amount,Runnable stock){
        var f=ACTIVE.get();if(f==null){stock.run();return;}
        f.burnIssued=false;
        if(!f.lane.grounded()||!authority(f)||t!=f.foe||!source(f,d)||amount!=(f.lane.type.equals("Judradjim")?300:260)
            ||f.strikes>=f.lane.nativeStrikes())return;
        strike(t,stock);f.burnIssued=f.lane.type.equals("ChaosStorm");
    }
    public static boolean groundBurn(LivingEntity t,int ticks){
        var f=ACTIVE.get();if(f==null)return true;
        boolean ok=f.burnIssued&&t==f.foe&&f.lane.type.equals("ChaosStorm")&&authority(f)&&ticks==80&&t.getClass()==Skeleton.class;
        f.burnIssued=false;return ok;
    }
    public static Vec3 pressureAim(ServerLevel w,LivingEntity a,double ray,Supplier<Vec3> original){
        var f=ACTIVE.get();
        if(f==null||f.actor!=a)return original.get();
        if(!f.lane.type.equals("Silence")||w!=f.world||ray!=24||!authority(f)
            ||MiscSpellTargets.aimedEnemy(a,ray)!=f.foe||!boundedGround(w,f.foe.position(),10))throw new ProfileChanged();
        var position=original.get();var foeAt=f.foe.position();
        if(!boundedGround(w,position,10)||Math.abs(position.x-foeAt.x)>.001
            ||Math.abs(position.z-foeAt.z)>.001||Math.abs(position.y-foeAt.y)>3)throw new ProfileChanged();
        f.anchor=position;return position;
    }
    public static boolean admitPressure(List<?> list,Object record,Object kind,ServerLevel w,LivingEntity a,
                                         Vec3 center,double radius,int ticks,DamageSource damage,BooleanSupplier original){
        var f=ACTIVE.get();
        if(f==null||f.actor!=a)return original.getAsBoolean();
        if(!f.lane.zone()||!authority(f)||f.zone!=null||f.world!=w||list!=GrimoirePressureState.aci$zones()
            ||!(kind instanceof Enum<?> e)||!e.name().equals(f.lane.zoneKind())
            ||!(record instanceof PressureRecord p)||p.aci$pressure()!=null||p.aci$caster()!=a||p.aci$level()!=w
            ||p.aci$center()!=center||p.aci$radius()!=radius||ticks!=f.lane.span
            ||(f.lane.danse()?(!f.danseSpentChecked||!source(f,damage)||!damage.is(TensuraDamageTypes.DARKNESS_ELEMENTAL)):damage!=null)
            ||radius!=f.lane.zoneRadius()||f.anchor==null||!f.anchor.equals(center)||!boundedGround(w,center,radius)
            ||!qualifiedPressure(w,f.actor,f.foe,f.lane))throw new ProfileChanged();
        p.aci$pressure(f);
        if(!original.getAsBoolean()){p.aci$pressure(null);throw new ProfileChanged();}
        f.zone=p;if(f.lane.danse())f.soulZoneSource=damage;return true;
    }
    private static Frame pressure(Object record){return record instanceof PressureRecord p?p.aci$pressure():null;}
    private static boolean currentPressure(Frame f){
        return f.zone!=null&&f.accepted&&PENDING.get(f.actor)==f&&authority(f)
            &&boundedGround(f.world,f.zone.aci$center(),f.zone.aci$radius());
    }
    public static long pressureExpiry(Object record,long original){
        var f=pressure(record);
        // The provider itself removes the record. No owned record contains frozen projectiles.
        return f==null||currentPressure(f)?original:Long.MIN_VALUE;
    }
    public static List<LivingEntity> pressureTargets(Object record,Supplier<List<LivingEntity>> original){
        var f=pressure(record);
        if(f==null)return original.get();
        return currentPressure(f)&&original.get().stream().anyMatch(x->x==f.foe)?List.of(f.foe):List.of();
    }
    public static boolean pressureOwned(Object record){return pressure(record)!=null;}
    public static boolean pressureEffect(Object record,LivingEntity target,MobEffectInstance e,Entity origin,
                                         BooleanSupplier original){
        var f=pressure(record);
        if(f==null)return original.getAsBoolean();
        // Never overwrite, refresh or remove an incumbent effect of unprovable ownership.
        var id=f.lane.zero()?TensuraMobEffects.getReference(TensuraMobEffects.CHILL)
            :TensuraMobEffects.getReference(TensuraMobEffects.SILENCE);
        return target==f.foe&&origin==f.actor&&currentPressure(f)&&!target.hasEffect(id)
            &&e.is(id)&&e.getAmplifier()==(f.lane.zero()?1:0)&&e.getDuration()==(f.lane.zero()?40:20)
            &&original.getAsBoolean();
    }
    public static double unspentDanse(LivingEntity a,DoubleSupplier original){
        var f=ACTIVE.get();
        if(f==null||f.actor!=a)return original.getAsDouble();
        if(!f.lane.danse()||f.danseSpentChecked||!authority(f)||Grimoire.souls(a)!=0)throw new ProfileChanged();
        double nativePower=original.getAsDouble();
        if(nativePower!=1D||Grimoire.souls(a)!=0)throw new ProfileChanged();
        f.danseSpentChecked=true;return nativePower;
    }
    public static boolean danseAllowed(Object zone,LivingEntity target,Entity caster){
        var f=pressure(zone);return f==null||f.lane.danse()&&target==f.foe&&caster==f.actor
            &&currentPressure(f)&&!(target.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD));
    }
    public static boolean danseDamage(Object zone,LivingEntity t,DamageSource d,float amount){
        var f=pressure(zone);return f==null||f.soulZoneSource==d&&amount==40F&&danseAllowed(zone,t,d.getEntity());
    }
    private record SoulCredit(Frame cast,net.neoforged.neoforge.event.entity.living.LivingDeathEvent event,int former,long commit){}
    private static final ThreadLocal<DeathScope> DEATH=new ThreadLocal<>();
    private static final ArrayList<SoulCredit> SOULS_DUE=new ArrayList<>();
    private static final class DeathScope {
        final net.neoforged.neoforge.event.entity.living.LivingDeathEvent event;
        Frame toll;
        DeathScope(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event){this.event=event;}
    }
    public static void scopeDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e,Runnable original){
        // Preserve independent nested native death notifications, but never attribute the nested call to a parent.
        var parent=DEATH.get();DEATH.set(new DeathScope(e));
        try{original.run();}finally{if(parent==null)DEATH.remove();else DEATH.set(parent);}
    }
    public static boolean tollContains(Object zone,Entity victim,BooleanSupplier original){
        var d=DEATH.get();if(d!=null)d.toll=null;
        var f=pressure(zone);
        if(f==null)return original.getAsBoolean();
        if(d==null||d.event.isCanceled()||d.event.getEntity()!=victim||!f.lane.toll()||victim!=f.foe
            ||f.revoked||!f.accepted||f.soulDeathQueued||PENDING.get(f.actor)!=f||d.event.getSource().getEntity()!=f.actor
            ||f.actor.getTarget()!=f.foe||!tollActor(f)||!NativeOwnership.confirmedUnowned(f.foe)
            ||f.world.getEntity(f.foe.getUUID())!=f.foe||f.foe.getHealth()>0||!original.getAsBoolean())return false;
        d.toll=f;return true;
    }
    private static boolean tollActor(Frame f){
        var a=f.actor;var book=SkillAPI.getSkillsFrom(a);var zone=f.zone;
        return zone!=null&&f.world.getServer().isSameThread()&&f.world.getEntity(a.getUUID())==a
            &&a.isAlive()&&!a.isRemoved()&&a.level()==f.world&&f.foe.level()==f.world
            &&route(f.skill,0)==f.lane&&config(f.lane)&&a.getClass()==GoblinEntity.class&&f.foe.getClass()==Zombie.class
            &&book!=null&&book.getSkill(f.skill.getSkillId()).orElse(null)==f.skill&&!f.skill.shouldRemove()
            &&NativeOwnership.confirmedUnowned(a)&&!NativeOrigins.changing(a)&&!StockCastOwnership.blocksAci(a)
            &&f.world.getNearestPlayer(a,64)==null&&f.world.getNearestPlayer(f.foe,64)==null
            &&f.world.getGameTime()-f.born<=f.lane.span+1&&boundedGround(f.world,zone.aci$center(),zone.aci$radius());
    }
    public static void captureSoul(LivingEntity caster,LivingEntity victim,ServerLevel world,Runnable original){
        var d=DEATH.get();var f=d==null?null:d.toll;
        if(f==null){original.run();return;}
        d.toll=null;
        if(victim!=f.foe||caster!=f.actor||world!=f.world||f.soulDeathQueued||d.event.isCanceled()||!tollActor(f)||SOULS_DUE.size()>=32)return;
        int before=Grimoire.souls(caster);
        if(before<0||before>=10)return;
        f.soulDeathQueued=true;
        SOULS_DUE.add(new SoulCredit(f,d.event,before,world.getGameTime()+1));
    }
    private static void soulCredits(net.minecraft.server.MinecraftServer server){
        var due=new ArrayList<SoulCredit>();
        for(var it=SOULS_DUE.iterator();it.hasNext();){
            var q=it.next();var f=q.cast();
            if(f.world.getServer()==server&&f.world.getGameTime()>=q.commit()){it.remove();due.add(q);}
        }
        for(var q:due){
            var f=q.cast();var a=f.actor;var t=f.foe;
            if(f.world.getGameTime()==q.commit()&&!q.event().isCanceled()&&q.event().getEntity()==t
                &&q.event().getSource().getEntity()==a&&t.isDeadOrDying()&&t.getHealth()<=0&&!t.isRemoved()
                &&f.world.getEntity(t.getUUID())==t&&NativeOwnership.confirmedUnowned(t)
                &&(a.getTarget()==null||a.getTarget()==t)&&tollActor(f)&&Grimoire.souls(a)==q.former())
                GrimoirePressureState.aci$credit(a,t,f.world);
        }
    }
    private record ShatterHistory(Frame frame,Object note,long expires){}
    private static final Map<java.util.UUID,ShatterHistory> SHATTER=new HashMap<>();
    private static final ThreadLocal<Frame> RESONATING=new ThreadLocal<>();
    private static boolean sonicOpportunity(ServerLevel w,Mob a,Mob t,Lane lane){
        if(!lane.sonic())return true;
        if(!boundedGround(w,t.position(),5))return false;
        if(lane.resonance())return !dev.tensura.aci.mixin.GrimoireSonicState.aci$resonant().containsKey(t.getUUID());
        var current=dev.tensura.aci.mixin.GrimoireSonicState.aci$notes().get(t.getUUID());
        if(current==null)return true;
        var owned=SHATTER.get(t.getUUID());
        return owned!=null&&owned.frame.actor==a&&owned.frame.foe==t&&owned.note==current
            &&!owned.frame.revoked&&owned.frame.world==w&&w.getGameTime()<=owned.expires();
    }
    public interface ResonanceRecord{
        Frame aci$resonance();
        void aci$resonance(Frame f);
        int aci$hits();
    }
    private static Frame resonance(Object record){return record instanceof ResonanceRecord r?r.aci$resonance():null;}
    public static Object markResonance(Map<?,?> map,Object key,Object value,ServerLevel w,
            LivingEntity target,LivingEntity caster,DamageSource damage,int ticks,Supplier<Object> original){
        var f=ACTIVE.get();if(f==null||caster!=f.actor)return original.get();
        if(!f.lane.resonance()||!authority(f)||w!=f.world||target!=f.foe||!target.getUUID().equals(key)
            ||ticks!=200||map!=dev.tensura.aci.mixin.GrimoireSonicState.aci$resonant()||map.containsKey(key)
            ||!(value instanceof ResonanceRecord q)||q.aci$resonance()!=null||q.aci$hits()!=0
            ||!source(f,damage)||!damage.is(TensuraDamageTypes.SOUND_BLAST)||f.resonance!=null)throw new ProfileChanged();
        q.aci$resonance(f);f.resonance=value;f.resonanceSource=damage;
        var prior=original.get();
        if(prior!=null||map.get(key)!=value)throw new ProfileChanged();
        return prior;
    }
    public static Object resonanceTally(Object actual,net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post hit){
        var f=resonance(actual);
        if(f==null)return actual;
        return f.resonance==actual&&f.accepted&&PENDING.get(f.actor)==f&&!f.resonantBurst&&authority(f)
            &&hit.getEntity()==f.foe&&hit.getSource().getEntity()==f.actor&&hit.getSource()!=f.resonanceSource
            &&Float.isFinite(hit.getNewDamage())&&hit.getNewDamage()>0&&((ResonanceRecord)actual).aci$hits()<8?actual:null;
    }
    public static long resonanceUntil(Object actual,long nativeUntil){
        var f=resonance(actual);
        return f==null||f.resonance==actual&&f.accepted&&!f.resonantBurst&&authority(f)?nativeUntil:Long.MIN_VALUE;
    }
    public static void resonanceBurst(Object actual,Runnable original){
        var f=resonance(actual);if(f==null){original.run();return;}
        if(RESONATING.get()!=null||!f.accepted||f.resonance!=actual||f.resonantBurst||PENDING.get(f.actor)!=f
            ||!authority(f)||!boundedGround(f.world,f.foe.position(),4))return;
        f.resonantBurst=true;RESONATING.set(f);
        try{original.run();}finally{RESONATING.remove();PENDING.remove(f.actor,f);}
    }
    public static boolean resonanceScoped(){return RESONATING.get()!=null;}
    public static boolean resonanceHit(LivingEntity victim,DamageSource d,float amount){
        var f=RESONATING.get();
        return f==null||victim==f.foe&&f.resonanceSource==d&&source(f,d)&&authority(f)
            &&f.resonance instanceof ResonanceRecord record&&record.aci$hits()>0&&record.aci$hits()<=8
            &&amount==60F*record.aci$hits();
    }
    public static LivingEntity sonicAim(LivingEntity a,double reach,Supplier<LivingEntity> original){
        var f=ACTIVE.get();if(f==null||f.actor!=a)return original.get();
        var aimed=original.get();
        if(!f.lane.sonic()||reach!=f.lane.nativeAim()||!authority(f)||aimed!=f.foe)throw new ProfileChanged();
        return aimed;
    }
    public static boolean shatterStrike(LivingEntity t,DamageSource d,float amount,Runnable original){
        var f=ACTIVE.get();if(f==null){original.run();return true;}
        if(!f.lane.shatter()||f.strikes!=0||t!=f.foe||!authority(f)||!source(f,d)
            ||!d.is(TensuraDamageTypes.SOUND_BLAST)||amount!=150F)return false;
        f.strikes++;original.run();return true;
    }
    public static boolean shatterNote(java.util.UUID target,int threshold,int seconds,BooleanSupplier original){
        var f=ACTIVE.get();
        var notes=dev.tensura.aci.mixin.GrimoireSonicState.aci$notes();
        var current=notes.get(target);var h=SHATTER.get(target);
        if(f==null||!f.lane.shatter()){
            if(h!=null){if(h.note==current)notes.remove(target,current);SHATTER.remove(target);}
            return original.getAsBoolean();
        }
        if(f.shockNoted||f.strikes!=1||!authority(f)||!target.equals(f.foe.getUUID())||threshold!=4||seconds!=12
            ||current!=null&&(h==null||h.note!=current||h.frame.actor!=f.actor||h.frame.foe!=f.foe||h.frame.revoked||f.world.getGameTime()>h.expires()))return false;
        boolean result=original.getAsBoolean();var next=notes.get(target);
        f.shockNoted=true;
        if(next==null){SHATTER.remove(target);return result;}
        SHATTER.put(target,new ShatterHistory(f,next,f.world.getGameTime()+240));
        return result;
    }
    public static boolean shatterBarrier(LivingEntity owner,Entity barrier){
        var f=ACTIVE.get();if(f==null)return true;
        return f.lane.shatter()&&f.shockNoted&&f.strikes==1&&owner==f.foe&&authority(f)
            &&barrier instanceof io.github.manasmods.tensura.entity.magic.barrier.BarrierEntity b&&b.getOwner()==owner
            &&b.level()==f.world&&f.world.getEntity(b.getUUID())==b
            &&b.distanceToSqr(owner)<=25;
    }
    public static boolean shatterNativeStatus(LivingEntity owner,net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> type){
        var f=ACTIVE.get();if(f==null)return true;
        var e=owner.getEffect(type);
        return f.lane.shatter()&&f.shockNoted&&f.strikes==1&&owner==f.foe&&authority(f)&&e!=null
            &&owner.getUUID().equals(((TensuraMobEffectInstance)(Object)e).tensura$getSource());
    }
    private static void sonicSweep(net.minecraft.server.MinecraftServer server){
        if(SHATTER.isEmpty())return;
        var nativeNotes=dev.tensura.aci.mixin.GrimoireSonicState.aci$notes();
        SHATTER.entrySet().removeIf(e->{
            var n=e.getValue();var f=n.frame;
            if(f.world.getServer()!=server)return false;
            if(f.revoked||f.world.getGameTime()>n.expires()||!live(f.actor,f.foe,f.skill,f.lane,f.world)||nativeNotes.get(e.getKey())!=n.note){
                nativeNotes.remove(e.getKey(),n.note);return true;
            }
            return false;
        });
    }
    private static boolean wrathOpportunity(ServerLevel w,Mob a,Mob t,Lane r){
        if(!r.wrath())return true;
        return a.onGround()&&t.onGround()&&a.getHealth()>.15F*a.getMaxHealth()&&a.getHealth()<=.85F*a.getMaxHealth()
            &&a.getLastHurtByMob()==t&&a.tickCount-a.getLastHurtByMobTimestamp()<=75
            &&boundedGround(w,a.position(),10)&&boundedGround(w,t.position(),4);
    }
    public static boolean wrathScoped(){
        var f=ACTIVE.get();return f!=null&&f.lane.wrath();
    }
    public static void wrathStrike(LivingEntity t,DamageSource d,float n,Runnable original){
        var f=ACTIVE.get();if(f==null){original.run();return;}
        if(f.lane.wrath()&&f.strikes==0&&t==f.foe&&source(f,d)&&n==550
            &&d.is(TensuraDamageTypes.LIGHT_ELEMENTAL)&&authority(f))strike(t,original);
    }
    public static boolean wrathPush(LivingEntity t,double x,double y,double z){
        var f=ACTIVE.get();if(f==null)return true;
        if(!f.lane.wrath()||f.wrathPush||f.strikes!=1||t!=f.foe||!authority(f)
            ||!Double.isFinite(x)||!Double.isFinite(z)||y!=.7||x*x+z*z>2.60001*2.60001)return false;
        var a=f.actor.position();var v=t.position().add(x,y,z);
        if(!boundedGround(f.world,v,1)||v.subtract(a).multiply(1,0,1).lengthSqr()<=t.position().subtract(a).multiply(1,0,1).lengthSqr())return false;
        f.wrathPush=true;return true;
    }
    public static boolean wrathNetwork(LivingEntity t){
        var f=ACTIVE.get();return f==null||f.lane.wrath()&&t==f.foe&&f.wrathPush&&authority(f);
    }
    public interface RainRecord {
        Frame aci$rain();
        void aci$rain(Frame f);
        ServerLevel aci$rainWorld();
        LivingEntity aci$rainCaster();
        DamageSource aci$rainDamage();
        int aci$rainWeight();
        int aci$rainLife();
    }
    private record SwarmBleed(Frame own,Object bucket,long until){}
    private static final Map<java.util.UUID,SwarmBleed> SWARM_BLEED=new HashMap<>();
    private static final ThreadLocal<Frame> FEEDING_BLEED=new ThreadLocal<>();
    private static int rainWeight(ManasSkillInstance i){
        var tag=i.getTag();
        return tag==null||!tag.contains("ViolentRainWeight")?1:tag.contains("ViolentRainWeight",net.minecraft.nbt.Tag.TAG_INT)
            &&tag.getInt("ViolentRainWeight")<=1?1:0;
    }
    private static boolean weatherOpportunity(ServerLevel w,Mob a,Mob t,ManasSkillInstance i,Lane lane){
        if(!lane.weather())return true;
        if(!boundedGround(w,a.position(),lane.rain()?11:10)||Math.abs(a.getY()-t.getY())>3)return false;
        if(lane.rain())return rainWeight(i)==1&&!dev.tensura.aci.mixin.GrimoireWeatherRainState.aci$rains().containsKey(a.getUUID());
        var v=dev.tensura.aci.mixin.GrimoireWeatherBleedState.aci$bleeds().get(t.getUUID());
        var b=SWARM_BLEED.get(t.getUUID());
        return v==null||b!=null&&b.bucket()==v&&b.own.actor==a&&b.own.foe==t&&b.own.skill==i&&!b.own.revoked&&w.getGameTime()<=b.until;
    }
    public static boolean startRain(ServerLevel w,LivingEntity a,DamageSource d,int weight){
        var f=ACTIVE.get();if(f==null||f.actor!=a)return true;
        if(!f.lane.rain()||f.rain!=null||!authority(f)||w!=f.world||weight!=1||rainWeight(f.skill)!=1
            ||!source(f,d)||!d.is(TensuraDamageTypes.WATER_ELEMENTAL)||!weatherOpportunity(w,f.actor,f.foe,f.skill,f.lane))throw new ProfileChanged();
        f.rainSource=d;return true;
    }
    public static Object admitRain(Map<?,?> map,Object key,Object value,ServerLevel w,LivingEntity a,DamageSource d,int weight,Supplier<Object> original){
        var f=ACTIVE.get();if(f==null||f.actor!=a)return original.get();
        if(f.rainSource!=d||!f.lane.rain()||!authority(f)||w!=f.world||f.rain!=null||weight!=1
            ||!(value instanceof RainRecord r)||r.aci$rain()!=null||r.aci$rainWorld()!=w||r.aci$rainCaster()!=a
            ||r.aci$rainDamage()!=d||r.aci$rainWeight()!=1||r.aci$rainLife()!=600
            ||map!=dev.tensura.aci.mixin.GrimoireWeatherRainState.aci$rains()||!a.getUUID().equals(key)||map.containsKey(key))throw new ProfileChanged();
        r.aci$rain(f);f.rain=value;var prior=original.get();
        if(prior!=null||map.get(key)!=value)throw new ProfileChanged();
        return prior;
    }
    private static Frame rain(Object record){return record instanceof RainRecord r?r.aci$rain():null;}
    public static boolean rainLive(Object record){
        var f=rain(record);
        return f==null||f.rain==record&&f.accepted&&PENDING.get(f.actor)==f&&authority(f)&&rainWeight(f.skill)==1
            &&dev.tensura.aci.mixin.GrimoireWeatherRainState.aci$rains().get(f.actor.getUUID())==record
            &&boundedGround(f.world,f.actor.position(),11)&&Math.abs(f.actor.getY()-f.foe.getY())<=4;
    }
    public static boolean rainUpkeep(Object record,BooleanSupplier original){
        var f=rain(record);if(f==null)return original.getAsBoolean();
        long now=f.world.getGameTime();var e=TensuraStorages.getExistenceFrom(f.actor);
        if(f.rainUpkeep==now||!rainLive(record)||e==null)return false;
        double mp=e.getMagicule(),ap=e.getAura(),max=f.actor.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        if(!Double.isFinite(mp)||!Double.isFinite(ap)||!Double.isFinite(max)||mp<400D+Math.max(1,max*.1))return false;
        f.rainUpkeep=now;
        boolean ok=original.getAsBoolean();
        return ok&&e==TensuraStorages.getExistenceFrom(f.actor)&&Math.abs(mp-e.getMagicule()-400)<1.e-5&&e.getAura()==ap&&rainLive(record);
    }
    public static List<LivingEntity> rainTargets(Object record,ServerLevel w,LivingEntity a,Vec3 center,double radius,Supplier<List<LivingEntity>> original){
        var f=rain(record);
        return f==null?original.get():w==f.world&&a==f.actor&&radius==10&&rainLive(record)
            &&boundedGround(w,center,radius)?original.get().stream().filter(t->t==f.foe).toList():List.of();
    }
    public static boolean rainDamage(Object record,LivingEntity t,DamageSource d,float damage){
        var f=rain(record);if(f==null)return true;
        long now=f.world.getGameTime();
        if(f.rainPulse==now||t!=f.foe||f.rainSource!=d||!source(f,d)||damage!=15||!rainLive(record))return false;
        f.rainPulse=now;return true;
    }
    public static void swarmHit(LivingEntity t,DamageSource d,float amount,Runnable original){
        var f=ACTIVE.get();if(f==null){original.run();return;}
        if(!f.lane.swarm()||t!=f.foe||!source(f,d)||!d.is(TensuraDamageTypes.BLOOD_DRAIN)||amount!=35
            ||f.swarmPulse==f.world.getGameTime()||!authority(f))return;
        f.swarmPulse=f.world.getGameTime();strike(t,original);
    }
    public static void feedBleed(ServerLevel w,LivingEntity t,DamageSource d,double growth,double threshold,double share,float max,Runnable original){
        var all=dev.tensura.aci.mixin.GrimoireWeatherBleedState.aci$bleeds();
        var old=all.get(t.getUUID());var holder=SWARM_BLEED.get(t.getUUID());var f=ACTIVE.get();
        if(f==null||!f.lane.swarm()){
            if(holder!=null){if(holder.bucket==old)all.remove(t.getUUID(),old);SWARM_BLEED.remove(t.getUUID());}
            original.run();return;
        }
        if(FEEDING_BLEED.get()!=null||!authority(f)||w!=f.world||t!=f.foe||!source(f,d)||!d.is(TensuraDamageTypes.BLOOD_DRAIN)
            ||f.swarmPulse!=w.getGameTime()||f.swarmBleed>=f.strikes||growth!=20||threshold!=100||share!=.15||max!=800
            ||old!=null&&(holder==null||holder.bucket!=old||holder.own.actor!=f.actor||holder.own.foe!=t||holder.own.skill!=f.skill||holder.own.revoked||w.getGameTime()>holder.until))return;
        FEEDING_BLEED.set(f);f.swarmBleed++;
        try{
            original.run();var updated=all.get(t.getUUID());
            if(updated==null)SWARM_BLEED.remove(t.getUUID());
            else if(old==null||old==updated)SWARM_BLEED.put(t.getUUID(),new SwarmBleed(f,updated,w.getGameTime()+160));
        }finally{FEEDING_BLEED.remove();}
    }
    public static boolean swarmBleedStrike(LivingEntity t,DamageSource d,float amount){
        var f=FEEDING_BLEED.get();
        return f==null||f.lane.swarm()&&t==f.foe&&source(f,d)&&d.is(TensuraDamageTypes.BLOOD_DRAIN)
            &&authority(f)&&amount==Math.min(800F,(float)(t.getMaxHealth()*.15));
    }
    private static void swarmSweep(net.minecraft.server.MinecraftServer s){
        if(SWARM_BLEED.isEmpty())return;
        var all=dev.tensura.aci.mixin.GrimoireWeatherBleedState.aci$bleeds();
        SWARM_BLEED.entrySet().removeIf(e->{
            var n=e.getValue();var f=n.own;
            if(f.world.getServer()!=s)return false;
            if(f.revoked||f.world.getGameTime()>n.until||!live(f.actor,f.foe,f.skill,f.lane,f.world)||all.get(e.getKey())!=n.bucket){
                all.remove(e.getKey(),n.bucket);return true;
            }
            return false;
        });
    }
    // Scoped delayed-damage registry for the exact native Crystal final-burst call (which has no record argument).
    private static final Map<DamageSource,java.lang.ref.WeakReference<StellarRecord>> CRYSTAL_FINAL=new WeakHashMap<>();
    private static List<?> lavaQueue(boolean pool){return pool?GrimoireLavaState.aci$pools():GrimoireLavaState.aci$flows();}
    private static boolean lavaOpportunity(ServerLevel w,Mob a,Mob t,Lane lane){
        if(!lane.lava())return true;
        if(!t.onGround()||t.isPassenger()||t.isVehicle()||t.isInLiquid()||t.fireImmune()||a.distanceToSqr(t)<9
            ||!boundedGround(w,a.position(),lane.lavaPool()?24:20)||!boundedGround(w,t.position(),8)
            ||!lane.lavaPool()&&Math.abs(t.getY()-a.getY())>1.25)return false;
        for(boolean pool:new boolean[]{true,false})for(var o:lavaQueue(pool)){
            if(!(o instanceof LavaRecord q))return false;
            if(q.aci$lavaWorld()==w&&(q.aci$lavaStriker().caster()==a||q.aci$lavaFrame()!=null&&q.aci$lavaFrame().foe==t))return false;
        }
        return true;
    }
    private static boolean lavaAim(ServerLevel w,Mob a,Mob t,Lane r){
        if(!r.lavaPool()){
            var delta=t.position().subtract(a.position());var forward=a.getLookAngle().multiply(1,0,1).normalize();
            return forward.dot(delta)>2&&Math.abs(delta.x*forward.z-delta.z*forward.x)<2.5;
        }
        if(ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,24,1.5,true,true,true)!=t)return false;
        var p=LavaMagic.aimPoint(w,a,24);
        return p!=null&&boundedGround(w,p,8)&&Math.abs(p.x-t.getX())<.001&&Math.abs(p.z-t.getZ())<.001&&Math.abs(p.y-t.getY())<=1;
    }
    private static boolean exactLava(Frame f,LavaMagic.Striker s){
        return s!=null&&s.caster()==f.actor&&s.instance()==f.skill&&s.magic()==f.skill.getSkill()&&s.mode()==0&&s.scale()==1f;
    }
    public static boolean admitLava(List<?> list,Object record,ServerLevel w,LavaMagic.Striker c,Vec3 point,
                                    double radius,int life,boolean pool,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||c.caster()!=f.actor)return stock.getAsBoolean();
        if(!f.lane.lava()||f.lane.lavaPool()!=pool||list!=lavaQueue(pool)||w!=f.world||!authority(f)||!exactLava(f,c)
            ||!lavaOpportunity(w,f.actor,f.foe,f.lane)||!lavaAim(w,f.actor,f.foe,f.lane)
            ||!(record instanceof LavaRecord b)||b.aci$lavaFrame()!=null||b.aci$lavaStriker()!=c||f.lavaRecord!=null
            ||b.aci$lavaWorld()!=w||b.aci$lavaStart()!=f.born||!boundedGround(w,b.aci$lavaSpot(),pool?8:20)
            ||pool&&(radius!=6||life!=200||!b.aci$lavaSpot().equals(point)||!point.equals(LavaMagic.aimPoint(w,f.actor,24)))
            ||!pool&&b.aci$lavaSpot().distanceToSqr(f.actor.position())>4)throw new ProfileChanged();
        b.aci$lavaFrame(f);
        if(!stock.getAsBoolean()){b.aci$lavaFrame(null);throw new ProfileChanged();}
        f.lavaRecord=b;return true;
    }
    private static boolean lavaLive(LavaRecord b,Frame f){
        return f!=null&&f.lane.lava()&&f.lavaRecord==b&&f.accepted&&PENDING.get(f.actor)==f&&authority(f)&&b.aci$lavaWorld()==f.world
            &&exactLava(f,b.aci$lavaStriker())&&!f.foe.isVehicle()&&!f.foe.isPassenger()&&boundedGround(f.world,b.aci$lavaSpot(),f.lane.lavaPool()?8:20);
    }
    public static void pruneLava(net.minecraft.server.MinecraftServer server,boolean pool){
        if(server.isSameThread())lavaQueue(pool).removeIf(o->o instanceof LavaRecord b&&b.aci$lavaFrame()!=null
            &&b.aci$lavaWorld().getServer()==server&&!lavaLive(b,b.aci$lavaFrame()));
    }
    public static <T extends Entity> List<T> lavaTargets(Object record,ServerLevel w,Supplier<List<T>> stock){
        var b=record instanceof LavaRecord q?q:null;var f=b==null?null:b.aci$lavaFrame();
        if(f==null)return stock.get();
        return w==f.world&&lavaLive(b,f)?stock.get().stream().filter(e->e==f.foe).toList():List.of();
    }
    public static boolean lavaWrite(Object record,LivingEntity t,boolean after){
        var b=record instanceof LavaRecord q?q:null;var f=b==null?null:b.aci$lavaFrame();
        return f==null||t==f.foe&&lavaLive(b,f)&&(!after||f.lavaTick==f.world.getGameTime());
    }
    public static boolean lavaHit(Object record,LavaMagic.Striker s,LivingEntity t,float n,BooleanSupplier stock){
        var b=record instanceof LavaRecord q?q:null;var f=b==null?null:b.aci$lavaFrame();
        if(f==null)return stock.getAsBoolean();
        long now=f.world.getGameTime();
        if(ACTIVE.get()!=null||!lavaWrite(b,t,false)||b.aci$lavaStriker()!=s||f.lavaTick==now
            ||n!=(f.lane.lavaPool()?29f:72.5f)||f.strikes>=(f.lane.lavaPool()?10:1))return false;
        f.lavaTick=now;f.strikes++;f.shadowWork=true;ACTIVE.set(f);
        try{return stock.getAsBoolean();}finally{f.shadowWork=false;ACTIVE.remove();}
    }
    public static boolean lavaSlow(Object record,LivingEntity t,MobEffectInstance effect,Entity caster){
        var b=record instanceof LavaRecord q?q:null;var f=b==null?null:b.aci$lavaFrame();
        return f==null||f.lane.lavaPool()&&caster==f.actor&&lavaWrite(b,t,false)
            &&!t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&effect.is(MobEffects.MOVEMENT_SLOWDOWN)&&effect.getDuration()==30&&effect.getAmplifier()==1;
    }
    private static boolean tombOpportunity(Mob a,Mob t,Lane r){
        if(!r.tomb())return true;
        if(t.isPassenger()||t.isVehicle()||a.distanceToSqr(t)<9)return false;
        return !r.tombHeart()||!GrimoireTombState.aci$goals().containsKey(a.getUUID())
            &&!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS));
    }
    public static boolean tombArm(LivingEntity a){
        var f=ACTIVE.get();
        return f==null||f.actor!=a||!f.lane.tombHeart()||tombOpportunity(f.actor,f.foe,f.lane)&&authority(f);
    }
    public static <T extends Entity> List<T> tombChainTail(ServerLevel w,LivingEntity caster,DamageSource cause,Supplier<List<T>> stock){
        var f=ACTIVE.get();
        // The initial native jump has marked the original target as seen; stop its native search from selecting a bystander.
        return f!=null&&f.lane.tomb()&&!f.lane.tombHeart()&&f.world==w&&caster==f.actor&&source(f,cause)?List.of():stock.get();
    }
    public static void tombStrike(LivingEntity t,DamageSource d,float n,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||!f.lane.tomb()||d.getEntity()!=f.actor){stock.run();return;}
        if(!source(f,d)||!effect(t)||f.strikes!=0||f.depth!=(f.lane.tombHeart()?1:0)
            ||!d.is(f.lane.tombHeart()?TensuraDamageTypes.BLOOD_DRAIN:TensuraDamageTypes.LIGHTNING_ELEMENTAL)
            ||n!=(f.lane.tombHeart()?500f:280f))return;
        strike(t,stock);
    }
    public static void tombExecute(LivingEntity t,DamageSource d,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||!f.lane.tombHeart()||d.getEntity()!=f.actor){stock.run();return;}
        if(f.depth!=1||!source(f,d)||!d.is(TensuraDamageTypes.BLOOD_DRAIN)||!effect(t)||f.strikes!=0)return;
        strike(t,stock);
    }
    public static boolean tombHeartStatus(LivingEntity t,MobEffectInstance e,Entity caster){
        var f=ACTIVE.get();return f==null||!f.lane.tombHeart()||caster!=f.actor
            ||t==f.foe&&caster==f.actor&&f.depth==1&&f.strikes==1&&authority(f)
                &&e.is(TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS))&&e.getDuration()==60&&e.getAmplifier()==0
                &&!t.hasEffect(e.getEffect());
    }
    private static final ThreadLocal<Frame> STELLAR_TICK=new ThreadLocal<>();
    private static final ThreadLocal<DamageSource> STELLAR_SPLIT=new ThreadLocal<>();
    private static List<?> stellarQueue(int mode){
        return switch(mode){case 1->ScopedStellarState.aci$stars();case 2->ScopedStellarState.aci$meteors();
            case 3->ScopedStellarState.aci$judgements();case 4->ScopedCrystalState.aci$storms();default->List.of();};
    }
    private static boolean starOpportunity(ServerLevel w,Mob a,Mob t,Lane r){
        if(r.stellar()==0)return true;
        if(a.distanceToSqr(t)<9||t.isPassenger()||t.isVehicle()||!t.onGround()
            ||!boundedGround(w,t.position(),r.starRadius())||!loadedExtent(w,a.position(),r.starRange(),48)
            ||t.getY()<w.getMinBuildHeight()+33||t.getY()>w.getMaxBuildHeight()-(r.stellar()==2?52:16))return false;
        for(int kind=1;kind<=3;kind++)for(var entry:stellarQueue(kind)){
            if(!(entry instanceof StellarRecord q))return false;
            if(q.aci$stellarLevel()==w&&(q.aci$stellarOwner()==a||q.aci$stars()!=null&&q.aci$stars().foe==t))return false;
        }
        return true;
    }
    private static Vec3 starPoint(ServerLevel w,Mob a,Mob t,Lane lane){
        double reach=lane.starRange();
        if(!starOpportunity(w,a,t,lane)||io.github.manasmods.tensura.util.ObjectSelectionHelper.getTargetingEntity(
            LivingEntity.class,a,reach,1.5,true,true,true)!=t)return null;
        var p=StellarMagic.aimPoint(w,a,reach);
        if(p==null||!boundedGround(w,p,lane.starRadius())||Math.abs(p.x-t.getX())>.001
            ||Math.abs(p.z-t.getZ())>.001||Math.abs(p.y-t.getY())>1)return null;
        if(lane.stellar()==3){
            var points=StarConstellation.dipper(p,a.getYRot(),7);
            var near=false;
            for(var at:points){
                if(!boundedGround(w,at,4))return null;
                if(Math.hypot(at.x-t.getX(),at.z-t.getZ())<=2.5+t.getBbWidth()*.5)near=true;
            }
            if(!near)return null;
        }
        return p;
    }
    public static boolean admitStellar(List<?> list,Object obj,int kind,ServerLevel w,LivingEntity a,DamageSource d,Vec3 at,float damage,
                                        BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.actor!=a)return stock.getAsBoolean();
        if(f.lane.stellar()!=kind||list!=stellarQueue(kind)||!authority(f)||w!=f.world||!source(f,d)
            ||!d.is(kind==1?TensuraDamageTypes.GRAVITY_ELEMENTAL:TensuraDamageTypes.SPACE_ELEMENTAL)
            ||damage!=(kind==1?217.5f:kind==2?800f:160f)||!(obj instanceof StellarRecord q)||q.aci$stars()!=null||q.aci$stellarOwner()!=a||q.aci$stellarLevel()!=w
            ||q.aci$stellarDamage()!=d||!starOpportunity(w,f.actor,f.foe,f.lane)||f.stellarRecord!=null
            ||f.stellarOrigin==null||!at.equals(kind==1?f.stellarOrigin.add(0,1.5,0):f.stellarOrigin))throw new ProfileChanged();
        q.aci$stars(f);
        if(!stock.getAsBoolean()){q.aci$stars(null);throw new ProfileChanged();}
        f.stellarSource=d;f.stellarRecord=q;return true;
    }
    private static boolean stellarLive(StellarRecord q,Frame f){
        return f!=null&&f.lane.delayedBurstKind()!=0&&f.stellarRecord==q&&q.aci$stellarLevel()==f.world
            &&q.aci$stellarOwner()==f.actor&&q.aci$stellarDamage()==f.stellarSource&&source(f,f.stellarSource)
            &&f.accepted&&PENDING.get(f.actor)==f&&authority(f)&&!f.foe.isPassenger()&&!f.foe.isVehicle()
            &&boundedGround(f.world,f.stellarOrigin,f.lane.starRadius());
    }
    public static void pruneStellar(net.minecraft.server.MinecraftServer server,int kind){
        stellarQueue(kind).removeIf(o->{
            if(!(o instanceof StellarRecord q)||q.aci$stars()==null||q.aci$stellarLevel().getServer()!=server
                ||stellarLive(q,q.aci$stars()))return false;
            if(kind==4&&crystalRecord(q.aci$stellarDamage())==q)CRYSTAL_FINAL.remove(q.aci$stellarDamage());
            return true;
        });
    }
    public static void stellarTick(Object record,int expected,Runnable stock){
        var q=record instanceof StellarRecord s?s:null;var f=q==null?null:q.aci$stars();
        if(f==null){
            var host=STELLAR_TICK.get();if(host==null){stock.run();return;}
            STELLAR_TICK.remove();try{stock.run();}finally{STELLAR_TICK.set(host);}return;
        }
        if(ACTIVE.get()!=null||STELLAR_TICK.get()!=null||f.lane.delayedBurstKind()!=expected||!stellarLive(q,f))return;
        STELLAR_TICK.set(f);try{stock.run();}finally{STELLAR_TICK.remove();}
    }
    private static boolean stellarTarget(Frame f,LivingEntity target){
        if(target!=f.foe)return false;
        if(f.lane.crystalPrism())return ACTIVE.get()==f&&f.strikes==1&&authority(f);
        if(!stellarLive(f.stellarRecord,f))return false;
        // Even if the native area allows it, an ACI-managed cast may not hit through a new wall.
        Vec3 from=f.stellarOrigin.add(0,.3,0),to=target.getBoundingBox().getCenter();
        return loaded(f.world,to,2)&&f.world.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,f.actor)).getType()==HitResult.Type.MISS;
    }
    public static <T extends Entity> List<T> stellarTargets(Supplier<List<T>> stock){
        var f=STELLAR_TICK.get();if(f==null)return stock.get();
        if(!stellarTarget(f,f.foe))return List.of();
        return stock.get().stream().filter(x->x==f.foe).toList();
    }
    public static boolean stellarBlast(LivingEntity a,DamageSource d){
        var f=STELLAR_TICK.get();return f!=null&&a==f.actor&&d==f.stellarSource;
    }
    public static boolean stellarPredicate(LivingEntity t,java.util.function.Predicate<LivingEntity> nativePredicate){
        var f=STELLAR_TICK.get();return (f==null||stellarTarget(f,t))&&(nativePredicate==null||nativePredicate.test(t));
    }
    public static boolean stellarWrite(LivingEntity t){
        var f=STELLAR_TICK.get();return f==null||stellarTarget(f,t);
    }
    public static boolean stellarHurt(LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var f=STELLAR_TICK.get();
        if(f==null||d!=f.stellarSource)return stock.getAsBoolean();
        if(!stellarTarget(f,t)||!Float.isFinite(amount)||amount<=0||STELLAR_SPLIT.get()!=null)return false;
        STELLAR_SPLIT.set(d);try{return stock.getAsBoolean();}finally{STELLAR_SPLIT.remove();}
    }
    public static boolean stellarNext(Entity t,DamageSource first,DamageSource second){
        var f=STELLAR_TICK.get();var d=STELLAR_SPLIT.get();
        if(f==null||d==null||t!=f.foe||!source(f,first)||!source(f,second))return true;
        return stellarTarget(f,f.foe);
    }
    private static boolean crystalOpportunity(ServerLevel w,Mob a,Mob t,Lane r){
        if(!r.crystal())return true;
        if(a.distanceToSqr(t)<9||t.isPassenger()||t.isVehicle()||!boundedGround(w,t.position(),r.crystalStorm()?12:20))return false;
        if(r.crystalStorm()){
            if(!t.onGround()||!loaded(w,a.position(),32)||t.getY()<w.getMinBuildHeight()+33)return false;
            for(var record:stellarQueue(4)){
                if(!(record instanceof StellarRecord q))return false;
                if(q.aci$stellarLevel()==w&&(q.aci$stellarOwner()==a||q.aci$stars()!=null&&q.aci$stars().foe==t))return false;
            }
        }
        return true;
    }
    private static boolean crystalSegment(ServerLevel w,Vec3 from,Vec3 to){
        return from!=null&&to!=null&&from.distanceToSqr(to)<=24*24+.01
            &&boundedGround(w,from,2)&&boundedGround(w,to,2)
            &&w.hasChunksAt(net.minecraft.core.BlockPos.containing(Math.min(from.x,to.x)-2,Math.min(from.y,to.y)-2,Math.min(from.z,to.z)-2),
                net.minecraft.core.BlockPos.containing(Math.max(from.x,to.x)+2,Math.max(from.y,to.y)+2,Math.max(from.z,to.z)+2));
    }
    private static Vec3 crystalPoint(ServerLevel w,Mob a,Mob t,Lane r){
        if(!crystalOpportunity(w,a,t,r))return null;
        if(r.crystalPrism()){
            var from=a.getEyePosition();var to=from.add(a.getLookAngle().normalize().scale(24));
            if(!crystalSegment(w,from,to))return null;
            var clip=w.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a));
            var actual=clip.getType()==HitResult.Type.MISS?to:clip.getLocation();
            var hits=ScopedCrystalState.aci$along(w,a,from,actual,.35,null);
            return !hits.isEmpty()&&hits.getFirst()==t?from:null;
        }
        if(io.github.manasmods.tensura.util.ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,32,1.5,true,true,true)!=t)return null;
        var p=CrystalMagic.aimPoint(w,a,32);
        return p!=null&&boundedGround(w,p,12)&&Math.abs(p.x-t.getX())<.001&&Math.abs(p.z-t.getZ())<.001
            &&Math.abs(p.y-t.getY())<=1?p:null;
    }
    private static StellarRecord crystalRecord(DamageSource d){
        var ref=CRYSTAL_FINAL.get(d);return ref==null?null:ref.get();
    }
    public static boolean admitCrystalStorm(List<?> list,Object obj,ServerLevel w,LivingEntity a,DamageSource d,Vec3 at,
                                            float damage,float burst,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||a!=f.actor)return stock.getAsBoolean();
        if(!f.lane.crystalStorm()||w!=f.world||list!=stellarQueue(4)||!authority(f)||!source(f,d)||!d.is(TensuraDamageTypes.EARTH_ELEMENTAL)
            ||damage!=36f||burst!=160f||!(obj instanceof StellarRecord q)||q.aci$stars()!=null||q.aci$stellarLevel()!=w
            ||q.aci$stellarOwner()!=a||q.aci$stellarDamage()!=d||f.stellarRecord!=null||crystalRecord(d)!=null
            ||!at.equals(f.stellarOrigin)||!sameCrystalAim(f))throw new ProfileChanged();
        q.aci$stars(f);
        if(!stock.getAsBoolean()){q.aci$stars(null);throw new ProfileChanged();}
        CRYSTAL_FINAL.put(d,new java.lang.ref.WeakReference<>(q));f.stellarRecord=q;f.stellarSource=d;
        return true;
    }
    private static boolean sameCrystalAim(Frame f){
        var actual=crystalPoint(f.world,f.actor,f.foe,f.lane);
        return actual!=null&&actual.equals(f.stellarOrigin);
    }
    public static List<LivingEntity> crystalFinish(ServerLevel w,LivingEntity a,DamageSource d,Vec3 p,double radius,float amount,
                                                   double strength,java.util.function.Predicate<LivingEntity> pred,
                                                   java.util.function.Function<java.util.function.Predicate<LivingEntity>,List<LivingEntity>> stock){
        var q=crystalRecord(d);if(q==null)return stock.apply(pred);
        var f=q.aci$stars();if(f==null||q.aci$stellarDamage()!=d)return stock.apply(pred);
        try{
            if(!stellarLive(q,f)||!f.lane.crystalStorm()||w!=f.world||a!=f.actor||radius!=4||amount!=160f||strength!=.8
                ||!boundedGround(w,p,6)||Math.abs(p.x-f.stellarOrigin.x)>.001||Math.abs(p.z-f.stellarOrigin.z)>.001
                ||Math.abs(p.y-f.stellarOrigin.y)>1.01||STELLAR_TICK.get()!=null||ACTIVE.get()!=null)return List.of();
            STELLAR_TICK.set(f);
            try{return stock.apply(x->stellarPredicate(x,pred));}finally{STELLAR_TICK.remove();}
        }finally{if(crystalRecord(d)==q)CRYSTAL_FINAL.remove(d);}
    }
    public static void prismPreflight(ServerLevel w,LivingEntity a,DamageSource d,float damage,float refract){
        var f=ACTIVE.get();if(f==null||a!=f.actor)return;
        if(!f.lane.crystalPrism()||w!=f.world||!authority(f)||!sameCrystalAim(f)||!source(f,d)
            ||!d.is(TensuraDamageTypes.EARTH_ELEMENTAL)||damage!=67.5f||refract!=42.19f||f.stellarSource!=null)throw new ProfileChanged();
        f.stellarSource=d;
    }
    public static net.minecraft.world.phys.BlockHitResult prismClip(ServerLevel w,ClipContext c,boolean main,
                  Supplier<net.minecraft.world.phys.BlockHitResult> stock){
        var f=ACTIVE.get();if(f==null||!f.lane.crystalPrism())return stock.get();
        if(w!=f.world||!authority(f)||!crystalSegment(w,c.getFrom(),c.getTo())){
            if(main)throw new ProfileChanged();
            return new net.minecraft.world.phys.BlockHitResult(c.getFrom(),net.minecraft.core.Direction.UP,
                net.minecraft.core.BlockPos.containing(c.getFrom()),false);
        }
        return stock.get();
    }
    public static List<LivingEntity> prismContact(ServerLevel w,LivingEntity a,boolean main,Supplier<List<LivingEntity>> stock){
        var f=ACTIVE.get();if(f==null||a!=f.actor)return stock.get();
        if(!f.lane.crystalPrism()||w!=f.world||!authority(f)||!main)return List.of();
        var hits=stock.get();
        if(hits.isEmpty()||hits.getFirst()!=f.foe)throw new ProfileChanged();
        return List.of(f.foe);
    }
    public static boolean prismHit(LivingEntity t,DamageSource d,float n,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||!f.lane.crystalPrism()||d!=f.stellarSource)return stock.getAsBoolean();
        if(t!=f.foe||!authority(f)||f.strikes!=0||n!=67.5f||STELLAR_TICK.get()!=null)return false;
        f.strikes++;STELLAR_TICK.set(f);try{return stellarHurt(t,d,n,stock);}finally{STELLAR_TICK.remove();}
    }
    private static boolean voidOpportunity(ServerLevel w,Mob a,Mob t,Lane r){
        if(!r.voidMagic())return true;
        if(r.zeroGravity())return ScopedZeroGravity.ready(w,a,t);
        if(t.isPassenger()||t.isVehicle()||a.distanceToSqr(t)<16
            ||!boundedGround(w,t.position(),r.voidRay()?4:10))return false;
        if(r.voidRay())return true;
        if(!t.onGround()||t.isInLiquid())return false;
        if(r.voidCrush())return !t.hasEffect(NightmareMobEffects.HEAVY_GRAVITY);
        // No overlap with any prior native well in the prospective footprint, scoped or stock.
        return w.getEntitiesOfClass(GravityWellEntity.class,t.getBoundingBox().inflate(18,5,18),Entity::isAlive).isEmpty();
    }
    private static boolean voidAim(ServerLevel w,Mob a,Mob t,Lane r){
        if(r.zeroGravity())return ScopedZeroGravity.ready(w,a,t);
        var nativeTarget=ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,r.voidReach(),1,true,true,true);
        if(nativeTarget!=null&&nativeTarget!=t)return false;
        if(!r.voidRay())return true;
        var dir=t.position().add(0,.8,0).subtract(a.getEyePosition()).normalize();
        var from=a.getEyePosition().add(dir.scale(.6)).subtract(0,.2,0);
        var to=from.add(dir.scale(40));
        return dir.lengthSqr()>.99&&boundedGround(w,from,2)&&boundedGround(w,to,2)
            &&w.hasChunksAt(net.minecraft.core.BlockPos.containing(Math.min(from.x,to.x)-2,Math.min(from.y,to.y)-3,Math.min(from.z,to.z)-2),
                net.minecraft.core.BlockPos.containing(Math.max(from.x,to.x)+2,Math.max(from.y,to.y)+3,Math.max(from.z,to.z)+2))
            &&w.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()==HitResult.Type.MISS;
    }
    public static boolean voidCast(ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||a!=f.actor)return stock.getAsBoolean();
        if(!f.lane.voidMagic()||f.world!=w||f.skill!=i||mode!=0)return false;
        final boolean[] ok={false};
        body(w,i,a,mode,()->ok[0]=stock.getAsBoolean());
        return ok[0]&&(!f.lane.zeroGravity()||f.zeroLift!=null);
    }
    public static void zeroGravity(ServerLevel w,LivingEntity a,Vec3 center,float radius,int duration,float slam,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||f.actor!=a){ScopedZeroGravity.unmarked(stock);return;}
        if(!f.lane.zeroGravity()||w!=f.world|| !authority(f)||f.zeroLift!=null||f.strikes!=0)return;
        f.zeroLift=ScopedZeroGravity.begin(w,f.actor,f.foe,f.skill,center,radius,duration,slam,()->authority(f),stock);
        if(f.zeroLift!=null)f.strikes++;
    }
    public static Vec3 voidPoint(LivingEntity a,double range,Supplier<Vec3> stock){
        var f=ACTIVE.get();if(f==null||f.actor!=a||!f.lane.voidMagic())return stock.get();
        if(!authority(f)||range!=f.lane.voidReach()||!voidAim(f.world,f.actor,f.foe,f.lane))throw new ProfileChanged();
        var p=stock.get();
        if(p==null||!p.equals(f.foe.position()))throw new ProfileChanged();
        return p;
    }
    public static Vec3 voidGround(ServerLevel w,Vec3 chosen,Supplier<Vec3> stock){
        var f=ACTIVE.get();if(f==null||!f.lane.voidMagic())return stock.get();
        if(f.lane.voidRay()||!authority(f)||w!=f.world||!chosen.equals(f.foe.position())||!boundedGround(w,chosen,10))
            throw new ProfileChanged();
        var p=stock.get();
        if(p==null||!boundedGround(w,p,10)||Math.abs(p.x-chosen.x)>.001||Math.abs(p.z-chosen.z)>.001
            ||Math.abs(p.y-chosen.y)>2)throw new ProfileChanged();
        f.voidAnchor=p;return p;
    }
    public static net.minecraft.world.phys.BlockHitResult voidClip(ServerLevel w,Supplier<net.minecraft.world.phys.BlockHitResult> stock){
        var f=ACTIVE.get();if(f==null||!f.lane.voidRay())return stock.get();
        if(w!=f.world||!authority(f)||!voidAim(w,f.actor,f.foe,f.lane))throw new ProfileChanged();
        var k=stock.get();
        if(k.getType()!=HitResult.Type.MISS)throw new ProfileChanged();
        f.voidClip=true;return k;
    }
    public static List<LivingEntity> voidVictims(ServerLevel w,LivingEntity owner,Vec3 p,double radius,Supplier<List<LivingEntity>> stock){
        var f=ACTIVE.get();if(f==null||!f.lane.voidMagic())return stock.get();
        if(owner!=f.actor||w!=f.world||!authority(f)||!boundedGround(w,p,radius)
            ||f.lane.voidRay()&&(!f.voidClip||radius!=1.2)
            ||f.lane.voidCrush()&&(radius!=7||!p.equals(f.voidAnchor))||f.lane.voidWell())return List.of();
        return stock.get().stream().filter(e->e==f.foe).toList();
    }
    public static boolean voidDirectMark(LivingEntity t){
        var f=ACTIVE.get();return f==null||!f.lane.voidMagic()||t==f.foe&&authority(f)&&f.strikes==0;
    }
    public static boolean voidDirectHit(LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||!f.lane.voidMagic())return stock.getAsBoolean();
        if(!source(f,d)||!voidDirectMark(t)||f.lane.voidWell()||amount!=(f.lane.voidCrush()?40f:70f))return false;
        f.strikes++;return stock.getAsBoolean();
    }
    public static boolean voidCrushFollow(LivingEntity t){
        var f=ACTIVE.get();return f==null||!f.lane.voidCrush()||t==f.foe&&authority(f)&&f.strikes==1;
    }
    public static boolean voidCrushStatus(LivingEntity t,MobEffectInstance e,Entity a){
        var f=ACTIVE.get();return f==null||!f.lane.voidCrush()||a==f.actor&&voidCrushFollow(t)
            &&e.is(NightmareMobEffects.HEAVY_GRAVITY)&&e.getDuration()==80&&e.getAmplifier()==1&&!t.hasEffect(e.getEffect());
    }
    public static boolean admitVoidWell(ServerLevel w,Entity e,LivingEntity actor,DamageSource source,Vec3 p,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.actor!=actor)return stock.getAsBoolean();
        if(!f.lane.voidWell()||f.world!=w||!authority(f)||!source(f,source)||e==null||e.getClass()!=GravityWellEntity.class
            ||e.level()!=w||!(e instanceof VoidWell q)||q.aci$voidWell()!=null||!actor.getUUID().equals(q.aci$owner())||q.aci$source()!=source
            ||!p.equals(f.voidAnchor)||!e.position().equals(p)||f.voidWell!=null||q.aci$radius()!=9||q.aci$life()!=80||q.aci$damage()!=8
            ||q.aci$implode()!=60||q.aci$pull()!=.14||!voidOpportunity(w,f.actor,f.foe,f.lane))throw new ProfileChanged();
        q.aci$voidWell(f);
        if(!stock.getAsBoolean()){q.aci$voidWell(null);throw new ProfileChanged();}
        f.voidWell=(GravityWellEntity)e;return true;
    }
    private static Frame voidFrame(Entity e){return e instanceof VoidWell w?w.aci$voidWell():null;}
    private static boolean liveVoidWell(Entity e,Frame f){
        return f!=null&&f.lane.voidWell()&&e==f.voidWell&&e.level()==f.world&&f.accepted&&PENDING.get(f.actor)==f
            &&authority(f)&&!f.foe.isPassenger()&&!f.foe.isVehicle()&&e.position().equals(f.voidAnchor)
            &&boundedGround(f.world,f.voidAnchor,10);
    }
    public static boolean voidWellInvalid(Entity e){
        var f=voidFrame(e);
        return f!=null&&!e.level().isClientSide()&&!liveVoidWell(e,f);
    }
    public static List<LivingEntity> voidWellTargets(Entity e,ServerLevel w,LivingEntity actor,Entity excluded,Vec3 p,
                                                     double radius,Supplier<List<LivingEntity>> stock){
        var f=voidFrame(e);if(f==null)return stock.get();
        if(!liveVoidWell(e,f)||w!=f.world||actor!=f.actor||excluded!=e||radius<.5||radius>9||!boundedGround(w,p,10))return List.of();
        return stock.get().stream().filter(t->t==f.foe).toList();
    }
    public static boolean voidWellWrite(Entity e,LivingEntity t){
        var f=voidFrame(e);return f==null||t==f.foe&&liveVoidWell(e,f);
    }
    public static boolean voidWellHit(Entity e,LivingEntity t,DamageSource d,float amount,boolean implosion,BooleanSupplier stock){
        var f=voidFrame(e);if(f==null)return stock.getAsBoolean();
        if(!voidWellWrite(e,t)||!Float.isFinite(amount)||amount<=0||amount>(implosion?60:8))return false;
        if(implosion?(d.getEntity()!=f.actor||!d.is(TensuraDamageTypes.GRAVITY_EXPLODE)):!source(f,d))return false;
        return stock.getAsBoolean();
    }
    private static List<?> skyQueue(boolean roar){return roar?ScopedSkyStrikeState.aci$breaths():ScopedSkyStrikeState.aci$sweeps();}
    private static boolean quietSky(Mob a){
        return !ScopedElementalDragonKitState.aci$charges().containsKey(a.getUUID())&&!SkyDragonMagic.forced(a)
            &&Arrays.stream(DualDragon.Mode.values()).noneMatch(mode->DualDragon.isActive(a,mode));
    }
    private static boolean skyOpportunity(ServerLevel w,Mob a,Mob t,Lane r){
        if(!r.skyStrike())return true;
        if(r.skyDrill()){
            var q=FIRE_CHARGES.get(a);
            return (!ScopedElementalDragonKitState.aci$charges().containsKey(a.getUUID())
                ||q!=null&&q.lane==r&&ownsCharging(q))&&ScopedSkyDrill.opportunity(w,a,t);
        }
        if(!quietSky(a)||t.isPassenger()||t.isVehicle()||a.distanceToSqr(t)<(r.skyRoar()?9:2.25)
            ||Math.abs(a.getY()-t.getY())>1.25||!boundedGround(w,a.position(),r.skyRoar()?15:8))return false;
        for(boolean roar:new boolean[]{true,false})for(var record:skyQueue(roar)){
            if(!(record instanceof SkyStrikeRecord q))return false;
            if(q.aci$skyWorld()==w&&(q.aci$skyStriker().caster()==a||q.aci$skyStrike()!=null&&q.aci$skyStrike().foe==t))return false;
        }
        return true;
    }
    private static boolean skyAim(Mob a,Mob t,Lane r){
        if(r.skyDrill())return ScopedSkyDrill.aim(a,t);
        return !r.skyRoar()||DragonSlayerKit.inCone(t,a.getEyePosition().add(0,-.12,0),a.getLookAngle().normalize(),12,17.5);
    }
    public static boolean preserveSkyCharge(LivingEntity a){
        var f=ACTIVE.get();return f!=null&&f.actor==a&&f.lane.skyStrike()&&!f.lane.skyDrill();
    }
    private static boolean exactSky(Frame f,DragonSlayerKit.Striker c){
        return elementalCast(f,c)&&c.scale()==1f&&c.element()==TensuraDamageTypes.WIND_ELEMENTAL;
    }
    public static void skyPreflight(ServerLevel w,DragonSlayerKit.Striker c,boolean roar){
        var f=ACTIVE.get();if(f==null||c.caster()!=f.actor)return;
        if(!f.lane.skyStrike()||f.lane.skyRoar()!=roar||w!=f.world||!exactSky(f,c)||!authority(f)
            ||!skyOpportunity(w,f.actor,f.foe,f.lane)||!skyAim(f.actor,f.foe,f.lane))throw new ProfileChanged();
    }
    public static boolean admitSkyStrike(List<?> q,Object key,ServerLevel w,DragonSlayerKit.Striker c,boolean roar,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||c.caster()!=f.actor)return stock.getAsBoolean();
        skyPreflight(w,c,roar);
        if(f.skyStrike!=null||q!=skyQueue(roar)||!(key instanceof SkyStrikeRecord b)||b.aci$skyStrike()!=null||b.aci$skyStart()!=f.born
            ||b.aci$skyWorld()!=w||b.aci$skyStriker()!=c)throw new ProfileChanged();
        b.aci$skyStrike(f);
        if(!stock.getAsBoolean()){b.aci$skyStrike(null);throw new ProfileChanged();}
        f.skyStrike=b;f.dragonStriker=c;return true;
    }
    public static void drillPreflight(ServerLevel w,DragonSlayerKit.Striker c){
        var f=ACTIVE.get();if(f==null||f.actor!=c.caster())return;
        if(!f.lane.skyDrill()||w!=f.world||!f.chargeStopped||!authority(f)||!exactSky(f,c)
            ||!ScopedSkyDrill.opportunity(w,f.actor,f.foe)||!ScopedSkyDrill.aim(f.actor,f.foe))
            throw new ProfileChanged();
    }
    public static LivingEntity drillSelected(LivingEntity a,double ray,LivingEntity selected){
        var f=ACTIVE.get();if(f==null||f.actor!=a)return selected;
        if(!f.lane.skyDrill()||ray!=32||selected!=f.foe||!authority(f))throw new ProfileChanged();
        return selected;
    }
    public static boolean admitDrill(List<?> q,Object raw,ServerLevel w,DragonSlayerKit.Striker c,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.actor!=c.caster())return stock.getAsBoolean();
        drillPreflight(w,c);
        if(f.skyStrike!=null||q!=dev.tensura.aci.mixin.ScopedSkyDrillQueue.aci$drills()
            ||!(raw instanceof ScopedSkyDrill.Body b)||!ScopedSkyDrill.exactBody(b,f,c,w))throw new ProfileChanged();
        b.aci$skyStrike(f);ScopedSkyDrill.mark(b);SKY_DRILL_USED=true;
        if(!stock.getAsBoolean())throw new ProfileChanged();
        f.skyStrike=b;f.dragonStriker=c;return true;
    }
    public static boolean drillLive(ScopedSkyDrill.Body b){
        var f=b.aci$skyStrike();
        return f!=null&&f.lane.skyDrill()&&f.skyStrike==b&&f.accepted&&PENDING.get(f.actor)==f
            &&b.aci$skyWorld()==f.world&&b.aci$skyStriker()==f.dragonStriker&&authority(f)
            &&exactSky(f,b.aci$skyStriker())&&quietSky(f.actor)&&ScopedSkyDrill.physical(b,f);
    }
    public static boolean drillFallAuthority(ScopedSkyDrill.Body b){
        var f=b.aci$skyStrike();
        if(f==null||b.aci$skyWorld()!=f.world)return false;
        // Once the exact normal release ends the cast, the native 60t mitigation may finish
        // on the same actor/foe; no continued movement, damage or unrelated fall ownership.
        return drillLive(b)||ScopedSkyDrill.released(b)&&f.accepted&&f.skyStrike==b
            &&f.world.getGameTime()-f.born<=100&&live(f.actor,f.foe,f.skill,f.lane,f.world);
    }
    public static boolean drillPulse(ScopedSkyDrill.Body b,DragonSlayerKit.Striker c,LivingEntity t,BooleanSupplier stock){
        var f=b.aci$skyStrike();
        if(f==null||ACTIVE.get()!=null||!drillLive(b)||c!=f.dragonStriker||t!=f.foe||f.shadowWork
            ||f.strikes>=8||f.dragonPulse==f.world.getGameTime())return false;
        f.strikes++;f.dragonPulse=f.world.getGameTime();f.shadowWork=true;ACTIVE.set(f);
        try{return stock.getAsBoolean();}finally{f.shadowWork=false;ACTIVE.remove();}
    }
    private static boolean skyStrikeLive(SkyStrikeRecord b,Frame f){
        return f!=null&&f.lane.portableStrike()&&f.skyStrike==b&&f.accepted&&PENDING.get(f.actor)==f
            &&b.aci$skyWorld()==f.world&&b.aci$skyStriker()==f.dragonStriker&&authority(f)
            &&!f.foe.isPassenger()&&!f.foe.isVehicle()
            &&(f.lane.skyStrike()?exactSky(f,f.dragonStriker)&&quietSky(f.actor)&&boundedGround(f.world,f.actor.position(),f.lane.skyRoar()?15:8)
                :exactExtraDragon(f,f.dragonStriker)&&quietExtra(f.actor,f.lane)
                 &&(f.lane.fireWhip()?boundedGround(f.world,f.actor.position(),8):b.aci$markedFoe()==f.foe&&boundedGround(f.world,f.foe.position(),6)));
    }
    public static void sweepSkyStrikes(net.minecraft.server.MinecraftServer server,boolean roar){
        if(!server.isSameThread())return;
        skyQueue(roar).removeIf(o->o instanceof SkyStrikeRecord b&&b.aci$skyStrike()!=null
            &&b.aci$skyWorld().getServer()==server&&!skyStrikeLive(b,b.aci$skyStrike()));
    }
    public static <T extends Entity> List<T> skyStrikeTargets(Object record,ServerLevel w,Class<T> type,Supplier<List<T>> stock){
        var b=record instanceof SkyStrikeRecord q?q:null;var f=b==null?null:b.aci$skyStrike();
        if(f==null)return stock.get();
        return w==f.world&&type==LivingEntity.class&&!f.lane.ragingBolt()&&skyStrikeLive(b,f)
            ?stock.get().stream().filter(e->e==f.foe).toList():List.of();
    }
    public static boolean skyBlowsForeignProjectiles(Object record){
        return !(record instanceof SkyStrikeRecord q)||q.aci$skyStrike()==null;
    }
    public static boolean skyStrikeFollow(Object record,LivingEntity target){
        var b=record instanceof SkyStrikeRecord q?q:null;var f=b==null?null:b.aci$skyStrike();
        return f==null||target==f.foe&&skyStrikeLive(b,f)&&f.dragonPulse==f.world.getGameTime();
    }
    public static boolean skyStrikeHit(Object record,DragonSlayerKit.Striker c,LivingEntity t,float n,BooleanSupplier stock){
        var b=record instanceof SkyStrikeRecord q?q:null;var f=b==null?null:b.aci$skyStrike();
        if(f==null)return stock.getAsBoolean();
        if(ACTIVE.get()!=null||!skyStrikeLive(b,f)||c!=f.dragonStriker||t!=f.foe||f.shadowWork
            ||n!=(f.lane.skyRoar()?55f:f.lane.fireWhip()?70f:f.lane.ragingBolt()?300f:75f)
            ||f.dragonPulse==f.world.getGameTime()||f.strikes>=(f.lane.skyRoar()?4:1))return false;
        f.dragonPulse=f.world.getGameTime();f.strikes++;f.shadowWork=true;ACTIVE.set(f);
        try{return stock.getAsBoolean();}finally{f.shadowWork=false;ACTIVE.remove();}
    }
    private static boolean quietExtra(Mob a,Lane r){
        return !ScopedElementalDragonKitState.aci$charges().containsKey(a.getUUID())
            &&Arrays.stream(DualDragon.Mode.values()).noneMatch(mode->DualDragon.isActive(a,mode))
            &&(r.fireWhip()?!FireDragonMagic.forced(a):!LightningDragonMagic.forced(a)&&StormSurge.area(a)==1);
    }
    private static List<?> extraQueue(boolean bolt){return bolt?ScopedElementalSpecialState.Bolts.aci$strikes():ScopedElementalSpecialState.Whips.aci$whips();}
    private static boolean extraDragonOpportunity(ServerLevel w,Mob a,Mob t,Lane r){
        if(!r.extraDragon())return true;
        if(!quietExtra(a,r)||t.isPassenger()||t.isVehicle()||a.distanceToSqr(t)<(r.fireWhip()?2.25:9)
            ||!boundedGround(w,a.position(),r.fireWhip()?8:32)||!boundedGround(w,t.position(),6)
            ||r.fireWhip()&&Math.abs(a.getY()-t.getY())>1.25)return false;
        for(boolean bolt:new boolean[]{true,false})for(var o:extraQueue(bolt)){
            if(!(o instanceof SkyStrikeRecord b))return false;
            if(b.aci$skyWorld()==w&&(b.aci$skyStriker().caster()==a||b.aci$markedFoe()==t
                ||b.aci$skyStrike()!=null&&b.aci$skyStrike().foe==t))return false;
        }
        return true;
    }
    private static boolean exactExtraDragon(Frame f,DragonSlayerKit.Striker s){
        return elementalCast(f,s)&&s.scale()==1f&&s.element()==(f.lane.fireWhip()?TensuraDamageTypes.FIRE_ELEMENTAL:TensuraDamageTypes.LIGHTNING_ELEMENTAL);
    }
    public static boolean admitExtraDragon(List<?> q,Object key,ServerLevel w,DragonSlayerKit.Striker c,LivingEntity marked,
                                           boolean bolt,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||c.caster()!=f.actor)return stock.getAsBoolean();
        if(!f.lane.extraDragon()||f.lane.ragingBolt()!=bolt||q!=extraQueue(bolt)||!authority(f)||f.world!=w||!exactExtraDragon(f,c)
            ||!extraDragonOpportunity(w,f.actor,f.foe,f.lane)||bolt&&(marked!=f.foe||DragonSlayerKit.lookTarget(f.actor,32)!=marked)
            ||f.skyStrike!=null||!(key instanceof SkyStrikeRecord b)||b.aci$skyStrike()!=null||b.aci$skyStart()!=f.born
            ||b.aci$skyWorld()!=w||b.aci$skyStriker()!=c||b.aci$markedFoe()!=marked)throw new ProfileChanged();
        b.aci$skyStrike(f);
        if(!stock.getAsBoolean()){b.aci$skyStrike(null);throw new ProfileChanged();}
        f.skyStrike=b;f.dragonStriker=c;return true;
    }
    public static void sweepExtraDragon(net.minecraft.server.MinecraftServer server,boolean bolt){
        if(!server.isSameThread())return;
        extraQueue(bolt).removeIf(o->o instanceof SkyStrikeRecord b&&b.aci$skyStrike()!=null
            &&b.aci$skyWorld().getServer()==server&&!skyStrikeLive(b,b.aci$skyStrike()));
    }
    private static boolean ownsCharging(FireCharge q){
        return q!=null&&!q.foreign&&q.value!=null&&q.value.length==2&&q.value[0]==q.lane.dragonCharge()
            &&ScopedElementalDragonKitState.aci$charges().get(q.actor.getUUID())==q.value;
    }
    private static Lane selectedNativeChant(ManasSkillInstance i){
        var id=i==null?null:i.getSkillId();
        var r=id==null||!"trnightmare".equals(id.getNamespace())?null:LANES.get(id.getPath());
        return r!=null&&(r.boundedDragonChant()||r.darkDragonCrash()||r.darkDragonGrief())?r:null;
    }
    static boolean scopedDragonChant(ManasSkillInstance i){return selectedNativeChant(i)!=null;}
    static boolean exclusiveDarkCrash(ManasSkillInstance i){var r=route(i,0);return r!=null&&(r.darkDragonCrash()||r.darkDragonGrief());}
    static boolean darkCrashBusy(Mob a){
        if(DARK_CRASH_USED&&ScopedShadowDragonCrash.busy(a))return true;
        var f=DARK_GRIEF_USED?PENDING.get(a):null;
        return f!=null&&f.lane.darkDragonGrief()&&ScopedShadowSacredGrief.running(f.darkGrief);
    }
    static boolean exclusiveWhiteClaw(ManasSkillInstance i){var r=route(i,0);return r!=null&&r.whiteClaw();}
    static boolean exclusiveShadowStep(ManasSkillInstance i){var r=route(i,0);return r!=null&&r.shadowStep();}
    static boolean chargedDragonChant(ManasSkillInstance i){
        var r=selectedNativeChant(i);return r!=null&&r.dragonCharge()!=0;
    }
    static boolean holdFire(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick,BooleanSupplier stock){
        if(!(t instanceof Mob foe)||!(a.level() instanceof ServerLevel w)||CHARGE_INPUT.get()!=null)return false;
        var r=route(i,0);var slots=TensuraStorages.getAbilityFrom(a);
        if(r==null||r.dragonCharge()==0||tick<0||tick>=r.windup||slots==null||!slots.isAbilityInActivePreset(key,i.getSkill(),0)
            ||!aim(a,t,i,0))return false;
        var q=FIRE_CHARGES.get(a);
        if(q==null){
            if(tick!=0||ScopedElementalDragonKitState.aci$charges().containsKey(a.getUUID()))return false;
            q=new FireCharge(a,foe,i,r,w,key);FIRE_CHARGES.put(a,q);
        }else if(!ownsCharging(q)||q.foe!=foe||q.skill!=i||q.key!=key||q.world!=w||q.lane!=r||q.prior+1!=tick
            ||w.getGameTime()-q.born>r.windup+3)return false;
        q.charged=false;CHARGE_INPUT.set(q);
        try{
            boolean ok=stock.getAsBoolean();
            if(!ok||!q.charged||!ownsCharging(q)||!live(a,foe,i,r,w)||FIRE_CHARGES.get(a)!=q)return false;
            q.prior=tick;return true;
        }finally{CHARGE_INPUT.remove();}
    }
    public static void chargeUpdate(LivingEntity a,int bit,Runnable stock){
        var q=FIRE_CHARGES.get(a);var active=CHARGE_INPUT.get();
        if(active==null||active!=q||active.actor!=a){
            if(q!=null){q.foreign=true;FIRE_CHARGES.remove(a,q);}
            stock.run();return;
        }
        if(active.charged||bit!=q.lane.dragonCharge()||!live(q.actor,q.foe,q.skill,q.lane,q.world)
            ||q.value==null&&ScopedElementalDragonKitState.aci$charges().containsKey(a.getUUID())
            ||q.value!=null&&!ownsCharging(q))return;
        stock.run();
        var next=ScopedElementalDragonKitState.aci$charges().get(a.getUUID());
        if(next instanceof long[] raw&&raw.length==2&&raw[0]==bit&&raw[1]==q.world.getGameTime()&&(q.value==null||q.value==raw)){
            if(FIRE_CHARGES.get(a)==q){q.value=raw;q.charged=true;}
            else if(!q.foreign)ScopedElementalDragonKitState.aci$charges().remove(a.getUUID(),raw);
        }
    }
    public static void chargeStop(LivingEntity a,Runnable stock){
        var q=FIRE_CHARGES.get(a);var f=ACTIVE.get();
        if(f!=null&&f.actor==a&&f.charge!=null){
            if(f.chargeStopped||q!=f.charge||!ownsCharging(q))return;
            stock.run();
            if(!ScopedElementalDragonKitState.aci$charges().containsKey(a.getUUID())){
                f.chargeStopped=true;FIRE_CHARGES.remove(a,q);
            }
            return;
        }
        // Other native callers retain control even if the same bit would originally be refreshed in place.
        if(q!=null){q.foreign=true;FIRE_CHARGES.remove(a,q);}
        stock.run();
    }
    static void finishFireHold(Mob a,ManasSkillInstance i){
        var q=FIRE_CHARGES.get(a);if(q==null||q.skill!=i)return;
        FIRE_CHARGES.remove(a,q);
        if(ownsCharging(q))ScopedElementalDragonKitState.aci$charges().remove(a.getUUID(),q.value);
    }
    private static boolean quietDragon(Mob a,Lane r){
        var q=FIRE_CHARGES.get(a);
        return (!ScopedElementalDragonKitState.aci$charges().containsKey(a.getUUID())
                ||r.dragonCharge()!=0&&q!=null&&q.lane==r&&ownsCharging(q))
            &&(!r.boundedDragonChant()||Arrays.stream(DualDragon.Mode.values()).noneMatch(mode->DualDragon.isActive(a,mode)))
            &&(!DualDragon.isActive(a,DualDragon.Mode.LIGHTNING_FLAME)||ScopedDualDragonForms.lightningOriginal(a,a.getTarget()))
            &&(!r.lightningDragon()||StormSurge.area(a)==1)
            &&!(r.fireDragon()?FireDragonMagic.forced(a):LightningDragonMagic.forced(a));
    }
    private static boolean elementalOpportunity(ServerLevel w,Mob a,Mob t,Lane r){
        if(!r.elementalDragon())return true;
        if(!quietDragon(a,r)||t.isPassenger()||t.isVehicle()||a.distanceToSqr(t)<9
            ||!boundedGround(w,a.position(),r.fireDragon()?r.fireScope():27))return false;
        if(r.newLightningChant())return noLightningOwner(a,t,w,null)
            &&(!r.thunder()||boundedGround(w,t.position(),10));
        if(!r.fireDragon())return true;
        for(var o:ScopedElementalDragonFireState.aci$breaths()){
            if(!(o instanceof FireDragonBreath record)||record.aci$striker().caster()==a
                ||record.aci$level()==w&&record.aci$elementalCast()!=null&&record.aci$elementalCast().foe==t)return false;
        }
        if(r.newFireChant())for(var o:ScopedElementalDragonFireState.aci$balls()){
            if(!(o instanceof FireDragonBall record)||record.aci$ballStriker().caster()==a
                ||record.aci$ballWorld()==w&&record.aci$ballScope()!=null&&record.aci$ballScope().foe==t)return false;
        }
        return true;
    }
    private static Vec3 ballMuzzle(Mob a,Vec3 dir){return a.getEyePosition().add(dir.scale(.9)).add(0,.15,0);}
    private static boolean ballPath(ServerLevel w,Vec3 p,Vec3 dir){
        if(dir==null||Math.abs(dir.lengthSqr()-1)>1.e-6||!Double.isFinite(dir.lengthSqr()))return false;
        // Conservative loaded coverage of the entire native fixed flight plus its 7-block broadphase.
        for(int d=0;d<=44;d+=4)if(!boundedGround(w,p.add(dir.scale(d)),9))return false;
        return true;
    }
    private static Vec3 halberdMuzzle(Mob a,Vec3 direction){return a.getEyePosition().add(direction.scale(.8)).add(0,.1,0);}
    private static boolean elementalAim(Mob a,Mob t,Lane r){
        var dir=a.getLookAngle().normalize();var p=r.fireDragon()?a.getEyePosition().add(0,-.15,0):a.getEyePosition().add(dir.scale(.4)).add(0,-.12,0);
        if(r.thunder())return DragonSlayerKit.lookTarget(a,6)==t;
        if(r.halberd())return a.level() instanceof ServerLevel w&&ballPath(w,halberdMuzzle(a,dir),dir)
            &&t.getBoundingBox().inflate(.9).clip(halberdMuzzle(a,dir),halberdMuzzle(a,dir).add(dir.scale(40))).isPresent();
        if(r.fireBall()){
            var start=ballMuzzle(a,dir);
            return a.level() instanceof ServerLevel w&&ballPath(w,start,dir)
                &&t.getBoundingBox().inflate(1).clip(start,start.add(dir.scale(40))).isPresent();
        }
        return r.fireDragon()?DragonSlayerKit.inCone(t,p,dir,r.fireLength(),r.fireHalf()):t.getBoundingBox().inflate(1).clip(p,p.add(dir.scale(25))).isPresent();
    }
    public static boolean preserveDragonCharge(LivingEntity a){
        var f=ACTIVE.get();
        // These two native roar classes do not create a charge (chargeBit 0); leave external entries alone.
        return f!=null&&f.actor==a&&f.lane.dragonCharge()==0&&(f.lane.elementalDragon()||f.lane.extraDragon());
    }
    private static boolean exactElemental(Frame f,DragonSlayerKit.Striker c){
        return c!=null&&c.caster()==f.actor&&c.magic()==f.skill.getSkill()&&c.instance()==f.skill&&c.mode()==0&&c.scale()==1f
            &&c.element()==(f.lane.fireDragon()?TensuraDamageTypes.FIRE_ELEMENTAL:TensuraDamageTypes.LIGHTNING_ELEMENTAL);
    }
    private static boolean elementalCast(Frame f,DragonSlayerKit.Striker c){
        return c!=null&&c.caster()==f.actor&&c.magic()==f.skill.getSkill()&&c.instance()==f.skill&&c.mode()==0;
    }
    public static void fireRoarPreflight(ServerLevel w,DragonSlayerKit.Striker c){
        var f=ACTIVE.get();if(f==null||!elementalCast(f,c))return;
        if(!f.lane.fireDragon()||f.lane.fireBall()||!authority(f)||f.world!=w||!exactElemental(f,c)||!elementalOpportunity(w,f.actor,f.foe,f.lane))
            throw new ProfileChanged();
    }
    public static boolean admitFireRoar(List<?> nativeQueue,Object rec,ServerLevel w,DragonSlayerKit.Striker c,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||!elementalCast(f,c))return stock.getAsBoolean();
        if(!f.lane.fireDragon()||f.lane.fireBall()||f.fireDragon!=null||!authority(f)||f.world!=w||!exactElemental(f,c)
            ||nativeQueue!=ScopedElementalDragonFireState.aci$breaths()||!(rec instanceof FireDragonBreath b)
            ||b.aci$elementalCast()!=null||b.aci$level()!=w||b.aci$striker()!=c||b.aci$start()!=f.born||b.aci$span()!=f.lane.span
            ||b.aci$interval()!=(f.lane.lotus()?4:10)||b.aci$length()!=f.lane.fireLength()||b.aci$half()!=f.lane.fireHalf()
            ||b.aci$damage()!=f.lane.fireDamage()||b.aci$maxHits()!=f.lane.fireMaxPulses()
            ||b.aci$burn()!=(f.lane.lotus()?8:5)||b.aci$knockback()!=(f.lane.lotus()?.3:.25)||b.aci$lotus()!=f.lane.lotus()
            ||!elementalOpportunity(w,f.actor,f.foe,f.lane))throw new ProfileChanged();
        b.aci$elementalCast(f);
        if(!stock.getAsBoolean()){b.aci$elementalCast(null);throw new ProfileChanged();}
        f.fireDragon=b;f.dragonStriker=c;return true;
    }
    private static boolean fireRoarLive(FireDragonBreath b,Frame f){
        return f!=null&&b!=null&&f.lane.fireDragon()&&!f.lane.fireBall()&&f.fireDragon==b&&f.dragonStriker==b.aci$striker()&&b.aci$level()==f.world
            &&f.accepted&&PENDING.get(f.actor)==f&&authority(f)&&quietDragon(f.actor,f.lane)&&boundedGround(f.world,f.actor.position(),f.lane.fireScope())
            &&!f.foe.isPassenger()&&!f.foe.isVehicle();
    }
    public static void sweepFireRoars(List<?> queue,net.minecraft.server.MinecraftServer server){
        if(!server.isSameThread())return;
        queue.removeIf(o->o instanceof FireDragonBreath b&&b.aci$elementalCast()!=null&&b.aci$level().getServer()==server
            &&!fireRoarLive(b,b.aci$elementalCast()));
    }
    public static <T extends Entity> List<T> fireDragonTargets(Object record,ServerLevel w,Class<T> type,Supplier<List<T>> stock){
        var b=record instanceof FireDragonBreath q?q:null;var f=b==null?null:b.aci$elementalCast();
        if(f==null)return stock.get();
        return w==f.world&&type==LivingEntity.class&&fireRoarLive(b,f)?stock.get().stream().filter(e->e==f.foe).toList():List.of();
    }
    public static boolean fireDragonFollow(Object record,LivingEntity target){
        var b=record instanceof FireDragonBreath q?q:null;var f=b==null?null:b.aci$elementalCast();
        return f==null||target==f.foe&&fireRoarLive(b,f)&&f.dragonPulse==f.world.getGameTime();
    }
    public static List<LivingEntity> lightningLine(DragonSlayerKit.Striker c,ServerLevel w,
                                               LivingEntity a,double width,Supplier<List<LivingEntity>> stock){
        var f=ACTIVE.get();if(f==null||!elementalCast(f,c))return stock.get();
        if(!f.lane.lightningDragon()||f.lane.newLightningChant()||!exactElemental(f,c)||a!=f.actor||w!=f.world||width!=1||!authority(f)
            ||!quietDragon(f.actor,f.lane))return List.of();
        f.dragonStriker=c;return stock.get().stream().filter(e->e==f.foe).toList();
    }
    public static boolean elementalChain(DragonSlayerKit.Striker c){
        var f=ACTIVE.get();return f==null||!f.lane.lightningDragon()||!elementalCast(f,c);
    }
    public static boolean elementalAfterStrike(DragonSlayerKit.Striker c,LivingEntity t){
        var f=ACTIVE.get();
        if(f!=null&&f.lane.skyDrill()&&elementalCast(f,c))return false;
        if(f!=null&&f.lane.portableStrike()&&elementalCast(f,c))return t==f.foe&&skyStrikeLive(f.skyStrike,f);
        return f==null||!f.lane.elementalDragon()||!elementalCast(f,c)||t==f.foe&&quietDragon(f.actor,f.lane)&&authority(f);
    }
    public static boolean elementalDragonHit(DragonSlayerKit.Striker c,LivingEntity t,float damage,Object record,BooleanSupplier stock){
        var parent=ACTIVE.get();var b=record instanceof FireDragonBreath q?q:null;var f=b==null?parent:b.aci$elementalCast();
        if(f==null||!elementalCast(f,c)||!f.lane.elementalDragon())return stock.getAsBoolean();
        if(!exactElemental(f,c)||!authority(f)||!quietDragon(f.actor,f.lane)||t!=f.foe||f.shadowWork
            ||f.dragonStriker!=c||damage!=(b==null?250f:f.lane.fireDamage())||b==null&&(!f.lane.lightningDragon()||f.lane.newLightningChant()||f.strikes!=0)
            ||b!=null&&(parent!=null||!fireRoarLive(b,f)||f.dragonPulse==f.world.getGameTime()||f.strikes>=f.lane.fireMaxPulses()))return false;
        f.dragonPulse=f.world.getGameTime();f.strikes++;f.shadowWork=true;ACTIVE.set(f);
        try{return stock.getAsBoolean();}finally{f.shadowWork=false;if(parent==null)ACTIVE.remove();}
    }
    public static boolean admitFireBall(List<?> queue,Object raw,ServerLevel w,DragonSlayerKit.Striker s,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||s.caster()!=f.actor)return stock.getAsBoolean();
        if(!f.lane.fireBall()||!authority(f)||!f.chargeStopped||!exactElemental(f,s)||f.fireBall!=null
            ||queue!=ScopedElementalDragonFireState.aci$balls()||w!=f.world||!elementalOpportunity(w,f.actor,f.foe,f.lane)
            ||!elementalAim(f.actor,f.foe,f.lane)||!(raw instanceof FireDragonBall b)||b.aci$ballScope()!=null||b.aci$ballWorld()!=w
            ||b.aci$ballStriker()!=s||b.aci$ballTravel()!=0||!b.aci$ballDir().equals(f.actor.getLookAngle().normalize())
            ||!b.aci$ballPos().equals(ballMuzzle(f.actor,b.aci$ballDir())))throw new ProfileChanged();
        b.aci$ballScope(f);
        if(!stock.getAsBoolean()){b.aci$ballScope(null);throw new ProfileChanged();}
        f.fireBall=b;f.dragonStriker=s;return true;
    }
    private static FireDragonBall ball(Object raw){return raw instanceof FireDragonBall b?b:null;}
    private static boolean foreignFireQueue(Frame f){
        for(var q:ScopedElementalDragonFireState.aci$balls()){
            if(!(q instanceof FireDragonBall b)||b!=f.fireBall&&b.aci$ballStriker().caster()==f.actor)return true;
        }
        for(var q:ScopedElementalDragonFireState.aci$breaths()){
            if(!(q instanceof FireDragonBreath b)||b.aci$striker().caster()==f.actor)return true;
        }
        return false;
    }
    private static boolean fireBallLive(FireDragonBall b,Frame f){
        return b!=null&&f!=null&&f.lane.fireBall()&&b==f.fireBall&&b.aci$ballWorld()==f.world&&b.aci$ballStriker()==f.dragonStriker
            &&f.accepted&&PENDING.get(f.actor)==f&&authority(f)&&quietDragon(f.actor,f.lane)&&!foreignFireQueue(f)
            &&!f.foe.isPassenger()&&!f.foe.isVehicle()&&b.aci$ballTravel()>=0&&b.aci$ballTravel()<=41.4
            &&boundedGround(f.world,b.aci$ballPos(),10);
    }
    public static void sweepFireBalls(net.minecraft.server.MinecraftServer server){
        if(!server.isSameThread())return;
        var q=ScopedElementalDragonFireState.aci$balls();
        // Snapshot before iterating: foreignFireQueue also observes it, never edits it.
        var retired=new HashSet<Object>();
        for(var raw:q)if(raw instanceof FireDragonBall b&&b.aci$ballScope()!=null&&b.aci$ballWorld().getServer()==server
            &&!fireBallLive(b,b.aci$ballScope()))retired.add(raw);
        if(!retired.isEmpty())q.removeIf(retired::contains);
    }
    public static List<LivingEntity> ballAlong(Object raw,ServerLevel w,LivingEntity a,Vec3 from,Vec3 to,double width,
                                              Supplier<List<LivingEntity>> stock){
        var b=ball(raw);var f=b==null?null:b.aci$ballScope();if(f==null)return stock.get();
        if(w!=f.world||a!=f.actor||width!=1||!from.equals(b.aci$ballPos())||to.distanceToSqr(from)>1.401*1.401
            ||!fireBallLive(b,f)||!boundedGround(w,to,8)){f.revoked=true;return List.of();}
        var victims=stock.get();
        if(victims.isEmpty())return List.of();
        if(victims.getFirst()!=f.foe){f.revoked=true;return List.of();} // Do not let an ACI shot tunnel through a foreign native first collision.
        return List.of(f.foe);
    }
    public static <T extends Entity> List<T> ballSplash(Object raw,ServerLevel w,Class<T> type,Vec3 point,LivingEntity direct,
                                                        Supplier<List<T>> stock){
        var b=ball(raw);var f=b==null?null:b.aci$ballScope();if(f==null)return stock.get();
        if(w!=f.world||type!=LivingEntity.class||direct!=null||!fireBallLive(b,f)||!boundedGround(w,point,8))return List.of();
        return stock.get().stream().filter(e->e==f.foe).toList();
    }
    public static boolean ballHit(Object raw,DragonSlayerKit.Striker s,LivingEntity t,Vec3 point,LivingEntity direct,
                                  float damage,BooleanSupplier stock){
        var b=ball(raw);var f=b==null?null:b.aci$ballScope();if(f==null)return stock.getAsBoolean();
        if(ACTIVE.get()!=null||s!=f.dragonStriker||t!=f.foe||f.strikes!=0||!exactElemental(f,s)
            ||!fireBallLive(b,f)||!boundedGround(f.world,point,8)||damage!=(direct==null?80f:220f)
            ||direct!=null&&direct!=t)return false;
        f.ballImpact=point;f.strikes++;f.shadowWork=true;ACTIVE.set(f);
        try{return stock.getAsBoolean();}
        finally{f.shadowWork=false;ACTIVE.remove();}
    }
    public static boolean ballFollow(Object raw,LivingEntity t,Vec3 point){
        var b=ball(raw);var f=b==null?null:b.aci$ballScope();
        return f==null||t==f.foe&&f.strikes==1&&point!=null&&point.equals(f.ballImpact)&&fireBallLive(b,f);
    }
    private static boolean noLightningOwner(Mob a,Mob foe,ServerLevel w,LightningDragonRecord mine){
        for(var raw:ScopedElementalDragonLightningState.aci$bodies()){
            if(!(raw instanceof LightningDragonOccupant b)||b.aci$lightStriker().caster()==a)return false;
        }
        for(var raw:ScopedElementalSpecialState.Bolts.aci$strikes()){
            if(!(raw instanceof SkyStrikeRecord b)||b.aci$skyStriker().caster()==a)return false;
        }
        for(var queue:List.of(ScopedElementalDragonLightningState.aci$spears(),ScopedElementalDragonLightningState.aci$domes()))
            for(var raw:queue){
                if(!(raw instanceof LightningDragonRecord b)||b!=mine&&(b.aci$lightStriker().caster()==a
                    ||b.aci$lightWorld()==w&&b.aci$lightScope()!=null&&b.aci$lightScope().foe==foe))return false;
            }
        return true;
    }
    public static boolean admitLightningChant(List<?> queue,Object raw,ServerLevel w,DragonSlayerKit.Striker s,
                                               LivingEntity center,Vec3 point,boolean dome,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||s.caster()!=f.actor)return stock.getAsBoolean();
        if(!f.lane.newLightningChant()||dome!=f.lane.thunder()||f.lightningRecord!=null||w!=f.world
            ||!authority(f)||!exactElemental(f,s)||!elementalOpportunity(w,f.actor,f.foe,f.lane)||!elementalAim(f.actor,f.foe,f.lane)
            ||queue!=(dome?ScopedElementalDragonLightningState.aci$domes():ScopedElementalDragonLightningState.aci$spears())
            ||!(raw instanceof LightningDragonRecord r)||r.aci$lightScope()!=null||r.aci$lightWorld()!=w||r.aci$lightStriker()!=s)
            throw new ProfileChanged();
        if(dome){
            if(!f.chargeStopped||!(r instanceof LightningDome d)||center!=f.foe||d.aci$nativeCenter()!=center
                ||point==null||!point.equals(f.foe.position())||!point.equals(d.aci$nativePoint())||d.aci$nativeDue()!=f.born+10
                ||!boundedGround(w,point,10))throw new ProfileChanged();
        }else if(!(r instanceof LightningSpear b)||b.aci$lightTravel()!=0||!b.aci$nativeHits().isEmpty()
            ||!f.actor.getLookAngle().normalize().equals(b.aci$lightDir())||!halberdMuzzle(f.actor,b.aci$lightDir()).equals(b.aci$lightPos()))
            throw new ProfileChanged();
        r.aci$lightScope(f);
        if(!stock.getAsBoolean()){r.aci$lightScope(null);throw new ProfileChanged();}
        f.lightningRecord=r;f.dragonStriker=s;return true;
    }
    private static boolean lightningChantLive(LightningDragonRecord l,Frame f){
        if(l==null||f==null||l!=f.lightningRecord||l.aci$lightWorld()!=f.world||l.aci$lightStriker()!=f.dragonStriker
            ||!f.accepted||PENDING.get(f.actor)!=f||!authority(f)||!quietDragon(f.actor,f.lane)||!noLightningOwner(f.actor,f.foe,f.world,l)
            ||f.foe.isPassenger()||f.foe.isVehicle())return false;
        return f.lane.halberd()&&l instanceof LightningSpear b&&b.aci$lightTravel()>=0&&b.aci$lightTravel()<42.5001
            &&boundedGround(f.world,b.aci$lightPos(),7)||f.lane.thunder()&&l instanceof LightningDome d
            &&d.aci$nativeCenter()==f.foe&&d.aci$nativeDue()==f.born+10&&boundedGround(f.world,d.aci$nativePoint(),10)
            &&f.foe.distanceToSqr(d.aci$nativePoint())<=64;
    }
    public static void sweepLightningChants(net.minecraft.server.MinecraftServer server,boolean dome){
        if(!server.isSameThread())return;
        var queue=dome?ScopedElementalDragonLightningState.aci$domes():ScopedElementalDragonLightningState.aci$spears();
        var retired=Collections.newSetFromMap(new IdentityHashMap<Object,Boolean>());
        for(var raw:queue)if(raw instanceof LightningDragonRecord r&&r.aci$lightScope()!=null
            &&r.aci$lightWorld().getServer()==server&&!lightningChantLive(r,r.aci$lightScope()))retired.add(raw);
        if(!retired.isEmpty())queue.removeIf(retired::contains);
    }
    public static List<LivingEntity> lightningSpearAlong(Object raw,ServerLevel w,LivingEntity a,Vec3 from,Vec3 to,double width,
                                                         Supplier<List<LivingEntity>> stock){
        var b=raw instanceof LightningSpear spear?spear:null;var f=b==null?null:b.aci$lightScope();if(f==null)return stock.get();
        if(!f.lane.halberd()||w!=f.world||a!=f.actor||!from.equals(b.aci$lightPos())||width!=.9
            ||!boundedGround(w,to,6)||to.distanceToSqr(from)>2.501*2.501||!lightningChantLive(b,f)){f.revoked=true;return List.of();}
        if(f.strikes>0)return List.of();
        for(var candidate:stock.get()){
            if(candidate==f.foe)return List.of(f.foe);
            f.revoked=true;break; // Do not let the scoped replacement tunnel past its native first collision.
        }
        return List.of();
    }
    public static boolean managedThunder(Object raw){
        return raw instanceof LightningDome e&&e.aci$lightScope()!=null;
    }
    public static boolean lightningChantHit(Object raw,DragonSlayerKit.Striker s,LivingEntity t,float amount,BooleanSupplier stock){
        var l=raw instanceof LightningDragonRecord r?r:null;var f=l==null?null:l.aci$lightScope();
        if(f==null)return stock.getAsBoolean();
        if(ACTIVE.get()!=null||!exactElemental(f,s)||!lightningChantLive(l,f)||s!=f.dragonStriker||t!=f.foe||f.strikes!=0
            ||(l instanceof LightningDome d?amount!=750f||f.world.getGameTime()!=d.aci$nativeDue()
                :amount!=260f||!(l instanceof LightningSpear b)||!b.aci$nativeHits().contains(t.getId())))return false;
        f.strikes++;f.shadowWork=true;ACTIVE.set(f);
        try{return stock.getAsBoolean();}
        finally{f.shadowWork=false;ACTIVE.remove();}
    }
    public static boolean thunderPush(Object raw,LivingEntity t,Vec3 origin,double knockback){
        if(!(raw instanceof LightningDome d)||d.aci$lightScope()==null)return true;
        var f=d.aci$lightScope();
        return t==f.foe&&origin!=null&&origin.equals(d.aci$nativePoint())&&knockback==.8&&f.strikes==1
            &&f.world.getGameTime()==d.aci$nativeDue()&&lightningChantLive(d,f);
    }
    private static boolean fireEffectLive(Frame f){
        if(f.lane.skyDrill())return f.skyStrike instanceof ScopedSkyDrill.Body b&&drillLive(b);
        if(f.lane.newLightningChant())return lightningChantLive(f.lightningRecord,f);
        return f.lane.fireBall()?fireBallLive(f.fireBall,f):fireRoarLive(f.fireDragon,f);
    }
    private static boolean fireSource(Frame f,DamageSource source){
        return source!=null&&source.getEntity()==f.actor&&source instanceof TensuraDamageSource ds
            &&ds.tensura$getAbilityInstance()==f.skill&&ds.tensura$getAbilityMode()==0
            &&(source.is(f.lane.skyDrill()?TensuraDamageTypes.WIND_ELEMENTAL:f.lane.newLightningChant()?TensuraDamageTypes.LIGHTNING_ELEMENTAL:TensuraDamageTypes.FIRE_ELEMENTAL)
                ||source.is(TensuraDamageTypes.MAGIC_GENERIC));
    }
    public static boolean fireDirect(Entity t,DamageSource source,BooleanSupplier nativeWrite){
        var f=ACTIVE.get();
        return (f==null||!f.lane.boundedDragonChant()||!f.shadowWork||!fireSource(f,source)||t==f.foe&&fireEffectLive(f))
            &&nativeWrite.getAsBoolean();
    }
    public static boolean firePair(Entity t,DamageSource d,DamageSource e,BooleanSupplier nativeWrite){
        var f=ACTIVE.get();
        if(f==null||!f.lane.boundedDragonChant()||!f.shadowWork||!fireSource(f,d)&&!fireSource(f,e))return nativeWrite.getAsBoolean();
        if(t!=f.foe||!fireSource(f,d)||!fireSource(f,e)||!fireEffectLive(f)||f.fireSplitOne!=null)return false;
        f.fireSplitOne=d;f.fireSplitTwo=e;
        try{return nativeWrite.getAsBoolean();}
        finally{f.fireSplitOne=null;f.fireSplitTwo=null;}
    }
    public static boolean firePairWrite(Entity t,DamageSource d){
        var f=ACTIVE.get();
        return f==null||d!=f.fireSplitOne&&d!=f.fireSplitTwo||t==f.foe&&fireEffectLive(f);
    }
    private static boolean darkDragonClean(Mob a){
        return !ShadowDragonMagic.forceOn(a)&&!ShadowDragonMagic.driveOn(a);
    }
    private static boolean darkDragonOpportunity(ServerLevel w,Mob a,Mob t,Lane r){
        if(!r.shadowDragon())return true;
        if(r.darkDragonCrash())return darkDragonClean(a)&&ScopedShadowDragonCrash.opportunity(w,a,t);
        if(r.darkDragonGrief())return darkDragonClean(a)&&ScopedShadowSacredGrief.opportunity(w,a,t);
        if(!darkDragonClean(a)||t.isPassenger()||t.isVehicle()||!boundedGround(w,a.position(),r.darkDragonWing()?6:14))return false;
        if(r.darkDragonRoar())return a.distanceToSqr(t)>=9&&!t.hasEffect(MobEffects.BLINDNESS)&&darkRoarVacant(w,a,t);
        if(r.darkDragonSlash())return a.distanceToSqr(t)>=16&&a.onGround()&&t.onGround()&&!a.isInLiquid()&&!t.isInLiquid()
            &&!SkillUtils.shouldCancelTeleportation(a)&&boundedGround(w,t.position(),4);
        return Math.abs(a.getY()-t.getY())<=1.25;
    }
    private static boolean darkDragonAim(ServerLevel w,Mob actor,Mob t,Lane r){
        if(r.darkDragonRoar())return SteelMagic.inCone(t,actor.getEyePosition().add(0,-.15,0),actor.getLookAngle().normalize(),10,20);
        if(r.darkDragonCrash())return WoodMagic.aimTarget(actor,ScopedShadowDragonCrash.RAY)==t;
        if(r.darkDragonGrief())return WoodMagic.aimTarget(actor,ScopedShadowSacredGrief.RAY)==t;
        if(!r.darkDragonSlash())return true;
        if(WoodMagic.aimTarget(actor,12)!=t)return false;
        return darkLanding(w,actor,t,ShadowDragonMagic.slashSpot(w,actor,t));
    }
    private static boolean darkLanding(ServerLevel w,Mob a,Mob t,Vec3 dot){
        if(dot==null||!a.onGround()||SkillUtils.shouldCancelTeleportation(a)||!boundedGround(w,dot,2)
            ||Math.abs(dot.y-t.getY())>1.5||a.position().distanceToSqr(dot)<4||a.position().distanceToSqr(dot)>169)return false;
        var bounds=a.getDimensions(a.getPose()).makeBoundingBox(dot);
        return w.noCollision(a,bounds)&&!bounds.intersects(t.getBoundingBox())
            &&w.getEntities(a,bounds,e->e!=a&&!e.isSpectator()&&e.isAlive()).isEmpty();
    }
    private static boolean darkRoarVacant(ServerLevel w,Mob a,Mob t){
        return ScopedShadowDragonState.aci$roars().stream().noneMatch(o->o instanceof DarkDragonRoar q
            &&q.aci$level()==w&&(q.aci$cast().caster()==a||q.aci$darkDragon()!=null&&q.aci$darkDragon().foe==t));
    }
    private static boolean exactDarkDragon(Frame f,ShadowDragonMagic.Cast c){
        return c!=null&&c.caster()==f.actor&&c.magic()==f.skill.getSkill()&&c.instance()==f.skill&&c.mode()==0;
    }
    static boolean darkGriefLaunching(Frame f){
        return ACTIVE.get()==f&&f.lane.darkDragonGrief()&&authority(f)&&darkDragonClean(f.actor);
    }
    static boolean darkGriefInFlight(Frame f,ScopedShadowSacredGrief.Body b){
        return f!=null&&f.accepted&&!f.revoked&&f.lane.darkDragonGrief()&&f.darkGrief==b&&f.darkCast==b.aci$cast()
            &&PENDING.get(f.actor)==f&&exactDarkDragon(f,b.aci$cast())&&darkDragonClean(f.actor)
            &&live(f.actor,f.foe,f.skill,f.lane,f.world,f.lane.range,true);
    }
    public static LivingEntity darkGriefAim(LivingEntity a,double reach,Supplier<LivingEntity> stock){
        var f=ACTIVE.get();if(f==null||f.actor!=a||!f.lane.darkDragonGrief())return stock.get();
        return reach==ScopedShadowSacredGrief.RAY&&live(f.actor,f.foe,f.skill,f.lane,f.world)
            &&ScopedShadowSacredGrief.opportunity(f.world,f.actor,f.foe)&&stock.get()==f.foe?f.foe:null;
    }
    public static boolean darkGriefStart(ServerLevel w,ShadowDragonMagic.Cast c,LivingEntity t,float d,float fin,long seed,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||f.actor!=c.caster()||!f.lane.darkDragonGrief())return stock.getAsBoolean();
        if(w!=f.world||!exactDarkDragon(f,c)||t!=f.foe||d!=100F||fin!=320F||!darkGriefLaunching(f)
            ||f.darkGrief!=null||f.darkCast!=null)return false;
        f.darkCast=c;
        boolean accepted=ScopedShadowSacredGrief.start(f,c,seed,stock);
        if(accepted)DARK_GRIEF_USED=true;
        return accepted;
    }
    public static LivingEntity darkCrashAim(LivingEntity a,double reach,Supplier<LivingEntity> stock){
        var f=ACTIVE.get();if(f==null||f.actor!=a||!f.lane.darkDragonCrash())return stock.get();
        return reach==ScopedShadowDragonCrash.RAY&&live(f.actor,f.foe,f.skill,f.lane,f.world)
            &&ScopedShadowDragonCrash.opportunity(f.world,f.actor,f.foe)&&stock.get()==f.foe?f.foe:null;
    }
    public static boolean darkCrashStarting(ShadowDragonMagic.Cast c){
        var f=ACTIVE.get();
        return f!=null&&f.actor==c.caster()&&f.lane.darkDragonCrash();
    }
    public static void darkCrashPreflight(ServerLevel w,ShadowDragonMagic.Cast c,LivingEntity victim,float hit,float splash){
        if(!darkCrashStarting(c))return;
        var f=ACTIVE.get();
        if(!exactDarkDragon(f,c)||w!=f.world||victim!=f.foe||hit!=230f||splash!=80f||!authority(f)
            ||!darkDragonClean(f.actor)||!ScopedShadowDragonCrash.opportunity(w,f.actor,f.foe))throw new ProfileChanged();
    }
    public static boolean admitDarkCrash(List<?> queue,Object raw,ServerLevel w,ShadowDragonMagic.Cast c,
                                         LivingEntity victim,float hit,float splash,BooleanSupplier stock){
        if(!darkCrashStarting(c))return stock.getAsBoolean();
        darkCrashPreflight(w,c,victim,hit,splash);
        var f=ACTIVE.get();
        if(queue!=dev.tensura.aci.mixin.ScopedShadowDragonCrashQueue.aci$crashes()
            ||!(raw instanceof ScopedShadowDragonCrash.Body b)||!ScopedShadowDragonCrash.attach(f,b,c,stock))
            throw new ProfileChanged();
        f.darkCast=c;DARK_CRASH_USED=true;return true;
    }
    public static Object darkCrashStartFall(Map<?,?> stock,ShadowDragonMagic.Cast c,Object key,Object expiry,
                                            Function<Map<?,?>,Object> put){
        if(!darkCrashStarting(c))return put.apply(stock);
        var f=ACTIVE.get();
        if(!authority(f)||f.darkCast!=c||f.darkCrash==null)throw new ProfileChanged();
        Object old=ScopedShadowDragonCrash.fallWrite(f.darkCrash,key,expiry,false,put);
        if(!ScopedShadowDragonCrash.started(f.darkCrash))throw new ProfileChanged();
        return old;
    }
    static boolean darkCrashInFlight(Frame f,ScopedShadowDragonCrash.Body b){
        return f!=null&&f.accepted&&!f.revoked&&f.lane.darkDragonCrash()&&f.darkCrash==b&&f.darkCast==b.aci$cast()
            &&PENDING.get(f.actor)==f&&exactDarkDragon(f,b.aci$cast())&&darkDragonClean(f.actor)
            &&live(f.actor,f.foe,f.skill,f.lane,f.world,f.lane.range,true);
    }
    static boolean darkCrashFallEnabled(Frame f){
        return f!=null&&f.accepted&&f.lane.darkDragonCrash()&&route(f.skill,0)==f.lane&&config(f.lane)
            &&darkDragonClean(f.actor);
    }
    public static LivingEntity darkSlashAim(LivingEntity a,double dist,Supplier<LivingEntity> nativeAim){
        var f=ACTIVE.get();if(f==null||f.actor!=a||!f.lane.darkDragonSlash())return nativeAim.get();
        return dist==12&&live(f.actor,f.foe,f.skill,f.lane,f.world)&&nativeAim.get()==f.foe?f.foe:null;
    }
    public static Vec3 darkSlashSpot(ServerLevel w,LivingEntity a,LivingEntity t,Supplier<Vec3> nativeLanding){
        var f=ACTIVE.get();if(f==null||f.actor!=a||!f.lane.darkDragonSlash())return nativeLanding.get();
        if(w!=f.world||t!=f.foe||!authority(f)||f.darkMoved||!darkDragonOpportunity(w,f.actor,f.foe,f.lane))return null;
        var dot=nativeLanding.get();if(!darkLanding(w,f.actor,f.foe,dot))return null;
        f.darkLanding=dot;return dot;
    }
    public static boolean darkSlashMove(LivingEntity a,Vec3 pos,float yaw,float pitch){
        var f=ACTIVE.get();if(f==null||f.actor!=a||!f.lane.darkDragonSlash())return true;
        if(f.darkMoved||f.darkLanding==null||!f.darkLanding.equals(pos)||!authority(f)||!darkLanding(f.world,f.actor,f.foe,pos)
            ||!Float.isFinite(yaw)||!Float.isFinite(pitch))throw new ProfileChanged();
        f.darkMoved=true;return true;
    }
    public static <T extends Entity> List<T> darkWingTargets(ShadowDragonMagic.Cast c,ServerLevel w,Class<T> type,Supplier<List<T>> stock){
        var f=ACTIVE.get();if(f==null||!exactDarkDragon(f,c))return stock.get();
        if(!f.lane.darkDragonWing()||f.world!=w||type!=LivingEntity.class||!authority(f))return List.of();
        f.darkCast=c;return stock.get().stream().filter(e->e==f.foe).toList();
    }
    public static boolean darkWingPush(LivingEntity t,Vec3 v,double n){
        var f=ACTIVE.get();return f==null||!f.lane.darkDragonWing()||t==f.foe&&authority(f)&&f.strikes==1
            &&n==.6&&Double.isFinite(v.lengthSqr())&&v.lengthSqr()<=1.01&&!t.isPassenger()&&!t.isVehicle();
    }
    public static void darkRoarPreflight(ShadowDragonMagic.Cast c,ServerLevel w){
        var f=ACTIVE.get();if(f==null||!exactDarkDragon(f,c))return;
        if(!f.lane.darkDragonRoar()||!authority(f)||w!=f.world||!darkDragonOpportunity(w,f.actor,f.foe,f.lane))
            throw new ProfileChanged();
    }
    public static boolean admitDarkRoar(List<?> nativeQueue,Object obj,ServerLevel w,ShadowDragonMagic.Cast c,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||!exactDarkDragon(f,c))return stock.getAsBoolean();
        if(!f.lane.darkDragonRoar()||f.darkRoar!=null||!authority(f)||f.world!=w||nativeQueue!=ScopedShadowDragonState.aci$roars()
            ||!(obj instanceof DarkDragonRoar q)||q.aci$darkDragon()!=null||q.aci$level()!=w||q.aci$cast()!=c
            ||q.aci$start()!=f.born||q.aci$damage()!=55f||!darkDragonOpportunity(w,f.actor,f.foe,f.lane))throw new ProfileChanged();
        q.aci$darkDragon(f);
        if(!stock.getAsBoolean()){q.aci$darkDragon(null);throw new ProfileChanged();}
        f.darkRoar=q;f.darkCast=c;return true;
    }
    private static boolean darkRoarLive(DarkDragonRoar q,Frame f){
        return f!=null&&q!=null&&f.lane.darkDragonRoar()&&f.darkRoar==q&&f.darkCast==q.aci$cast()&&q.aci$level()==f.world
            &&f.accepted&&PENDING.get(f.actor)==f&&authority(f)&&darkDragonClean(f.actor)&&boundedGround(f.world,f.actor.position(),12)
            &&!f.foe.isPassenger()&&!f.foe.isVehicle();
    }
    public static void sweepDarkRoars(List<?> nativeQueue,net.minecraft.server.MinecraftServer server){
        if(!server.isSameThread())return;
        nativeQueue.removeIf(o->o instanceof DarkDragonRoar q&&q.aci$darkDragon()!=null&&q.aci$level().getServer()==server
            &&!darkRoarLive(q,q.aci$darkDragon()));
    }
    public static <T extends Entity> List<T> darkRoarTargets(Object record,ServerLevel w,Class<T> type,Supplier<List<T>> stock){
        var q=record instanceof DarkDragonRoar s?s:null;var f=q==null?null:q.aci$darkDragon();
        if(f==null)return stock.get();
        return w==f.world&&type==LivingEntity.class&&darkRoarLive(q,f)?stock.get().stream().filter(e->e==f.foe).toList():List.of();
    }
    public static boolean darkDragonHit(ShadowDragonMagic.Cast c,LivingEntity t,float n,boolean reset,Object record,BooleanSupplier stock){
        var parent=ACTIVE.get();var q=record instanceof DarkDragonRoar s?s:null;var f=q==null?parent:q.aci$darkDragon();
        if(f==null||!exactDarkDragon(f,c)||!f.lane.shadowDragon())return stock.getAsBoolean();
        if(t!=f.foe||!authority(f)||!darkDragonClean(f.actor)||f.shadowWork||f.darkCast!=null&&f.darkCast!=c
            ||q==null&&(f.lane.darkDragonRoar()||f.strikes!=0)||q!=null&&(parent!=null||!darkRoarLive(q,f)||f.darkPulse==f.world.getGameTime())
            ||f.lane.darkDragonSlash()&&!f.darkMoved||reset!=(q!=null)||n!=(q!=null?55f:f.lane.darkDragonSlash()?110f:75f))return false;
        f.darkCast=c;f.darkPulse=f.world.getGameTime();f.strikes++;f.shadowWork=true;ACTIVE.set(f);
        try{return f.lane.darkDragonWing()?ScopedCompanionDragonForce.contact(f.actor,f.foe,f.skill,c,false,
            ()->ACTIVE.get()==f&&authority(f)&&f.darkCast==c&&f.strikes==1,stock):stock.getAsBoolean();}
        finally{f.shadowWork=false;if(parent==null)ACTIVE.remove();}
    }
    public static boolean darkDragonBlind(Object record,LivingEntity t,MobEffectInstance e,Entity origin,BooleanSupplier stock){
        var q=record instanceof DarkDragonRoar s?s:null;var f=q==null?null:q.aci$darkDragon();
        if(f==null)return stock.getAsBoolean();
        if(!darkRoarLive(q,f)||f.darkPulse!=f.world.getGameTime()||t!=f.foe||origin!=f.actor||!e.is(MobEffects.BLINDNESS)
            ||e.getDuration()!=60||e.getAmplifier()!=0)return false;
        var had=t.getEffect(MobEffects.BLINDNESS);
        if(had!=null&&had!=f.darkBlind)return false;
        boolean ok=stock.getAsBoolean();
        if(ok&&had==null&&t.getEffect(MobEffects.BLINDNESS)==e)f.darkBlind=e;
        return ok;
    }
    private static boolean whiteUnboosted(Mob a){
        return !WhiteDragonMagic.forceOn(a)&&!WhiteDragonMagic.driveOn(a);
    }
    private static boolean whiteOpportunity(ServerLevel w,Mob a,Mob t,Lane r){
        if(!r.white())return true;
        if(r.whiteClaw()&&!whiteClawVacant(a,t))return false;
        if(t.isPassenger()||t.isVehicle()||!whiteUnboosted(a)||a.distanceToSqr(t)<(r.whiteNova()||r.whiteClaw()?2.25:r.whiteRay()?36:9)
            ||!boundedGround(w,a.position(),r.whiteRay()?34:r.whiteRoar()?27:r.whiteBreath()?11:8))return false;
        if(r.whiteRay())return ScopedWhiteDragonState.aci$rays().stream().noneMatch(o->o instanceof WhiteRay q
            &&q.aci$level()==w&&(q.aci$cast().caster()==a||q.aci$whiteRay()!=null&&q.aci$whiteRay().foe==t));
        return !r.whiteBreath()||!t.hasEffect(MobEffects.WEAKNESS)&&whiteBreathVacant(w,a,t);
    }
    private static boolean whiteBreathVacant(ServerLevel w,Mob a,Mob t){
        return ScopedWhiteDragonState.aci$breaths().stream().noneMatch(o->o instanceof WhiteBreath q
            &&q.aci$level()==w&&(q.aci$cast().caster()==a||q.aci$whiteBreath()!=null&&q.aci$whiteBreath().foe==t));
    }
    private static boolean whiteAim(Mob a,Mob target,Lane r){
        if(r.whiteNova())return WoodMagic.aimTarget(a,4.5)==target;
        if(r.whiteRay())return a.hasLineOfSight(target);
        if(r.whiteClaw())return SteelMagic.inCone(target,a.getEyePosition().add(0,-.35,0),a.getLookAngle().normalize(),4.5,40);
        var p=a.getEyePosition().add(0,-.15,0);var v=a.getLookAngle().normalize();
        return r.whiteBreath()?SteelMagic.inCone(target,p,v,8,25):
            target.getBoundingBox().inflate(1).clip(p,p.add(v.scale(25))).isPresent();
    }
    private static boolean whiteCast(Frame f,WhiteDragonMagic.Cast c){
        return c!=null&&c.caster()==f.actor&&c.magic()==f.skill.getSkill()&&c.instance()==f.skill&&c.mode()==0;
    }
    public static LivingEntity whiteNovaAim(LivingEntity a,double range,Supplier<LivingEntity> original){
        var f=ACTIVE.get();if(f==null||f.actor!=a||!f.lane.whiteNova())return original.get();
        return range==4.5&&live(f.actor,f.foe,f.skill,f.lane,f.world)&&original.get()==f.foe?f.foe:null;
    }
    public interface WhiteClawMark {
        Frame aci$whiteClaw();
        void aci$whiteClaw(Frame frame);
        LivingEntity aci$caster();
        LivingEntity aci$target();
        long aci$until();
    }
    private static final Set<Frame> WHITE_CLAWS=Collections.newSetFromMap(new IdentityHashMap<>());
    private static boolean whiteClawVacant(Mob a,Mob t){
        if(WHITE_CLAWS.size()>=32)return false;
        var marks=ScopedWhiteDragonState.aci$marks().get(t.getUUID());
        return (marks==null||marks.isEmpty())&&WHITE_CLAWS.stream().noneMatch(f->!f.revoked&&(f.actor==a||f.foe==t));
    }
    private static boolean whiteClawTracked(WhiteClawMark mark,Frame f){
        if(mark==null||f==null||f.whiteClaw!=mark)return false;
        var nativeBucket=ScopedWhiteDragonState.aci$marks().get(f.foe.getUUID());
        return nativeBucket!=null&&nativeBucket.stream().anyMatch(x->x==mark);
    }
    public static <T extends Entity> List<T> whiteClawTargets(WhiteDragonMagic.Cast c,ServerLevel w,
            Class<T> type,Supplier<List<T>> stock){
        var f=ACTIVE.get();if(f==null||!whiteCast(f,c)||!f.lane.whiteClaw())return stock.get();
        if(w!=f.world||type!=LivingEntity.class||!authority(f)||!whiteAim(f.actor,f.foe,f.lane)
            ||!whiteClawVacant(f.actor,f.foe))return List.of();
        f.whiteCast=c;
        return stock.get().stream().filter(x->x==f.foe).toList();
    }
    public static void whiteClawMark(ServerLevel w,LivingEntity a,LivingEntity t,int ticks,Runnable stock){
        var f=ACTIVE.get();if(f==null||f.actor!=a||!f.lane.whiteClaw()){stock.run();return;}
        if(w!=f.world||t!=f.foe||ticks!=200||f.whiteCast==null||f.strikes!=1||f.whiteClaw!=null
            ||!authority(f)||!whiteClawVacant(f.actor,f.foe)||!whiteUnboosted(f.actor))return;
        if(WHITE_MARK_SCOPE.get()!=null)return;
        WHITE_MARK_SCOPE.set(f);
        try{stock.run();}finally{WHITE_MARK_SCOPE.remove();}
    }
    private static final ThreadLocal<Frame> WHITE_MARK_SCOPE=new ThreadLocal<>();
    public static boolean whiteClawAdd(List<?> bucket,Object rec,ServerLevel w,LivingEntity a,LivingEntity t,int ticks,BooleanSupplier stock){
        var f=WHITE_MARK_SCOPE.get();
        if(f==null||a!=f.actor||t!=f.foe)return stock.getAsBoolean();
        if(w!=f.world||ticks!=200||!authority(f)||!whiteClawVacant(f.actor,f.foe)
            ||bucket!=ScopedWhiteDragonState.aci$marks().get(t.getUUID())||!bucket.isEmpty()
            ||!(rec instanceof WhiteClawMark m)||m.aci$whiteClaw()!=null
            ||m.aci$caster()!=a||m.aci$target()!=t||m.aci$until()!=w.getGameTime()+200)return false;
        // Keep the attribution on the exact native mark even if admission aborts.
        m.aci$whiteClaw(f);
        if(!stock.getAsBoolean())return false;
        f.whiteClaw=m;WHITE_CLAWS.add(f);
        return true;
    }
    private static boolean whiteClawRemains(WhiteClawMark q,Frame f){
        return f!=null&&f.lane.whiteClaw()&&f.accepted&&!f.revoked&&whiteClawTracked(q,f)
            &&q.aci$caster()==f.actor&&q.aci$target()==f.foe
            &&q.aci$until()==f.born+200&&f.world.getGameTime()<q.aci$until()
            &&live(f.actor,f.foe,f.skill,f.lane,f.world,12D)&&whiteUnboosted(f.actor)
            &&!f.foe.isPassenger()&&!f.foe.isVehicle()
            &&boundedGround(f.world,f.actor.position(),2)&&boundedGround(f.world,f.foe.position(),3);
    }
    public static long whiteClawUntil(Object record,long nativeUntil){
        if(!(record instanceof WhiteClawMark q)||q.aci$whiteClaw()==null)return nativeUntil;
        return whiteClawRemains(q,q.aci$whiteClaw())?nativeUntil:Long.MIN_VALUE;
    }
    public static boolean whiteClawMotion(Object record,LivingEntity target,Vec3 motion){
        if(!(record instanceof WhiteClawMark q)||q.aci$whiteClaw()==null)return true;
        var f=q.aci$whiteClaw();
        if(target!=f.foe||!whiteClawRemains(q,f))return false;
        if(motion==null)return true; // native change notification, no motion chosen here
        var amount=motion.lengthSqr();
        return Double.isFinite(amount)&&amount<=16D&&boundedGround(f.world,target.position().add(motion),2);
    }
    public static boolean whiteClawUnownedMark(Object record){
        return !(record instanceof WhiteClawMark q)||q.aci$whiteClaw()==null;
    }
    public static <T extends Entity> List<T> whiteRoarTargets(WhiteDragonMagic.Cast c,ServerLevel w,
            Class<T> type,Supplier<List<T>> stock){
        var f=ACTIVE.get();if(f==null||!whiteCast(f,c))return stock.get();
        if(!f.lane.whiteRoar()||f.world!=w||type!=LivingEntity.class||!authority(f)||!whiteAim(f.actor,f.foe,f.lane))return List.of();
        f.whiteCast=c;
        return stock.get().stream().filter(x->x==f.foe).toList();
    }
    public static <T extends Entity> List<T> whiteRayTargets(LivingEntity caster,ServerLevel w,Class<T> type,Supplier<List<T>> stock){
        var f=ACTIVE.get();
        if(f==null||f.actor!=caster||!f.lane.whiteRay())return stock.get();
        if(f.world!=w||type!=LivingEntity.class||!live(f.actor,f.foe,f.skill,f.lane,w)
            ||!whiteOpportunity(w,f.actor,f.foe,f.lane))return new ArrayList<>();
        // Native rayTargets sorts the query, then applies mark preference and the configured cap.
        var scoped=new ArrayList<T>(1);
        for(T e:stock.get())if(e==f.foe)scoped.add(e);
        return scoped;
    }
    static boolean whiteRayLine(Frame f,Vec3 from,Vec3 to,double max){
        return boundedGround(f.world,from,2)&&boundedGround(f.world,to,2)&&from.distanceToSqr(to)<=max*max
            &&f.world.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,f.actor))
                .getType()==HitResult.Type.MISS;
    }
    public static boolean admitWhiteRay(List<?> nativeList,Object record,ServerLevel w,
            WhiteDragonMagic.Cast c,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||!whiteCast(f,c))return stock.getAsBoolean();
        if(!f.lane.whiteRay()||!authority(f)||w!=f.world||f.whiteRay!=null
            ||nativeList!=ScopedWhiteDragonState.aci$rays()||!(record instanceof WhiteRay q)
            ||q.aci$whiteRay()!=null||q.aci$cast()!=c||q.aci$level()!=w||q.aci$lanceDamage()!=60f||q.aci$cap()!=700f
            ||q.aci$targets().size()!=1||q.aci$targets().getFirst()!=f.foe||q.aci$lances().size()!=12
            ||!whiteOpportunity(w,f.actor,f.foe,f.lane))throw new ProfileChanged();
        int liveLances=0;
        for(Object o:q.aci$lances()){
            if(!(o instanceof WhiteLance lance)||lance.aci$target()!=f.foe||lance.aci$born()!=w.getGameTime()
                ||!Double.isFinite(lance.aci$vel().lengthSqr())||lance.aci$vel().lengthSqr()>1.3*1.3)
                throw new ProfileChanged();
            if(whiteRayLine(f,f.actor.getEyePosition(),lance.aci$pos(),2))liveLances++;else lance.aci$cancel();
        }
        if(liveLances==0)throw new ProfileChanged();
        q.aci$whiteRay(f);
        if(!stock.getAsBoolean()){q.aci$whiteRay(null);throw new ProfileChanged();}
        f.whiteRay=q;f.whiteCast=c;return true;
    }
    private static boolean whiteRayLive(WhiteRay q,Frame f){
        return f!=null&&f.lane.whiteRay()&&f.whiteRay==q&&f.whiteCast==q.aci$cast()&&q.aci$level()==f.world
            &&f.accepted&&PENDING.get(f.actor)==f&&authority(f)&&whiteUnboosted(f.actor)
            &&!f.foe.isPassenger()&&!f.foe.isVehicle()&&q.aci$targets().size()==1&&q.aci$targets().getFirst()==f.foe;
    }
    public static void sweepWhiteRays(List<?> queue,net.minecraft.server.MinecraftServer server){
        if(!server.isSameThread())return;
        queue.removeIf(o->o instanceof WhiteRay q&&q.aci$whiteRay()!=null&&q.aci$level().getServer()==server
            &&!whiteRayLive(q,q.aci$whiteRay()));
    }
    public static boolean whiteRayStep(Object ray,Object body,Vec3 to){
        var q=ray instanceof WhiteRay h?h:null;var f=q==null?null:q.aci$whiteRay();
        if(f==null)return true;
        if(!(body instanceof WhiteLance lance))return false;
        if(!whiteRayLive(q,f)||lance.aci$target()!=f.foe||q.aci$lances().stream().noneMatch(x->x==body)
            ||!whiteRayLine(f,lance.aci$pos(),to,1.31)){lance.aci$cancel();return false;}
        return true;
    }
    public static void whiteRayStrike(Object ray,Object body,Vec3 point,Runnable stock){
        var q=ray instanceof WhiteRay h?h:null;var f=q==null?null:q.aci$whiteRay();
        if(f==null){stock.run();return;}
        if(ACTIVE.get()!=null||!(body instanceof WhiteLance lance)||!whiteRayLive(q,f)||lance.aci$target()!=f.foe
            ||q.aci$lances().stream().noneMatch(x->x==body)||!point.equals(f.foe.getBoundingBox().getCenter())
            ||!whiteRayLine(f,lance.aci$pos(),point,4))return;
        f.whiteLance=lance;ACTIVE.set(f);
        try{stock.run();}finally{ACTIVE.remove();f.whiteLance=null;}
    }
    public static boolean whiteRayHit(WhiteDragonMagic.Cast c,LivingEntity t,float amount,net.minecraft.resources.ResourceKey<?> element,
                                      boolean reset,BooleanSupplier stock){
        var f=ACTIVE.get();
        if(f==null||!f.lane.whiteRay()||!whiteCast(f,c))return stock.getAsBoolean();
        if(f.whiteLance==null||f.whiteCast!=c||t!=f.foe||!whiteRayLive(f.whiteRay,f)||f.shadowWork||f.strikes>=12
            ||element!=TensuraDamageTypes.LIGHT_ELEMENTAL||!reset||amount!=(f.strikes<11?60f:40f))return false;
        f.strikes++;f.shadowWork=true;
        try{return stock.getAsBoolean();}finally{f.shadowWork=false;}
    }
    public static void whiteBreathPreflight(WhiteDragonMagic.Cast c,ServerLevel w){
        var f=ACTIVE.get();if(f==null||!whiteCast(f,c))return;
        if(!f.lane.whiteBreath()||!authority(f)||f.world!=w||!whiteOpportunity(w,f.actor,f.foe,f.lane))
            throw new ProfileChanged();
    }
    public static boolean admitWhiteBreath(List<?> nativeList,Object record,ServerLevel w,
            WhiteDragonMagic.Cast c,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||!whiteCast(f,c))return stock.getAsBoolean();
        if(!f.lane.whiteBreath()||!authority(f)||w!=f.world||f.whiteBreath!=null
            ||nativeList!=ScopedWhiteDragonState.aci$breaths()||!(record instanceof WhiteBreath q)
            ||q.aci$whiteBreath()!=null||q.aci$cast()!=c||q.aci$level()!=w||q.aci$start()!=w.getGameTime()
            ||q.aci$perPulse()!=20f||!whiteOpportunity(w,f.actor,f.foe,f.lane))throw new ProfileChanged();
        q.aci$whiteBreath(f);
        if(!stock.getAsBoolean()){q.aci$whiteBreath(null);throw new ProfileChanged();}
        f.whiteBreath=q;f.whiteCast=c;return true;
    }
    private static boolean whiteBreathLive(WhiteBreath q,Frame f){
        return f!=null&&f.lane.whiteBreath()&&f.whiteBreath==q&&f.whiteCast==q.aci$cast()&&q.aci$level()==f.world
            &&f.accepted&&PENDING.get(f.actor)==f&&authority(f)&&whiteUnboosted(f.actor)
            &&!f.foe.isPassenger()&&!f.foe.isVehicle()&&boundedGround(f.world,f.actor.position(),11);
    }
    public static void sweepWhiteBreaths(List<?> queue,net.minecraft.server.MinecraftServer server){
        if(!server.isSameThread())return;
        queue.removeIf(o->o instanceof WhiteBreath q&&q.aci$whiteBreath()!=null&&q.aci$level().getServer()==server
            &&!whiteBreathLive(q,q.aci$whiteBreath()));
    }
    public static <T extends Entity> List<T> whiteBreathTargets(Object record,ServerLevel w,Class<T> type,Supplier<List<T>> stock){
        var q=record instanceof WhiteBreath b?b:null;var f=q==null?null:q.aci$whiteBreath();
        if(f==null)return stock.get();
        return f.world==w&&type==LivingEntity.class&&whiteBreathLive(q,f)&&whiteAim(f.actor,f.foe,f.lane)
            ?stock.get().stream().filter(e->e==f.foe).toList():List.of();
    }
    public static boolean whiteWeakness(Object record,LivingEntity t,MobEffectInstance e,Entity source,BooleanSupplier stock){
        var q=record instanceof WhiteBreath b?b:null;var f=q==null?null:q.aci$whiteBreath();
        if(f==null)return stock.getAsBoolean();
        if(!whiteBreathLive(q,f)||!whiteAim(f.actor,f.foe,f.lane)||f.whiteLast!=f.world.getGameTime()
            ||t!=f.foe||source!=f.actor||!e.is(MobEffects.WEAKNESS)||e.getAmplifier()!=1||e.getDuration()!=60)return false;
        var incumbent=t.getEffect(MobEffects.WEAKNESS);
        if(incumbent!=null&&incumbent!=f.whiteWeakness)return false;
        boolean changed=stock.getAsBoolean();
        if(changed&&incumbent==null&&t.getEffect(MobEffects.WEAKNESS)==e)f.whiteWeakness=e;
        return changed;
    }
    public static boolean whiteHurt(WhiteDragonMagic.Cast c,LivingEntity t,float amount,net.minecraft.resources.ResourceKey<?> element,
            boolean reset,Object record,BooleanSupplier stock){
        var parent=ACTIVE.get();boolean breath=record instanceof WhiteBreath;
        var q=breath?(WhiteBreath)record:null;var f=breath?q.aci$whiteBreath():parent;
        if(f==null||!whiteCast(f,c)||!f.lane.white())return stock.getAsBoolean();
        if(!authority(f)||t!=f.foe||!whiteUnboosted(f.actor)||!whiteAim(f.actor,f.foe,f.lane)||f.shadowWork
            ||breath&&(parent!=null||!whiteBreathLive(q,f)||f.whiteLast==f.world.getGameTime())
            ||!breath&&(f.lane.whiteBreath()||f.strikes!=0)
            ||f.whiteCast!=null&&f.whiteCast!=c)return false;
        if(f.lane.whiteRoar()){
            if(reset||!(element==TensuraDamageTypes.LIGHT_ELEMENTAL&&amount==240f||element==TensuraDamageTypes.HOLY_DAMAGE&&amount==360f))return false;
        }else if(reset!=breath||element!=TensuraDamageTypes.LIGHT_ELEMENTAL||amount!=(breath?20f:f.lane.whiteClaw()?100f:240f))return false;
        f.whiteCast=c;f.whiteLast=f.world.getGameTime();f.strikes++;f.shadowWork=true;
        ACTIVE.set(f);
        try{
            boolean hit=f.lane.whiteRoar()?ScopedCompanionDragonForce.contact(f.actor,f.foe,f.skill,c,true,
                ()->ACTIVE.get()==f&&authority(f)&&f.whiteCast==c&&f.strikes==1,stock):stock.getAsBoolean();
            if(f.lane.whiteClaw()&&hit&&!t.isAlive())f.whiteClawLethal=true;
            return hit;
        }finally{f.shadowWork=false;if(parent==null)ACTIVE.remove();}
    }
    public static boolean whiteNovaPush(LivingEntity t,Vec3 v,double force){
        var f=ACTIVE.get();
        return f==null||!f.lane.whiteNova()||t==f.foe&&f.strikes==1&&force==2&&authority(f)
           &&Double.isFinite(v.lengthSqr())&&v.lengthSqr()>=.99&&v.lengthSqr()<=1.01
           &&!t.isPassenger()&&!t.isVehicle();
    }
    private static double bubbleRadius(Lane lane){return lane.abyss()?7:12;}
    private static boolean bubbleOpportunity(ServerLevel w,Mob a,Mob t,Lane lane){
        if(!lane.bubble())return true;
        if(t.isPassenger()||t.isVehicle()||!boundedGround(w,t.position(),bubbleRadius(lane))
            ||Math.abs(a.getY()-t.getY())>4)return false;
        if(lane.bubbleShot()){
            return a.distanceToSqr(t)>=16&&boundedGround(w,a.position(),30)
                &&ScopedBubbleFieldsState.aci$shots().stream().noneMatch(o->o instanceof BubbleShot shot
                    &&shot.aci$level()==w&&shot.aci$hit().caster()==a);
        }
        var stock=lane.abyss()?ScopedBubbleFieldsState.aci$abysses():ScopedBubbleFieldsState.aci$foams();
        return stock.stream().noneMatch(o->o instanceof BubbleField q&&q.aci$level()==w&&(q.aci$caster()==a
            ||q.aci$pressure()!=null&&q.aci$pressure().foe==t));
    }
    private static boolean exactBubble(Frame f,BubbleMagic.Hit h){
        return h!=null&&h.caster()==f.actor&&h.magic()==f.skill.getSkill()&&h.instance()==f.skill&&h.mode()==0&&h.scale()==1;
    }
    public static boolean launchBubbleShot(List<?> nativeList,Object rec,ServerLevel w,BubbleMagic.Hit h,BooleanSupplier stock){
        var f=ACTIVE.get();if(f==null||h.caster()!=f.actor)return stock.getAsBoolean();
        if(!f.lane.bubbleShot()||w!=f.world||!authority(f)||!exactBubble(f,h)||nativeList!=ScopedBubbleFieldsState.aci$shots()
            ||f.bubbleShots>=6||f.bubbleHit!=null&&f.bubbleHit!=h||!(rec instanceof BubbleShot shot)||shot.aci$shot()!=null
            ||shot.aci$level()!=w||shot.aci$hit()!=h||shot.aci$reach()!=28||shot.aci$damage()!=33.75f
            ||!Double.isFinite(shot.aci$speed())||shot.aci$speed()<.679||shot.aci$speed()>.921
            ||!boundedGround(w,shot.aci$position(),2)||shot.aci$position().distanceToSqr(f.actor.getEyePosition())>4
            ||shot.aci$direction().dot(f.actor.getLookAngle().normalize())<.86)throw new ProfileChanged();
        shot.aci$shot(f);
        if(!stock.getAsBoolean()){shot.aci$shot(null);throw new ProfileChanged();}
        f.bubbleHit=h;f.bubbleShots++;return true;
    }
    private static boolean bubbleShotLive(BubbleShot shot,Frame f){
        return f!=null&&f.lane.bubbleShot()&&f.accepted&&PENDING.get(f.actor)==f&&authority(f)
            &&shot.aci$level()==f.world&&shot.aci$hit()==f.bubbleHit&&exactBubble(f,f.bubbleHit)
            &&boundedGround(f.world,shot.aci$position(),2);
    }
    public static void sweepBubbleShots(List<?> queue,net.minecraft.server.MinecraftServer server){
        if(!server.isSameThread())return;
        queue.removeIf(o->o instanceof BubbleShot s&&s.aci$shot()!=null&&s.aci$level().getServer()==server&&!bubbleShotLive(s,s.aci$shot()));
    }
    public static boolean bubbleShotContact(BubbleShot shot,LivingEntity t){
        var f=shot==null?null:shot.aci$shot();
        return f==null||t==f.foe&&bubbleShotLive(shot,f);
    }
    public static boolean bubbleShotHurt(BubbleShot shot,BubbleMagic.Hit h,LivingEntity t,float damage,BooleanSupplier stock){
        var f=shot==null?null:shot.aci$shot();
        if(f==null)return stock.getAsBoolean();
        if(ACTIVE.get()!=null||!bubbleShotContact(shot,t)||f.bubbleHit!=h||damage!=33.75f||f.strikes>=6)return false;
        f.strikes++;f.shadowWork=true;ACTIVE.set(f);
        try{return stock.getAsBoolean();}finally{ACTIVE.remove();f.shadowWork=false;}
    }
    public static Vec3 bubbleGround(ServerLevel w,LivingEntity a,double ray,Supplier<Vec3> nativeAim){
        var f=ACTIVE.get();if(f==null||f.actor!=a)return nativeAim.get();
        if(!f.lane.bubble()||f.world!=w||ray!=f.lane.nativeAim()||!authority(f)||!bubbleOpportunity(w,f.actor,f.foe,f.lane))
            throw new ProfileChanged();
        var point=nativeAim.get();var target=f.foe.position();
        if(!boundedGround(w,point,bubbleRadius(f.lane))||Math.abs(point.x-target.x)>.001
            ||Math.abs(point.z-target.z)>.001||Math.abs(point.y-target.y)>4)throw new ProfileChanged();
        f.anchor=point;return point;
    }
    public static boolean admitBubble(List<?> nativeList,Object obj,ServerLevel w,BubbleMagic.Hit hit,Vec3 pos,
                                      boolean abyss,BooleanSupplier original){
        var f=ACTIVE.get();if(f==null||hit.caster()!=f.actor)return original.getAsBoolean();
        if(!f.lane.bubble()||abyss!=f.lane.abyss()||f.zone!=null||w!=f.world||!authority(f)||!exactBubble(f,hit)
            ||f.anchor==null||!f.anchor.equals(pos)||!(obj instanceof BubbleField q)||q.aci$pressure()!=null||
            q.aci$hit()!=hit||q.aci$caster()!=f.actor||q.aci$level()!=w||q.aci$until()!=w.getGameTime()+f.lane.span
            ||q.aci$radius()!=bubbleRadius(f.lane)||!q.aci$center().equals(abyss?pos.add(0,7*.45,0):pos)
            ||nativeList!=(abyss?ScopedBubbleFieldsState.aci$abysses():ScopedBubbleFieldsState.aci$foams())
            ||!bubbleOpportunity(w,f.actor,f.foe,f.lane))throw new ProfileChanged();
        q.aci$pressure(f);
        if(!original.getAsBoolean()){q.aci$pressure(null);throw new ProfileChanged();}
        f.zone=q;f.bubbleHit=hit;return true;
    }
    public static boolean bubbleLive(Frame f){
        return f!=null&&f.lane.bubble()&&currentPressure(f)&&f.zone instanceof BubbleField q
            &&q.aci$hit()==f.bubbleHit&&exactBubble(f,f.bubbleHit)&&!f.foe.isPassenger()&&!f.foe.isVehicle();
    }
    public static long bubbleUntil(Frame f,long nativeUntil){return f==null||bubbleLive(f)?nativeUntil:Long.MIN_VALUE;}
    public static void bubbleImplosion(Object obj,Runnable original){
        var f=obj instanceof BubbleField q?q.aci$pressure():null;
        if(f==null){original.run();return;}
        if(ACTIVE.get()!=null||!bubbleLive(f)||!f.lane.abyss()||f.bubbleImplode||f.zone!=obj
            ||f.world.getGameTime()<((BubbleField)obj).aci$until())return;
        // Native expiry branch removes first. Keep only the original final instant, not abort-triggered blasts.
        f.bubbleImplode=true;ACTIVE.set(f);
        try{original.run();}finally{ACTIVE.remove();}
    }
    public static Frame bubbleOwner(Object obj){return obj instanceof BubbleField q?q.aci$pressure():null;}
    public static Frame bubbleImplosionOwner(){var f=ACTIVE.get();return f!=null&&f.bubbleImplode?f:null;}
    public static <T extends Entity> List<T> bubbleTargets(Frame f,ServerLevel w,Class<T> kind,Supplier<List<T>> original){
        if(f==null)return original.get();
        return bubbleLive(f)&&f.world==w&&kind==LivingEntity.class?original.get().stream().filter(e->e==f.foe).toList():List.of();
    }
    public static boolean bubbleHurt(Frame f,BubbleMagic.Hit hit,LivingEntity target,float amount,BooleanSupplier original){
        if(f==null)return original.getAsBoolean();
        if(f.shadowWork||!bubbleLive(f)||f.bubbleHit!=hit||target!=f.foe
            ||amount!=(f.lane.abyss()?f.bubbleImplode?400:48:24)||f.strikes>=(f.lane.abyss()?7:13))return false;
        var parent=ACTIVE.get();if(parent!=null&&parent!=f)return false;
        f.shadowWork=true;f.strikes++;ACTIVE.set(f);
        try{return original.getAsBoolean();}finally{f.shadowWork=false;if(parent==null)ACTIVE.remove();}
    }
    public static boolean bubbleSlow(Frame f,LivingEntity target,Holder<MobEffect> kind,int duration,int amp){
        return f==null||bubbleLive(f)&&!f.lane.abyss()&&target==f.foe&&kind.equals(MobEffects.MOVEMENT_SLOWDOWN)
            &&duration==30&&amp==2&&!target.hasEffect(kind);
    }
    public static boolean bubbleMotion(Frame f,LivingEntity target,double x,double y,double z){
        return f==null||bubbleLive(f)&&target==f.foe&&Double.isFinite(x+y+z)&&Math.abs(x)<=3&&Math.abs(y)<=3&&Math.abs(z)<=3;
    }
    public static boolean bubbleMotionMark(Frame f,LivingEntity target){return f==null||bubbleLive(f)&&target==f.foe;}
    private static boolean shadowOpportunity(ServerLevel w,Mob a,Mob t,Lane r){
        if(!r.shadow())return true;
        if(t.isPassenger()||t.isVehicle()||t.isInWaterOrBubble()||t.isInLava())return false;
        if(r.shadowStep())return a.onGround()&&t.onGround()&&!a.isInLiquid()&&!t.isInLiquid()&&Math.abs(a.getY()-t.getY())<=1
            &&a.distanceToSqr(t)>=16&&boundedGround(w,a.position(),16)&&!ScopedShadowChantsState.aci$stepBlocked(a)
            &&!ScopedShadowChantsState.aci$ambushes().containsKey(a.getUUID())&&!ScopedShadowChantsState.aci$melds().containsKey(a.getUUID());
        if(!r.tide())return boundedGround(w,a.position(),10)&&!t.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
        return boundedGround(w,t.position(),12)&&Math.abs(a.getY()-t.getY())<=4&&ScopedShadowChantsState.aci$tides().stream()
            .noneMatch(o->o instanceof ShadowField q&&q.aci$level()==w&&(q.aci$caster()==a
                ||q.aci$pressure()!=null&&q.aci$pressure().foe==t));
    }
    public interface ShadowStepRecord {
        Frame aci$stepScope();
        void aci$stepScope(Frame f);
        long aci$stepUntil();
        long aci$stepUsedAt();
        float aci$stepMultiplier();
        boolean aci$stepMelee();
    }
    private static boolean safeShadowLanding(ServerLevel w,Mob a,Mob t,Vec3 point){
        if(point==null||!boundedGround(w,point,3)||point.distanceToSqr(a.position())<6.25||point.distanceToSqr(a.position())>196
            ||Math.abs(point.y-a.getY())>1.05||Math.abs(point.y-t.getY())>1.05||point.distanceToSqr(t.position())>6.25)return false;
        var box=a.getBoundingBox().move(point.subtract(a.position()));
        var support=net.minecraft.core.BlockPos.containing(point.x,point.y-.05,point.z);
        return w.getWorldBorder().isWithinBounds(box)&&w.noCollision(a,box)&&!w.containsAnyLiquid(box)
            &&w.getBlockState(support).isFaceSturdy(w,support,net.minecraft.core.Direction.UP)
            &&!box.inflate(.08).intersects(t.getBoundingBox())
            &&w.getEntities(a,box.inflate(.1),e->e.isAlive()&&e.isPickable()).isEmpty()
            &&DirectVoiceCannon.loaded(w,a.getEyePosition(),point.add(0,a.getEyeHeight(),0))
            &&DirectVoiceCannon.clear(w,a,a.getEyePosition(),point.add(0,a.getEyeHeight(),0));
    }
    private static Vec3 shadowStepAim(ServerLevel w,Mob a,Mob t){
        if(!boundedGround(w,a.position(),26)||!boundedGround(w,t.position(),5)||ScopedShadowChantsState.aci$stepBlocked(a)
            ||ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,24,1.5,true,true,true)!=t
            ||WoodMagic.aimTarget(a,24)!=t)return null;
        var spot=ScopedShadowChantsState.aci$stepSpot(w,a,t);
        return safeShadowLanding(w,a,t,spot)?spot:null;
    }
    public static Vec3 stepNativeSpot(ServerLevel w,LivingEntity actor,LivingEntity target,Supplier<Vec3> stock){
        var f=ACTIVE.get();if(f==null||actor!=f.actor)return stock.get();
        if(!f.lane.shadowStep()||f.shadowStepEntered||!authority(f)||w!=f.world||target!=f.foe
            ||f.shadowStepOrigin==null||!actor.position().equals(f.shadowStepOrigin))throw new ProfileChanged();
        var spot=stock.get();
        if(spot==null||!spot.equals(f.shadowStepSpot)||!safeShadowLanding(w,f.actor,f.foe,spot))throw new ProfileChanged();
        f.shadowStepEntered=true;return spot;
    }
    public static void shadowStepTeleport(LivingEntity actor,Vec3 point,float yaw,float pitch,Runnable stock){
        var f=ACTIVE.get();if(f==null||actor!=f.actor){stock.run();return;}
        if(!f.lane.shadowStep()||!f.shadowStepEntered||f.shadowStepped||!authority(f)||point==null
            ||!point.equals(f.shadowStepSpot)||!Float.isFinite(yaw)||!Float.isFinite(pitch)||!actor.position().equals(f.shadowStepOrigin)
            ||!safeShadowLanding(f.world,f.actor,f.foe,point))throw new ProfileChanged();
        stock.run();
        f.shadowStepped=actor.level()==f.world&&actor.position().distanceToSqr(point)<1.e-6;
    }
    public static Object admitShadowAmbush(Map<Object,Object> map,Object id,Object raw,ServerLevel w,LivingEntity a,LivingEntity t,Supplier<Object> stock){
        var f=ACTIVE.get();
        if(f==null||a!=f.actor)return stock.get();
        if(!f.lane.shadowStep()||!f.shadowStepped||!authority(f)||w!=f.world||t!=f.foe||!a.getUUID().equals(id)
            ||map!=(Object)ScopedShadowChantsState.aci$ambushes()||map.containsKey(id)||!(raw instanceof ShadowStepRecord b)
            ||b.aci$stepScope()!=null||b.aci$stepUntil()!=f.born+40||b.aci$stepUsedAt()!=-1||b.aci$stepMultiplier()!=1.4f
            ||!b.aci$stepMelee())return null;
        var result=stock.get();if(map.get(id)!=b)return result;
        b.aci$stepScope(f);f.shadowAmbush=b;return result;
    }
    public static float shadowAmbush(LivingEntity target,DamageSource src,float amount,Supplier<Float> stock){
        var attacker=src.getEntity();if(!(attacker instanceof Mob a))return stock.get();
        var raw=ScopedShadowChantsState.aci$ambushes().get(a.getUUID());
        if(!(raw instanceof ShadowStepRecord b)||b.aci$stepScope()==null)return stock.get();
        var f=b.aci$stepScope();
        if(f.actor!=a||f.shadowAmbush!=b||!f.accepted||PENDING.get(a)!=f||!authority(f)||f.world.getGameTime()>b.aci$stepUntil()){
            ScopedShadowChantsState.aci$ambushes().remove(a.getUUID(),b);return amount;
        }
        if(f.shadowAmbushed||target!=f.foe||src.getDirectEntity()!=a||!src.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK)
            ||!Float.isFinite(amount)||amount<=0||amount>128||!boundedGround(f.world,target.position(),2))return amount;
        f.shadowAmbushed=true;
        try{return stock.get();}
        finally{ScopedShadowChantsState.aci$ambushes().remove(a.getUUID(),b);}
    }
    private static boolean exactShadow(Frame f,ShadowMagic.Hit hit){
        return hit!=null&&hit.caster()==f.actor&&hit.magic()==f.skill.getSkill()
            &&hit.instance()==f.skill&&hit.mode()==0&&hit.scale()==1;
    }
    public static void shadowSpikes(ServerLevel w,ShadowMagic.Hit hit,Runnable nativeBurst){
        var f=ACTIVE.get();
        if(f==null){nativeBurst.run();return;}
        if(hit.caster()!=f.actor){
            var previous=f.shadowHit;f.shadowHit=null;
            try{nativeBurst.run();}finally{f.shadowHit=previous;}
            return;
        }
        if(!f.lane.shadow()||f.lane.shadowStep()||f.lane.tide()||f.shadowHit!=null||w!=f.world||!exactShadow(f,hit)
            ||!authority(f)||!shadowOpportunity(w,f.actor,f.foe,f.lane))return;
        f.shadowHit=hit;
        nativeBurst.run();
    }
    public static Vec3 tideAim(ServerLevel w,LivingEntity actor,double range,Supplier<Vec3> original){
        var f=ACTIVE.get();
        if(f==null||f.actor!=actor)return original.get();
        if(!f.lane.tide()||w!=f.world||range!=32||!authority(f)||!shadowOpportunity(w,f.actor,f.foe,f.lane))
            throw new ProfileChanged();
        var pos=original.get();var t=f.foe.position();
        if(!boundedGround(w,pos,12)||Math.abs(pos.x-t.x)>.001||Math.abs(pos.z-t.z)>.001||Math.abs(pos.y-t.y)>4)
            throw new ProfileChanged();
        f.anchor=pos;return pos;
    }
    public static boolean admitTide(List<?> queue,Object rec,ServerLevel w,ShadowMagic.Hit hit,Vec3 position,BooleanSupplier original){
        var f=ACTIVE.get();
        if(f==null||hit.caster()!=f.actor)return original.getAsBoolean();
        if(!f.lane.tide()||f.zone!=null||w!=f.world||!exactShadow(f,hit)||!authority(f)||f.anchor==null||!f.anchor.equals(position)
             ||queue!=ScopedShadowChantsState.aci$tides()||!(rec instanceof ShadowField zone)||zone.aci$pressure()!=null
             ||zone.aci$hit()!=hit||zone.aci$level()!=w||zone.aci$caster()!=f.actor||!position.equals(zone.aci$center())
             ||zone.aci$radius()!=12||zone.aci$until()!=w.getGameTime()+200||!shadowOpportunity(w,f.actor,f.foe,f.lane))
            throw new ProfileChanged();
        zone.aci$pressure(f);
        if(!original.getAsBoolean()){zone.aci$pressure(null);throw new ProfileChanged();}
        f.zone=zone;f.shadowHit=hit;
        return true;
    }
    public static boolean tideLive(Frame f){
        return f!=null&&f.lane.tide()&&currentPressure(f)&&f.zone instanceof ShadowField z&&z.aci$hit()==f.shadowHit
            &&exactShadow(f,f.shadowHit)&&!f.foe.isPassenger()&&!f.foe.isVehicle()&&!f.foe.isInWaterOrBubble()&&!f.foe.isInLava();
    }
    public static long tideUntil(Frame f,long original){return f==null||tideLive(f)?original:Long.MIN_VALUE;}
    public static <T extends Entity> List<T> shadowTargets(Frame tide,ServerLevel w,Class<T> type,boolean delayed,Supplier<List<T>> nativeScan){
        var f=delayed?tide:ACTIVE.get();
        if(f==null||!delayed&&(!f.lane.shadow()||f.lane.tide()||f.shadowHit==null))return nativeScan.get();
        return w==f.world&&type==LivingEntity.class&&(delayed?tideLive(f):authority(f))
            ?nativeScan.get().stream().filter(e->e==f.foe).toList():List.of();
    }
    public static boolean shadowHarm(Frame tide,ShadowMagic.Hit hit,LivingEntity target,float amount,BooleanSupplier nativeHurt){
        var f=tide==null?ACTIVE.get():tide;
        if(f==null||f.shadowHit!=hit)return nativeHurt.getAsBoolean();
        boolean delayed=f.lane.tide();
        if(f.shadowWork||target!=f.foe||!exactShadow(f,hit)||!(delayed?tideLive(f):authority(f))
            ||(delayed?amount!=32&&amount!=48:amount!=40.5f)||f.strikes>=(delayed?20:1))return false;
        if(delayed&&ACTIVE.get()!=null)return false;
        f.strikes++;f.shadowWork=true;
        if(delayed)ACTIVE.set(f);
        try{return nativeHurt.getAsBoolean();}
        finally{if(delayed)ACTIVE.remove();f.shadowWork=false;}
    }
    public static boolean shadowStatus(Frame tide,LivingEntity target,Holder<MobEffect> identity,int ticks,int amp,LivingEntity caster){
        var f=tide==null?ACTIVE.get():tide;
        if(f==null||f.actor!=caster)return true;
        if(f.shadowHit==null||target!=f.foe||target.hasEffect(identity))return false;
        if(f.lane.tide())return tideLive(f)&&(identity.equals(MobEffects.MOVEMENT_SLOWDOWN)&&ticks==30&&amp==2
            ||identity.equals(MobEffects.BLINDNESS)&&ticks==40&&amp==0);
        return f.lane.shadow()&&authority(f)&&f.strikes==1&&identity.equals(MobEffects.MOVEMENT_SLOWDOWN)&&ticks==40&&amp==0;
    }
    public static boolean shadowTideMotion(Frame f,LivingEntity target,double x,double y,double z){
        return f==null||target==f.foe&&tideLive(f)&&Double.isFinite(x+y+z)&&Math.abs(x)<=3&&Math.abs(y)<=3&&Math.abs(z)<=3;
    }
    public static boolean shadowTideMark(Frame f,LivingEntity target){return f==null||target==f.foe&&tideLive(f);}
    static RuntimeException refuseCrushing(){return new ProfileChanged();}
    static Frame crushingFrame(LivingEntity a){
        var f=ACTIVE.get();return f!=null&&f.actor==a&&f.lane.crushing()?f:null;
    }
    static boolean crushingCommit(Frame f,DamageSource src){
        return crushingFrame(f.actor)==f&&f.crushingDomain==null&&authority(f)&&source(f,src)&&
            gravityOpportunity(f.world,f.actor,f.foe,f.lane);
    }
    static boolean crushingLive(Frame f){
        return f.accepted&&PENDING.get(f.actor)==f&&authority(f)&&!f.foe.isInLiquid()
            &&!f.foe.isPassenger()&&!f.foe.isVehicle()&&boundedGround(f.world,f.actor.position(),13)
            &&boundedGround(f.world,f.foe.position(),3);
    }
    private static boolean gravityOpportunity(ServerLevel w,Mob a,Mob target,Lane r){
        if(!r.gravity())return true;
        if(target.isPassenger()||target.isVehicle()||target.isInWaterOrBubble()||target.isInLava())return false;
        if(r.crushing()){
            return a.onGround()&&target.onGround()&&target.distanceToSqr(a)<=100&&boundedGround(w,a.position(),13)
                &&!target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&ScopedCrushingGravity.vacant(a,target);
        }
        if(r.graviton()){
            if(a.distanceToSqr(target)<16||!boundedGround(w,a.position(),32))return false;
            return ScopedGravityChantsBulletState.aci$bullets().stream().noneMatch(
                rec->rec instanceof GravityProjectile p&&p.aci$level()==w&&p.aci$caster()==a);
        }
        if(r.weightless()){
            if(target.hasEffect(MobEffects.WEAKNESS)||Math.abs(a.getY()-target.getY())>3||!boundedGround(w,target.position(),10))return false;
            return ScopedGravityChantsBulletState.aci$zones().stream().noneMatch(
                rec->rec instanceof GravityField q&&q.aci$level()==w&&(q.aci$caster()==a
                    ||q.aci$pressure()!=null&&q.aci$pressure().foe==target));
        }
        if(r.press()){
            return !target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&boundedGround(w,target.position(),3);
        }
        var center=a.position().add(0,a.getBbHeight()*.55,0);
        return boundedGround(w,center,6)&&target.getBoundingBox().getCenter().distanceTo(center)<=6+target.getBbWidth()*.5;
    }
    public static Vec3 gravityZoneAim(ServerLevel w,LivingEntity a,double ray,Supplier<Vec3> original){
        var f=ACTIVE.get();
        if(f==null||a!=f.actor)return original.get();
        if(!f.lane.weightless()||w!=f.world||!authority(f)||ray!=24||MiscSpellTargets.aimedEnemy(a,ray)!=f.foe
            ||!gravityOpportunity(w,f.actor,f.foe,f.lane))throw new ProfileChanged();
        var position=original.get();var expected=f.foe.position();
        if(!boundedGround(w,position,10)||Math.abs(position.x-expected.x)>.001||Math.abs(position.z-expected.z)>.001
            ||Math.abs(position.y-expected.y)>3)throw new ProfileChanged();
        f.anchor=position;return position;
    }
    public static boolean admitGravityZone(List<?> queue,Object record,ServerLevel w,LivingEntity actor,Vec3 at,BooleanSupplier original){
        var f=ACTIVE.get();
        if(f==null||actor!=f.actor)return original.getAsBoolean();
        if(!f.lane.weightless()||w!=f.world||!authority(f)||f.zone!=null||f.anchor==null||!f.anchor.equals(at)
            ||queue!=ScopedGravityChantsBulletState.aci$zones()||!(record instanceof GravityField q)
            ||q.aci$pressure()!=null||q.aci$level()!=w||q.aci$caster()!=actor||!at.equals(q.aci$center())
            ||q.aci$until()!=w.getGameTime()+160||q.aci$radius()!=8||!gravityOpportunity(w,f.actor,f.foe,f.lane))
            throw new ProfileChanged();
        q.aci$pressure(f);
        if(!original.getAsBoolean()){q.aci$pressure(null);throw new ProfileChanged();}
        f.zone=q;return true;
    }
    public static boolean gravityZoneLive(Frame f){
        return f!=null&&f.lane.weightless()&&currentPressure(f)&&!f.foe.isPassenger()&&!f.foe.isVehicle()
            &&!f.foe.isInWaterOrBubble()&&!f.foe.isInLava()
            &&boundedGround(f.world,f.foe.position(),3)&&f.foe.position().distanceToSqr(f.zone.aci$center())<=100;
    }
    public static long gravityZoneExpiry(Frame f,long original){return f==null||gravityZoneLive(f)?original:Long.MIN_VALUE;}
    public static <T extends Entity> List<T> gravityZoneTargets(Frame f,ServerLevel w,Class<T> type,Supplier<List<T>> original){
        if(f==null)return original.get();
        return f.world==w&&type==LivingEntity.class&&gravityZoneLive(f)?original.get().stream().filter(e->e==f.foe).toList():List.of();
    }
    public static boolean gravityZoneOwn(Frame f,LivingEntity t){
        return f==null||f.foe==t&&gravityZoneLive(f);
    }
    public static boolean gravityZoneWeakness(Frame f,LivingEntity t,Holder<MobEffect> e,int duration,int amp){
        return f==null||gravityZoneOwn(f,t)&&e.equals(MobEffects.WEAKNESS)&&amp==0&&duration==40&&!t.hasEffect(e);
    }
    public static boolean gravityZoneMotion(Frame f,LivingEntity t,double x,double y,double z){
        return f==null||gravityZoneOwn(f,t)&&Double.isFinite(x+y+z)&&Math.abs(x)<=3&&Math.abs(z)<=3&&y>=-.15&&y<=.22;
    }
    public static boolean gravityZoneStop(Frame f,net.minecraft.world.entity.ai.navigation.PathNavigation n){
        return f==null||gravityZoneLive(f)&&n==f.foe.getNavigation();
    }
    public static boolean launchGraviton(List<?> queue,Object record,ServerLevel w,LivingEntity actor,
                                         DamageSource damage,float amount,BooleanSupplier original){
        var f=ACTIVE.get();
        if(f==null||f.actor!=actor)return original.getAsBoolean();
        if(!f.lane.graviton()||w!=f.world||!authority(f)||!source(f,damage)||amount!=75.94f||f.graviton!=null
            ||queue!=ScopedGravityChantsBulletState.aci$bullets()||!(record instanceof GravityProjectile p)
            ||p.aci$graviton()!=null||p.aci$level()!=w||p.aci$caster()!=actor||p.aci$source()!=damage||p.aci$rock()
            ||p.aci$speed()!=.6||p.aci$reach()!=28||p.aci$damage()!=amount||!gravityOpportunity(w,f.actor,f.foe,f.lane))
            throw new ProfileChanged();
        var look=actor.getLookAngle().normalize();var from=actor.getEyePosition().add(look.scale(.9)).add(0,-.2,0);
        if(!p.aci$position().equals(from)||!p.aci$direction().equals(look)
            ||f.foe.getBoundingBox().inflate(.45).clip(from,from.add(look.scale(28))).isEmpty()
            ||!boundedGround(w,from,30))throw new ProfileChanged();
        p.aci$graviton(f);
        if(!original.getAsBoolean()){p.aci$graviton(null);throw new ProfileChanged();}
        f.graviton=p;return true;
    }
    private static boolean activeGraviton(GravityProjectile p,Frame f){
        return p==f.graviton&&f.accepted&&p.aci$level()==f.world&&p.aci$caster()==f.actor
            &&source(f,p.aci$source())&&!p.aci$rock()&&p.aci$speed()==.6&&p.aci$reach()==28
            &&PENDING.get(f.actor)==f&&authority(f)&&boundedGround(f.world,p.aci$position(),5);
    }
    public static void sweepGravitons(List<?> queue,net.minecraft.server.MinecraftServer server){
        if(!server.isSameThread())return;
        queue.removeIf(o->o instanceof GravityProjectile p&&p.aci$graviton()!=null
            &&p.aci$level().getServer()==server&&!activeGraviton(p,p.aci$graviton()));
    }
    public static void travelGravity(Object record,Vec3 center,LivingEntity hit,boolean blast,Runnable nativeCall){
        if(!(record instanceof GravityProjectile p)||p.aci$graviton()==null){nativeCall.run();return;}
        var f=p.aci$graviton();
        if(ACTIVE.get()!=null||!activeGraviton(p,f)||blast&&(hit!=null&&hit!=f.foe
             ||!boundedGround(f.world,center,3.5)))return;
        ACTIVE.set(f);f.gravityWork=true;f.gravityMoved=false;f.blastPoint=blast?center:null;
        try{nativeCall.run();}finally{f.gravityWork=false;f.blastPoint=null;ACTIVE.remove();}
    }
    public static List<LivingEntity> gravitonBlast(ServerLevel w,LivingEntity a,Vec3 origin,double radius,float amount,
           DamageSource damage,double knockback,Predicate<LivingEntity> wanted,Function<Predicate<LivingEntity>,List<LivingEntity>> original){
        var f=ACTIVE.get();
        if(f==null||!f.lane.graviton()||a!=f.actor)return original.apply(wanted);
        if(!f.gravityWork||!authority(f)||w!=f.world||radius!=3.5||amount!=75.94f||knockback!=.4
            ||!source(f,damage)||!origin.equals(f.blastPoint))return List.of();
        return original.apply(t->t==f.foe&&authority(f)&&(wanted==null||wanted.test(t)));
    }
    public static boolean gravitonPush(LivingEntity t,Vec3 p,double k,DamageSource damage){
        var f=ACTIVE.get();
        return f==null||!f.lane.graviton()||!f.gravityWork||!source(f,damage)
            ||t==f.foe&&authority(f)&&p.equals(f.blastPoint)&&k==.4;
    }
    public static boolean gravitonHurt(LivingEntity t,DamageSource d,float amount,BooleanSupplier nativeHurt){
        var f=ACTIVE.get();
        return f==null||!f.lane.graviton()||!f.gravityWork||!source(f,d)
            ?nativeHurt.getAsBoolean():gravityHit(t,d,amount,nativeHurt);
    }
    public static void gravityWork(ServerLevel w,LivingEntity a,LivingEntity exactTarget,DamageSource cause,
                                   float nominal,boolean press,Runnable original){
        var f=ACTIVE.get();
        if(f==null){original.run();return;}
        if(f.actor!=a){
            boolean previous=f.gravityWork;f.gravityWork=false;
            try{original.run();}finally{f.gravityWork=previous;}
            return;
        }
        if(!f.lane.gravity()||f.lane.graviton()||f.lane.weightless()||press!=f.lane.press()||f.gravityWork||w!=f.world||!authority(f)||!source(f,cause)
            ||press&&exactTarget!=f.foe||nominal!=(press?59.06f:25.31f)||!gravityOpportunity(w,f.actor,f.foe,f.lane))return;
        f.gravityWork=true;try{original.run();}finally{f.gravityWork=false;}
    }
    public static <T extends Entity> List<T> gravityTargets(ServerLevel w,Class<T> type,boolean projectile,Supplier<List<T>> nativeList){
        var f=ACTIVE.get();
        if(f==null||!f.gravityWork)return nativeList.get();
        if(projectile||w!=f.world||!authority(f)||type!=LivingEntity.class)return List.of();
        return nativeList.get().stream().filter(e->e==f.foe).toList();
    }
    public static boolean gravityHit(LivingEntity t,DamageSource cause,float amount,BooleanSupplier nativeHurt){
        var f=ACTIVE.get();
        if(f==null||!f.gravityWork)return nativeHurt.getAsBoolean();
        if(t!=f.foe||!authority(f)||!source(f,cause)||f.strikes!=0||!Float.isFinite(amount)
            ||amount<=0||amount>(f.lane.graviton()?75.94f:f.lane.press()?120:25.31f))return false;
        f.strikes++;
        return nativeHurt.getAsBoolean();
    }
    public static boolean gravitySplit(Entity victim,DamageSource first,DamageSource second,BooleanSupplier stock){
        var f=ACTIVE.get();
        if(f==null||!f.gravityWork&&!f.shadowWork||!source(f,first)||!source(f,second))return stock.getAsBoolean();
        if(victim!=f.foe||!authority(f)||f.firstGravity!=null)return false;
        f.firstGravity=first;f.secondGravity=second;
        try{return stock.getAsBoolean();}finally{f.firstGravity=null;f.secondGravity=null;}
    }
    public static boolean gravitySplitNext(Entity victim,DamageSource first,DamageSource second){
        var f=ACTIVE.get();
        return f==null||!f.gravityWork&&!f.shadowWork||f.firstGravity!=first||f.secondGravity!=second||victim==f.foe&&authority(f);
    }
    public static boolean gravityStatus(LivingEntity t,Holder<MobEffect> kind,int duration,int amp){
        var f=ACTIVE.get();
        return f==null||!f.gravityWork||t==f.foe&&authority(f)&&f.strikes==1&&f.lane.press()
            &&kind.equals(MobEffects.MOVEMENT_SLOWDOWN)&&duration==60&&amp==2&&!t.hasEffect(kind);
    }
    public static boolean gravityMove(LivingEntity t,double x,double y,double z){
        var f=ACTIVE.get();
        if(f==null||!f.gravityWork)return true;
        if(t!=f.foe||!authority(f)||(!f.lane.graviton()&&f.strikes!=1)||f.gravityMoved||!Double.isFinite(x+y+z)
            ||Math.abs(x)>4||Math.abs(y)>4||Math.abs(z)>4)return false;
        f.gravityMoved=true;
        return true;
    }
    public static boolean gravityMarked(LivingEntity t){
        var f=ACTIVE.get();return f==null||!f.gravityWork||t==f.foe&&f.gravityMoved&&authority(f);
    }
    public static LivingEntity lineAim(LivingEntity actor,double ray,Supplier<LivingEntity> original){
        var f=ACTIVE.get();
        if(f==null||f.actor!=actor)return original.get();
        if(!f.lane.line()||ray!=40||!authority(f))throw new ProfileChanged();
        var actual=original.get();
        if(actual!=f.foe)throw new ProfileChanged();
        return actual;
    }
    public static void castLine(ServerLevel w,LivingEntity actor,Vec3 from,Vec3 to,double width,boolean pierce,
                                DamageSource d,float damage,Runnable original){
        var f=ACTIVE.get();
        if(f==null||f.actor!=actor){original.run();return;}
        int mode=f.lane.mode();
        if(!f.lane.line()||!authority(f)||w!=f.world||f.firingLine||!source(f,d)
            ||f.lines>=(mode==1?6:1)||width!=(mode==1?.35:.8)||pierce!=(mode==0)||damage!=(mode==1?60:220)
            ||!from.equals(actor.getEyePosition().add(actor.getLookAngle().scale(.6)).add(0,-.2,0))
            ||!boundedGround(w,from,2)||!boundedGround(w,to,2)||!loaded(w,from,(mode==1?42:30))
            ||to.distanceToSqr(from)>1764||mode==0&&!to.equals(f.foe.getBoundingBox().getCenter()))return;
        f.lines++;f.firingLine=true;
        try{original.run();}finally{f.firingLine=false;}
    }
    public static void lineStrike(LivingEntity victim,DamageSource source,float amount,Runnable original){
        var f=ACTIVE.get();
        if(f==null){original.run();return;}
        // Keep native candidate ordering / one-hit behavior; do not use a bystander to retarget a ray.
        if(f.lane.line()&&f.firingLine&&victim==f.foe&&authority(f)&&source(f,source)&&amount==(f.lane.mode()==1?60:220))
            strike(victim,original);
    }
    private static boolean source(Frame f,DamageSource d){
        return d!=null&&d.getEntity()==f.actor&&d instanceof TensuraDamageSource source
            &&source.tensura$getAbilityInstance()==f.skill&&source.tensura$getAbilityMode()==f.lane.mode();
    }
    private static boolean flightLive(Frame f){
        return f!=null&&f.accepted&&f.lane.seekers()>0&&PENDING.get(f.actor)==f&&authority(f)
            &&loaded(f.world,f.actor.position(),40)&&loaded(f.world,f.foe.position(),4);
    }
    private static boolean spec(Frame f,GrimoireSeekers.Spec n){
        if(n==null)return false;
        return switch(f.lane.type){
            case "AncientDeathRancor" -> n.speed()==.55&&n.turn()==.1&&n.damage()==280&&n.hitRadius()==.4&&n.life()==200&&n.style()==0&&n.passBlocks();
            case "HomingSoulmass" -> n.speed()==.8&&n.turn()==.25&&n.damage()==150&&n.hitRadius()==.3&&n.life()==100&&n.style()==2&&!n.passBlocks();
            case "StarsOfRuin" -> n.speed()==1.3&&n.turn()==.22&&n.damage()==110&&n.hitRadius()==.3&&n.life()==80&&n.style()==1&&!n.passBlocks();
            default -> false;
        };
    }
    public static boolean launchSeeker(ServerLevel w,LivingEntity a,DamageSource d,GrimoireSeekers.Spec n,Vec3 pos,
        LivingEntity target,int delay,Object record,BooleanSupplier original){
        var x=ACTIVE.get();boolean fromOrbit=false;
        if(x==null||x.actor!=a){x=ACI_FLIGHT.get();fromOrbit=x!=null&&x.actor==a;}
        if(x==null||x.actor!=a)return original.getAsBoolean();
        boolean expectedDelay=switch(x.lane.type){
            case "AncientDeathRancor"->delay==20+x.launched*2;
            case "StarsOfRuin"->delay==x.launched*3;
            case "HomingSoulmass"->delay==0;
            default ->false;
        };
        if(fromOrbit!=x.lane.orbit()||x.launched>=x.lane.seekers()||w!=x.world||target!=x.foe
            ||!source(x,d)||!expectedDelay||!spec(x,n)||x.spec!=null&&x.spec!=n
            ||!(record instanceof FlightRecord r)||r.aci$flight()!=null
            ||(fromOrbit?!flightLive(x):!authority(x))||!loaded(w,pos,3)||pos.distanceToSqr(a.position())>18){
            if(fromOrbit)return false;
            throw new ProfileChanged();
        }
        r.aci$flight(x);if(!original.getAsBoolean()){r.aci$flight(null);if(fromOrbit)return false;throw new ProfileChanged();}
        x.spec=n;x.launched++;return true;
    }
    public static Object startOrbit(ServerLevel w,LivingEntity a,DamageSource d,GrimoireSeekers.Spec n,double range,
        int rate,int count,int hover,Map<?,?> nativeMap,Object key,Object record,Supplier<Object> original){
        var x=ACTIVE.get();if(x==null||x.actor!=a)return original.get();
        if(!x.lane.orbit()||x.orbit||!authority(x)||w!=x.world||!source(x,d)||!spec(x,n)||range!=14||rate!=12||count!=5||hover!=600
            ||!(record instanceof FlightRecord r)||r.aci$flight()!=null||nativeMap!=GrimoireSeekerState.aci$orbits()
            ||!a.getUUID().equals(key)||nativeMap.containsKey(key))throw new ProfileChanged();
        r.aci$flight(x);var result=original.get();
        if(nativeMap.get(key)!=record)throw new ProfileChanged();
        x.spec=n;x.orbit=true;return result;
    }
    public static Frame owned(Object o){return o instanceof FlightRecord r?r.aci$flight():null;}
    public static long orbitUntil(Frame x,long time){return x==null||flightLive(x)?time:Long.MIN_VALUE;}
    public static LivingEntity orbitTarget(Frame x,Supplier<LivingEntity> original){
        if(x==null)return original.get();
        if(!flightLive(x))return null;
        var nativeTarget=original.get();return nativeTarget==x.foe?nativeTarget:null;
    }
    public static void orbitLaunch(Frame x,Runnable original){
        if(x==null){original.run();return;}
        if(!flightLive(x)||ACI_FLIGHT.get()!=null)return;
        ACI_FLIGHT.set(x);try{original.run();}finally{ACI_FLIGHT.remove();}
    }
    public static boolean seekerTick(Object record,Vec3 pos,BooleanSupplier original){
        var x=owned(record);
        if(x==null)return original.getAsBoolean();
        if(!flightLive(x)||ACI_FLIGHT.get()!=null||!loaded(x.world,pos,4)||pos.distanceToSqr(x.actor.position())>2304)return false;
        ACI_FLIGHT.set(x);try{return original.getAsBoolean();}finally{ACI_FLIGHT.remove();}
    }
    public static LivingEntity seekerRetarget(Supplier<LivingEntity> original){return ACI_FLIGHT.get()==null?original.get():null;}
    public static void seekerHit(LivingEntity t,DamageSource d,float damage,Runnable original){
        var x=ACI_FLIGHT.get();
        if(x==null||t==x.foe&&flightLive(x)&&source(x,d)&&x.spec!=null&&x.spec.damage()==damage)original.run();
    }
    static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        if(!FIRE_CHARGES.isEmpty())cancelCharges(q->q.world.getServer()==e.getServer()
            &&(q.world.getGameTime()-q.born>q.lane.windup+3||!live(q.actor,q.foe,q.skill,q.lane,q.world)));
        ScopedGoldDevil.post(e.getServer());
        soulCredits(e.getServer());sonicSweep(e.getServer());swarmSweep(e.getServer());if(SKY_DRILL_USED)ScopedSkyDrill.tick(e.getServer());
        if(DARK_CRASH_USED)ScopedShadowDragonCrash.tick(e.getServer());
        WHITE_CLAWS.removeIf(f->{
            if(f.world.getServer()!=e.getServer()||whiteClawRemains(f.whiteClaw,f))return false;
            f.revoked=true;return true;
        });
        // Values capture their caster. Bound the lease even when the provider silently drops its scheduled work.
        for(var a:new ArrayList<>(PENDING.keySet()))if(a!=null&&a.level().getServer()==e.getServer())busy(a);
    }
}
