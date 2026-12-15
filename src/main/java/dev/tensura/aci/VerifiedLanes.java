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
        return switch(id(i)){
            case "tensura:fire_bolt","tensura:water_cutter","tensura:acid_shell","tensura:wind_blade","tensura:wind_cutter" -> projectile(a,i,0);
            case "tensura:flame_breath" -> flame(a,i,0);
            case "tensura:water_blade" -> blade(a,i,0);
            case "tensura:strength" -> strength(a,i,0);
            case "tensura:wind_transform", "tensura:water_transform","tensura:earth_transform","tensura:space_transform" -> spiritPulse(a,i);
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
            case "tensura:chef" -> chefCaster(a,i);
            case "tensura:oppressor" -> oppressorCaster(a,i) || displacementCaster(a,i);
            case "tensura:guardian" -> wallCaster(a,i);
            case "tensura:invisible" -> approachInvisibility(a,i);
            case "trnightmare:demonic_power" -> DemonicPower.ready(a,i);
            case "tensura:healthcare", "tensura:lighten", "tensura:wind_protection" -> wildSupport(a,i);
            case "tensura:protection", "tensura:strength_aspectual", "tensura:agility", "tensura:reinforcement" -> enhancement(a,i,0);
            case "foxablazeultimate:uriel" -> stagedFoxCleanse(a,i);
            case "trnightmare:uriel_lord_of_oath" -> stagedUrielBarrier(a,i);
            case "trnightmare:asmodeus" -> asmodeus(a,i,3);
            case "foxablazeultimate:fortuna" -> fortuna(a,i,3);
            case "tensura:reinforced_barrier" -> combatArt(a,i) || wardCaster(a,i);
            case "tensura:diamond_path", "tensura:magic_aura",
                 "tensura:sacred_haki", "tensura:demon_lord_haki" -> combatArt(a,i);
            case "foxablazeultimate:velgrynd" -> excitation(a,i);
            default -> SchoolWards.candidate(a,i);
        };
    }
    static boolean allows(Mob a,ManasSkillInstance i,AciApi.Adapter mode){
        return switch(mode.role()){
            case DAMAGE -> (mode == OppressorPress.BLEVE && oppressorCaster(a,i))
                || (mode == SpiritPulse.INPUT && spiritPulse(a,i)
                    || mode.projectile()&&(projectile(a,i,mode.mode())||mode.pressed()&&blade(a,i,mode.mode())))
                || (FlameBreathChannel.tracked(mode)&&flame(a,i,mode.mode()));
            case HEAL -> (spiritHealer(a,i) && mode.mode()==0 && AdvancedAdapters.get(i).contains(mode))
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
    static boolean projectile(Mob a,ManasSkillInstance i,int mode){
        if (isWindProjectile(i)) return mode == 0 && windProjectile(a, i);
        var expected=PROJECTILES.get(id(i));var type=a.getClass().getName();
        if (mode==0&&Settings.skeletonProjectiles
            &&a.getClass()==net.minecraft.world.entity.monster.Skeleton.class
            &&(id(i).equals("tensura:fire_bolt")||id(i).equals("tensura:water_cutter"))
            &&expected!=null&&expected.equals(i.getSkill().getClass().getName())
            &&i.getModes()==1&&Combat.owner(a)==null&&Settings.verifiedDefaults
            &&!i.isMastered(a)&&!StockCastOwnership.blocksAci(a)
            &&OfflinePackProjectileProfile.matches()) return true;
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
        var type=a.getClass().getName();
        return mode==0&&id(i).equals("tensura:strength")&&StrengthPress.exact(i)
            &&(type.equals(NATIVE+"GoblinEntity")||type.equals(NATIVE+"LizardmanEntity"))
            &&!Install.MATCH.fox()&&verified(a,i);
    }
    // These self casts require a real mob fight. Do not substitute a nearby owner or
    // treat an unloaded owner as a wild caster. The held path also pins the owner UUID.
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
        if (!Settings.verifiedDefaults || !pinnedCore() || !StockCastOwnership.pinnedPair()
                || NativeOrigins.changing(actor)
                || !fieldSpecies(actor) || !(actor instanceof TamableAnimal tame)
                || actor.isBaby() || actor.isVehicle() || actor.isPassenger() || tame.isOrderedToSit()
                || actor.isShiftKeyDown() || actor.isNoAi() || actor.isSleeping() || actor.isUsingItem()
                || skill.isTemporarySkill() || skill.shouldRemove() || skill.isToggled()
                || (checkedArt ? NativeCombatArts.adapter(skill)==null : skill.getModes()!=1)
                || !(skill.getMastery()>=0) || skill.isMastered(actor)
                || StockCastOwnership.blocksAci(actor) || !Combat.ordinaryMovementMob(actor)) return false;
        var data=TensuraStorages.getExistenceFrom(actor);
        if(data==null || data.getTemporaryOwner()!=null || !(Combat.currentHostile(actor) instanceof Mob foe)
            || !fieldOpponent(actor,foe) || actor.distanceToSqr(foe)>144 || !actor.hasLineOfSight(foe))return false;
        var owner=Combat.owner(actor);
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
            && !actor.isUsingItem() && !actor.isSleeping() && !actor.isNoAi()
            && Combat.owner(actor) == null && nativeFighter(actor,skill);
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
        return Settings.fieldSteel && id(i).equals("tensura:steel_strength") && i.getModes()==1
            && i.getSkill() instanceof SteelStrengthSkill skill && skill.getClass()==SteelStrengthSkill.class
            && fieldPress(actor,i,16) && !(actor.getMainHandItem().getItem() instanceof ProjectileWeaponItem)
            && !actor.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.STRENGTHEN))
            && skill.getMagiculeCost(actor,i,0)==30 && skill.getAuraCost(actor,i,0)==0;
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

    static boolean stagedFoxCleanse(Mob actor, ManasSkillInstance skill) {
        return Settings.experimentalFoxCleanse && FoxCleanseInstall.MATCH
            && actor.getClass() == Zombie.class && Combat.owner(actor) == null
            && UltimateAdapters.foxCleanse(skill) && verified(actor, skill);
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
            &&(!Install.MATCH.projectileCompanions()||Install.MATCH.healerCompanions())
            &&verifiedProjectileStack(a,i);
    }
    static boolean asmodeus(Mob a,ManasSkillInstance i,int mode){
        return mode==3&&id(i).equals("trnightmare:asmodeus")&&i.getSkill().getClass().getName().equals("com.github.hvnbael.trnightmare.ability.skill.ultimate.AsmodeusSkill")&&HEALERS.contains(a.getClass().getName())
            &&Install.MATCH.nightmare()&&verified(a,i);
    }
    static boolean excitation(Mob actor, ManasSkillInstance skill) {
        if (!Settings.foxExcitation || !FoxCleanseInstall.MATCH || skill.isTemporarySkill()
                || !NativeSelfEffectPress.excitationAdapter(NativeSelfEffectPress.adapter(skill))) return false;
        if (actor.getClass() != GoblinEntity.class && actor.getClass() != OrcEntity.class
                && !(actor.getClass() == LizardmanEntity.class
                    && ((LizardmanEntity)actor).getCurrentEvolutionState() > 0)) return false;
        // Native mode 1 propagates to linked avatars. Even an empty or malformed
        // avatar container disqualifies the instance. Never clear or edit it.
        var tag = skill.getTag();
        if (tag != null && tag.contains("VelgryndAvatars")) return false;
        if (actor.isUsingItem() || !eligibleFighter(actor,skill)) return false;
        var enemy = Combat.currentHostile(actor);
        return enemy instanceof Mob && actor.distanceToSqr(enemy) <= 64;
    }

    // The general Fortuna switch must never admit these two additional casters.
    // Re-evaluated during the scoped debit and installation as well as discovery.
    static boolean frontlineCoat(Mob actor, ManasSkillInstance skill) {
        if (!Settings.foxFrontlineCoat || (actor.getClass() != GoblinEntity.class
                && actor.getClass() != OrcEntity.class) || !FoxCleanseInstall.MATCH
                || !id(skill).equals("foxablazeultimate:fortuna") || actor.isUsingItem()
                || actor.getMainHandItem().getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem
                || !eligibleFighter(actor,skill)) return false;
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
