package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;

/** Save boundary for explicitly admitted optional native preset views. Never owns an ordinary slot. */
public final class ScopedActionSlotMask {
    private static final Map<AbilitySlot,Receipt> PRIVATE=Collections.synchronizedMap(new IdentityHashMap<>());
    private ScopedActionSlotMask(){}
    static final class Receipt {
        final AbilitySlot slot;
        final CompoundTag old;
        volatile boolean transferred;
        private Receipt(AbilitySlot slot,CompoundTag old){this.slot=slot;this.old=old;}
        boolean owns(){return !transferred&&PRIVATE.get(slot)==this;}
        void close(){PRIVATE.remove(slot,this);}
    }
    private static boolean groundedLoan(ManasSkillInstance i,AbilitySlot borrowed){
        if(!Settings.scopedFieldArts||i.getOwningStorage()==null||borrowed.getSkill()!=i.getSkill()||borrowed.getMode()!=0)return false;
        Object actor=i.getOwningStorage().getOwner();
        if(!(actor instanceof net.minecraft.world.entity.Mob a)||a.getClass()==io.github.manasmods.tensura.entity.monster.GoblinEntity.class
            ||!(a.getTarget() instanceof net.minecraft.world.entity.Mob foe))return false;
        return switch(i.getSkillId().toString()){
            case "tensura:roaring_lion_punch","tensura:earthshatter_kick","tensura:instant_move" -> ScopedBattlewill.groundPressBody(a,foe,i);
            default -> false;
        };
    }
    private static boolean fieldAddonLoan(ManasSkillInstance i,AbilitySlot borrowed){
        if(!Settings.scopedFieldAddonInputs||!Settings.scopedFieldInputs||!Settings.nativeSpellcraftPriority
            ||i.getOwningStorage()==null||borrowed.getSkill()!=i.getSkill())return false;
        int mode=borrowed.getMode();
        boolean route=switch(i.getSkillId().toString()){
            case "mysticism:coalescence" -> mode==0&&Settings.mysticFixation;
            case "mysticism:corroder" -> mode==0&&Settings.scopedMysticCorroder;
            case "mysticism:restricted" -> mode==1&&Settings.mysticCounter;
            case "foxablazeultimate:beelzebuth" -> mode==2&&Settings.scopedFoxSpecialties;
            default -> false;
        };
        if(!route)return false;
        Object owner=i.getOwningStorage().getOwner();
        return owner instanceof net.minecraft.world.entity.Mob a
            &&a.getTarget() instanceof net.minecraft.world.entity.Mob t&&VerifiedLanes.fieldAddonInput(a,t,i);
    }
    static Receipt begin(ManasSkillInstance i,AbilitySlot empty,AbilitySlot borrowed){
        if(i.getSkillId()==null||empty==null||!empty.isEmpty()||borrowed==null)return null;
        boolean mask=groundedLoan(i,borrowed)||fieldAddonLoan(i,borrowed)||ScopedInscribedBursts.adapter(i)!=null||switch(i.getSkillId().toString()){
            case "trnightmare:babylon","trnightmare:gilgamesh_lord_of_treasures",
                "trnightmare:gilgamesh_king_of_uruk","trnightmare:gilgamesh_god_of_myth" -> Settings.scopedGoldenRule;
            case "tensura:usurper" -> Settings.scopedUsurperTouch;
            case "mysticism:dreamer" -> Settings.scopedDreamerRecovery;
            case "trnightmare:yog_sothoth" -> Settings.scopedSeizeTouch;
            case "trnightmare:yog-sotohort" -> Settings.scopedSeizeTouch;
            case "trnightmare:electromaster" -> Settings.scopedElectricSpear;
            case "trnightmare:railgun_level_5" -> Settings.scopedElectricSpear;
            case "trnightmare:saint" -> Settings.scopedMeltContact;
            case "trnightmare:metatron" -> Settings.scopedMeltContact;
            case "trnightmare:surya" -> Settings.scopedMeltContact;
            case "mysticism:gatekeeper" -> Settings.scopedGatekeeperLuck;
            case "trnightmare:belial" -> Settings.scopedBelialHit;
            case "trnightmare:tenebrosum" -> Settings.scopedTenebrosumHit;
            case "trnightmare:hand_of_creation","trnightmare:designer","trnightmare:astarte" -> Settings.scopedFurnaceRecovery;
            case "mysticism:provider" -> Settings.scopedPayForward;
            case "trnightmare:reprisal" -> Settings.scopedAgainstOdds;
            case "tensura:pride" -> Settings.scopedRetainedTouch;
            case "trnightmare:lucifer" -> Settings.scopedRetainedTouch;
            case "trnightmare:ultimate_arroganz" -> Settings.scopedRetainedTouch;
            case "trnightmare:secretive_manas" -> Settings.scopedRetainedTouch;
            case "tensura:gourmand" -> Settings.scopedGourmandTouch;
            case "trnightmare:vidar" -> Settings.scopedOvercomeOdds;
            case "tensura:fighter" -> Settings.scopedPhysicalModifiers;
            case "tensura:martial_master" -> Settings.scopedPhysicalModifiers;
            case "mysticism:cultivator" -> Settings.scopedPhysicalModifiers;
            case "tensura:anti_skill" -> Settings.scopedNativeDebuffGuard;
            case "mysticism:corroder" -> Settings.scopedNativeDebuffGuard;
            case "mysticism:restricted" -> Settings.scopedNativeDebuffGuard;
            case "trnightmare:hidden_void" -> Settings.scopedHiddenVoid;
            case "trnightmare:phaethon" -> Settings.scopedEvolvedLight;
            case "trnightmare:prometheus" -> Settings.scopedEvolvedLight;
            case "tensura:darkness" -> Settings.scopedSpiritDarkness;
            case "tensura:predator" -> Settings.scopedPredatorIsolation;
            case "trnightmare:love" -> Settings.scopedEmbrace;
            case "trnightmare:persephone" -> Settings.scopedPersephoneAria;
            case "trnightmare:meltdowner_level_5" -> Settings.scopedLevelFiveBeam;
            case "trnightmare:creation" -> Settings.scopedCreationRocks;
            case "trnightmare:gideon" -> Settings.scopedCreationRocks;
            case "mysticism:subjugator" -> Settings.scopedSubjugatorLoyalty;
            case "tensura:fusionist" -> Settings.scopedFusionistRound;
            case "trnightmare:snatch" -> Settings.scopedHuntPress;
            case "trnightmare:trebes" -> Settings.scopedHuntPress;
            case "tensura:search_enemy" -> Settings.scopedSearchEnemy;
            case "trnightmare:plant" -> Settings.scopedVineTrap;
            case "trnightmare:soul_bravery" -> Settings.scopedSoulAttacks;
            case "trnightmare:soul_justice" -> Settings.scopedSoulAttacks;
            case "trnightmare:soul_kindness" -> Settings.scopedKindnessShield;
            case "trnightmare:projection_sorcery" -> Settings.scopedProjection;
            case "tensura:corrosion" -> Settings.scopedFieldCorrosion;
            case "mysticism:captivator" -> Settings.scopedCaptivatorUnveil;
            case "trnightmare:chromas" -> Settings.scopedBlasterPress;
            case "trnightmare:pelios" -> Settings.scopedBlasterPress;
            case "trnightmare:karma" -> Settings.scopedBlasterPress;
            case "trnightmare:maat" -> Settings.scopedBlasterPress;
            case "trnightmare:lilith" -> Settings.scopedLilithRestoration;
            case "trnightmare:spacetime_domination" -> Settings.scopedBlockadeRelief;
            case "trnightmare:sunshine" -> Settings.scopedSunshineHit;
            case "trnightmare:fusion" -> Settings.scopedSpiritUnion;
            case "trnightmare:stasis","trnightmare:cadence","trnightmare:gabriel" -> Settings.scopedStatusQuo;
            case "trnightmare:amaterasu" -> Settings.scopedAmaterasuPetals;
            case "trnightmare:assault_mode" -> Settings.scopedAssaultMode;
            case "trnightmare:divine_lightning" -> Settings.scopedDivineSaiga;
            case "trnightmare:giant_dance" -> Settings.scopedGiantDance;
            case "trnightmare:heavy_metal" -> Settings.scopedHeavyMetal;
            case "trnightmare:constellation_mark" -> Settings.scopedConstellationMark;
            case "trnightmare:axolotl_haki" -> Settings.scopedSteelAxoHaki;
            case "trnightmare:boundless" -> Settings.scopedBoundlessNeverZero;
            case "tensura:gourmet" -> Settings.scopedGourmetCorrosion;
            default -> false;
        };
        if(!mask)return null;
        var f=new Receipt(borrowed,empty.serialize().copy());
        PRIVATE.put(borrowed,f);return f;
    }
    static boolean stillPrivate(AbilitySlot slot){var f=PRIVATE.get(slot);return f==null||f.owns();}
    public static CompoundTag serialize(AbilitySlot slot,Supplier<CompoundTag> stock){
        var f=PRIVATE.get(slot);
        return f!=null&&f.owns()?f.old.copy():stock.get();
    }
    public static void foreign(AbilitySlot slot){var f=PRIVATE.get(slot);if(f!=null)f.transferred=true;}
}
