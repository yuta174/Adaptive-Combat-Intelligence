package dev.tensura.aci;

import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.magic.aspectual.wind.WindCutterMagic;
import io.github.manasmods.tensura.ability.magic.spiritual.wind.WindBladeMagic;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;

import io.github.manasmods.tensura.ability.magic.aspectual.enhancement.AgilityMagic;
import io.github.manasmods.tensura.ability.magic.aspectual.enhancement.ProtectionMagic;
import io.github.manasmods.tensura.ability.magic.aspectual.enhancement.ReinforcementMagic;
import net.minecraft.world.effect.MobEffects;
import io.github.manasmods.tensura.ability.magic.aspectual.enhancement.StrengthMagic;
import net.minecraft.world.entity.monster.Zombie;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.entity.Mob;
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
        static final boolean MATCH = matches("21.1.262");
        static final boolean MATCH_250 = matches("21.1.250");

        private static boolean matches(String loaderVersion) {
            if (!Install.MATCH.qualified() || Install.MATCH.nightmare() || Install.MATCH.fox()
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
            case "tensura:healer" -> healer(a,i,0);
            case "tensura:recovery", "tensura:full_recovery" -> nativeRecovery(a,i);
            case "tensura:berserk", "tensura:falsifier" -> baseUniqueBuff(a,i) && AdvancedAdapters.uniqueBuff(i) != null;
            case "tensura:hypnos", "tensura:mental_crush" -> mentalCast(a,i);
            case "tensura:divine_berserker" -> divineBerserker(a,i,0);
            case "tensura:barrier", "tensura:magic_barrier" -> barrier(a,i,0);
            case "tensura:protection", "tensura:strength_aspectual", "tensura:agility", "tensura:reinforcement" -> enhancement(a,i,0);
            case "trnightmare:asmodeus" -> asmodeus(a,i,3);
            case "foxablazeultimate:fortuna" -> fortuna(a,i,3);
            default -> false;
        };
    }
    static boolean allows(Mob a,ManasSkillInstance i,AciApi.Adapter mode){
        return switch(mode.role()){
            case DAMAGE -> (mode.projectile()&&(projectile(a,i,mode.mode())||mode.pressed()&&blade(a,i,mode.mode())))
                || (FlameBreathChannel.tracked(mode)&&flame(a,i,mode.mode()));
            case HEAL -> healer(a,i,mode.mode())||asmodeus(a,i,mode.mode())
                || (mode == NativeRecoveryCast.adapter(i) && nativeRecovery(a,i));
            case CONTROL -> mode == NativeMentalCast.adapter(i) && mentalCast(a,i);
            case BUFF -> (StrengthPress.tracked(mode)&&strength(a,i,mode.mode()))
                || (NativeSelfEffectPress.tracked(mode)&&fortuna(a,i,mode.mode()))
                || (AdvancedAdapters.divineBerserker(mode)&&divineBerserker(a,i,mode.mode()))
                || (NativeAdapters.barrier(mode)&&barrier(a,i,mode.mode()))
                || (enhancement(a,i,mode.mode()) && mode == NativeAdapters.get(i) && Combat.currentHostile(a) != null)
                || (mode == AdvancedAdapters.uniqueBuff(i) && baseUniqueBuff(a,i));
            default -> false;
        };
    }
    private static String id(ManasSkillInstance i){return i.getSkillId()==null?"":i.getSkillId().toString();}
    static boolean projectile(Mob a,ManasSkillInstance i,int mode){
        if (isWindProjectile(i)) return mode == 0 && windProjectile(a, i);
        var expected=PROJECTILES.get(id(i));var type=a.getClass().getName();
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
        if (actor.getClass() != Zombie.class || Combat.owner(actor) != null || skill.getModes() != 1
                || !PlainCoreInstall.MATCH_250 || !verified(actor, skill)) return false;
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
    private static boolean barrier(Mob actor, ManasSkillInstance skill, int mode) {
        return mode == 0 && NativeAdapters.barrierSkill(skill)
            && actor.getClass() == net.minecraft.world.entity.monster.Zombie.class && Combat.owner(actor) == null
            && (PlainCoreInstall.MATCH || PlainCoreInstall.MATCH_250) && verified(actor, skill);
    }

    private static boolean enhancement(Mob actor, ManasSkillInstance skill, int mode) {
        if (mode != 0 || actor.getClass() != Zombie.class || skill.getModes() != 1) return false;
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

    private static boolean hasDamageableArmor(Mob actor) {
        for (var item : actor.getArmorSlots()) {
            if (item.isDamageableItem()) return true;
        }
        return false;
    }

    private static boolean nativeRecovery(Mob actor, ManasSkillInstance skill) {
        return actor.getClass() == Zombie.class && Combat.owner(actor) == null
            && PlainCoreInstall.MATCH_250 && NativeRecoveryCast.adapter(skill) != null && verified(actor, skill);
    }

    private static boolean mentalCast(Mob actor, ManasSkillInstance skill) {
        return actor.getClass() == Zombie.class && Combat.owner(actor) == null
            && PlainCoreInstall.MATCH_250 && NativeMentalCast.adapter(skill) != null && verified(actor, skill);
    }

    private static boolean baseUniqueBuff(Mob actor, ManasSkillInstance skill) {
        return actor.getClass() == Zombie.class && Combat.owner(actor) == null
            && PlainCoreInstall.MATCH_250 && verified(actor, skill);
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
    static boolean fortuna(Mob a,ManasSkillInstance i,int mode){
        return mode==3&&id(i).equals("foxablazeultimate:fortuna")
            &&(a.getClass().getName().equals(NATIVE+"LizardmanEntity")||a.getClass().getName().equals("net.minecraft.world.entity.monster.Zombie"))
            &&Install.MATCH.fox()&&verified(a,i);
    }
    private VerifiedLanes(){}
}
