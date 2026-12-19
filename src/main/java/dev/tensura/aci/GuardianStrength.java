package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.extra.SteelStrengthSkill;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.warden.*;

/** Qualify two naturally acquired native self-buffs. Never change a guardian's target or toggle. */
final class GuardianStrength {
    private static final ResourceLocation STEEL=ResourceLocation.parse("tensura:steel_strength");
    static boolean natural(Mob a,ManasSkillInstance i,boolean steel){
        if(!Settings.enabled||!Settings.guardianStrength||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||i==null)return false;
        if(steel){
            if(a.getClass()!=Warden.class||!STEEL.equals(i.getSkillId())||i.getSkill().getClass()!=SteelStrengthSkill.class||i.getModes()!=1)return false;
        }else if(a.getClass()!=IronGolem.class||((IronGolem)a).isPlayerCreated()||!StrengthPress.exact(i))return false;
        if(i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||!(i.getMastery()>=0)||i.isMastered(a)
                ||a.isBaby()||a.isNoAi()||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isShiftKeyDown()||a.isUsingItem()
                ||!OfflinePackProjectileProfile.matches()||!NativeOwnership.matched()||!Combat.ordinaryMovementMob(a)
                ||Combat.owner(a)!=null||StockCastOwnership.blocksAci(a))return false;
        if(!(Combat.currentHostile(a) instanceof Mob foe)||!VerifiedLanes.fieldOpponent(a,foe)||!a.isWithinMeleeAttackRange(foe)
                ||!a.hasLineOfSight(foe)||!NativeOwnership.singleOwnerLane(a,foe,null))return false;
        if(steel){
            var w=(Warden)a;var b=w.getBrain();
            if(w.getPose()!=Pose.STANDING||w.getAngerLevel()!=AngerLevel.ANGRY||w.getTarget()!=foe
                    ||b.hasMemoryValue(MemoryModuleType.ROAR_TARGET)||b.hasMemoryValue(MemoryModuleType.SONIC_BOOM_SOUND_DELAY)
                    ||b.hasMemoryValue(MemoryModuleType.SONIC_BOOM_SOUND_COOLDOWN))return false;
        }
        var s=SkillAPI.getSkillsFrom(a);var existence=TensuraStorages.getExistenceFrom(a);
        return s!=null&&s.getSkill(i.getSkillId()).orElse(null)==i&&existence!=null&&existence.getTemporaryOwner()==null
            &&existence.getPermanentOwner()==null&&i.getSkill() instanceof io.github.manasmods.tensura.ability.skill.Skill sk&&sk.getMagiculeCost(a,i,0)==30&&sk.getAuraCost(a,i,0)==0;
    }
    private GuardianStrength(){}
}
