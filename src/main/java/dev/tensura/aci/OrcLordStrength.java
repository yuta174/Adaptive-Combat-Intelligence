package dev.tensura.aci;

import dev.tensura.aci.mixin.StrengthConfigAccessor;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.monster.OrcLordEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ProjectileWeaponItem;

/** Add naturally learned Strength to the wild Orc Lord's established melee fight.
 * Orc Disaster, followers and externally toggled or applied Strength stay stock-owned. */
final class OrcLordStrength {
    private OrcLordStrength(){}
    static boolean ready(Mob actor,ManasSkillInstance i){
        if(!Settings.orcLordStrength||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||actor.getClass()!=OrcLordEntity.class
            ||!BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType()).toString().equals("tensura:orc_lord")
            ||i==null||!StrengthPress.exact(i)||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()
            ||!(i.getMastery()>=0)||i.isMastered(actor)||!i.canInteractSkill(actor)||!i.canActivateSkill(actor,0)
            ||!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
            ||!OfflinePackProjectileProfile.matches()||!Combat.ordinaryMovementMob(actor)||!NativeOwnership.confirmedUnowned(actor)
            ||SerpentLance.summoned(actor)||actor.isBaby()||actor.isNoAi()||actor.isPassenger()||actor.isVehicle()
            ||actor.isSleeping()||actor.isUsingItem()||actor.isShiftKeyDown()
            ||actor.getMainHandItem().getItem() instanceof ProjectileWeaponItem
            ||!(Combat.currentHostile(actor) instanceof Mob target)||actor.getTarget()!=target
            ||!BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getNamespace().equals("minecraft")
            ||!Combat.eligibleBaseDelayedAttack(actor,target)||!VerifiedLanes.fieldOpponent(actor,target)
            ||!NativeOwnership.confirmedUnowned(target)||SerpentLance.summoned(target)
            ||!actor.isWithinMeleeAttackRange(target)||!actor.hasLineOfSight(target))return false;
        var x=TensuraStorages.getExistenceFrom(actor);var storage=SkillAPI.getSkillsFrom(actor);
        var cfg=StrengthConfigAccessor.aci$config();
        return cfg!=null&&cfg.magiculeCost==30&&cfg.strengthenDuration==1200&&cfg.strengthenLevel==1
            &&cfg.cooldown==3&&x!=null&&storage!=null&&storage.getSkill(StrengthPress.ID).orElse(null)==i;
    }
}
