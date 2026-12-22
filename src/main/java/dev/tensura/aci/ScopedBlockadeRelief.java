package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;

public final class ScopedBlockadeRelief {
    private ScopedBlockadeRelief(){}
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:spacetime_domination");
    private static final WeakHashMap<GoblinEntity,Long> LAST=new WeakHashMap<>();
    private static boolean eligible(GoblinEntity a,Zombie t,ServerLevel w,ManasSkillInstance i,Skill skill){
        if(a.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||
            a.isBaby()||t.isBaby()||a.isInvulnerable()||t.isInvulnerable()||a.isUsingItem()||a.isSleeping()||
            a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.distanceToSqr(t)>144||!a.hasLineOfSight(t)||
            w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||
            !ScopedNightmareSlotReactions.ordinary(a,t)||!Combat.eligibleBaseDelayedAttack(a,t)||SpellcraftPriority.blocks(a)||
            i.getSkill()!=skill||!ID.equals(i.getSkillId())||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||
            i.isToggled()||i.getModes()!=6||!Double.isFinite(i.getMastery())||i.getMastery()<0)return false;
        var book=SkillAPI.getSkillsFrom(a);
        var bar=TensuraStorages.getAbilityFrom(a);
        if(book==null||book.getSkill(ID).orElse(null)!=i||!book.getHeldSkills().isEmpty()||
            book.getLearnedSkills().size()>128||book.getLearnedSkills().stream().anyMatch(x->x.isToggled())||
            bar==null||bar.isAbilityInActivePreset(skill))return false;
        for(int m=0;m<6;m++)if(i.onCoolDown(m))return false;
        return i.canInteractSkill(a)&&i.canActivateSkill(a,0);
    }
    public static boolean offer(Object provider,ManasSkillInstance i,LivingEntity actor){
        if(!Settings.scopedBlockadeRelief||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||
            !(actor instanceof GoblinEntity a)||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel w)||
            !w.getServer().isSameThread()||i==null||!(provider instanceof Skill skill)||i.getSkill()!=skill||
            !ID.equals(i.getSkillId())||!skill.getClass().getName().equals("com.github.hvnbael.trnightmare.ability.skill.extra.SpacetimeDominationSkill")||
            !(a.getTarget() instanceof Zombie t)||t.getClass()!=Zombie.class)return false;
        var blockade=TensuraMobEffects.getReference(TensuraMobEffects.SPATIAL_BLOCKADE);
        var prison=TensuraMobEffects.getReference(TensuraMobEffects.INFINITE_IMPRISONMENT);
        var effect=a.getEffect(blockade);
        if(effect==null||effect.isInfiniteDuration()||effect.getDuration()<1||a.hasEffect(prison)||
            LAST.getOrDefault(a,Long.MIN_VALUE)==w.getGameTime()||!VerifiedLanes.pinnedCore()||
            !StockCastOwnership.pinnedPair()||!OfflinePackProjectileProfile.matches())return false;
        LAST.put(a,w.getGameTime());
        if(!eligible(a,t,w,i,skill))return false;
        var slot=NativeSlot.choose(a,i,0,true);
        // Only the provider's real slot query sees the lease. Effect events see the restored preset.
        return slot!=null&&slot.temporary()&&slot.perform(a,i,0,()->skill.isInSlot(a,i))&&
            eligible(a,t,w,i,skill)&&a.getEffect(blockade)==effect&&!a.hasEffect(prison);
    }
}
