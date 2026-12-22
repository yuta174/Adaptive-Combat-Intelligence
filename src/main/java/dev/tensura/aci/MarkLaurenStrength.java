package dev.tensura.aci;
import dev.tensura.aci.mixin.StrengthConfigAccessor;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.human.MarkLaurenEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Private, self-only native Strength lane. No general player-like NPC cast permission. */
final class MarkLaurenStrength {
    private static final ResourceLocation KIND=ResourceLocation.parse("tensura:mark_lauren");
    private MarkLaurenStrength(){}
    private static boolean live(Mob m,ServerLevel l){
        return m.level()==l&&l.getEntity(m.getUUID())==m&&m.isAlive()&&!m.isRemoved()&&!m.isBaby()&&!m.isNoAi()
            &&!m.isPassenger()&&!m.isVehicle()&&!m.isUsingItem()&&!m.isSleeping()&&!Combat.operatorDisabled(m)
            &&!Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString())
            &&NativeOwnership.confirmedUnowned(m)&&!StockCastOwnership.blocksAci(m)&&!SerpentLance.summoned(m);
    }
    static boolean authority(Mob a,Mob t,ManasSkillInstance i,int key){
        if(!Settings.markLaurenStrength||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters
            ||(!Settings.namespaces.contains(KIND.getNamespace())&&!Settings.entities.contains(KIND.toString()))
            ||a.getClass()!=MarkLaurenEntity.class||!KIND.equals(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()))
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!OfflinePackProjectileProfile.matches()||!VerifiedLanes.pinnedCore()
            ||!live(a,l)||!live(t,l)||a.getTarget()!=t||!VerifiedLanes.fieldOpponent(a,t)
            ||!BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace().equals("minecraft")
            ||!a.isWithinMeleeAttackRange(t)||!a.hasLineOfSight(t)||a.isShiftKeyDown()
            ||a.getMainHandItem().getItem() instanceof ProjectileWeaponItem||a.getHealth()>a.getMaxHealth()*.8
            ||a.getLastHurtByMob()!=t||a.tickCount-a.getLastHurtByMobTimestamp()<0
            ||a.tickCount-a.getLastHurtByMobTimestamp()>60||Combat.progressionBusy(a)
            ||i==null||!StrengthPress.exact(i)||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.isMastered(a)
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a))return false;
        var x=TensuraStorages.getExistenceFrom(a);var b=SkillAPI.getSkillsFrom(a);var slots=TensuraStorages.getAbilityFrom(a);
        var cfg=StrengthConfigAccessor.aci$config();
        return cfg!=null&&cfg.magiculeCost==30&&cfg.strengthenLevel==1&&cfg.strengthenDuration==1200&&cfg.cooldown==3
            &&x!=null&&x.getHarvestTick()<=0&&x.getHarvestGiftTick()<=0&&b!=null&&b.getSkill(StrengthPress.ID).orElse(null)==i
            &&b.getHeldSkills().isEmpty()&&(key<0||slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),0));
    }
    static void tick(EntityTickEvent.Post e){
        if(!Settings.markLaurenStrength||!(e.getEntity() instanceof MarkLaurenEntity a)||(a.tickCount&7)!=0
            ||!(a.getTarget() instanceof Mob t)||a.hasEffect(StrengthPress.effect()))return;
        var b=SkillAPI.getSkillsFrom(a);var i=b==null?null:b.getSkill(StrengthPress.ID).orElse(null);
        if(i==null||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!authority(a,t,i,-1))return;
        var x=TensuraStorages.getExistenceFrom(a);
        if(x==null||!Double.isFinite(x.getMagicule())||x.getMagicule()<30)return;
        var slot=NativeSlot.choose(a,i,0,true);if(slot==null||!slot.temporary())return;
        slot.perform(a,i,0,()->{
            if(!authority(a,t,i,slot.index()))return false;
            try{return StrengthPress.markLauren(a,t,i,slot.index(),()->b.startHoldSkill(i,slot.index(),0));}
            finally{
                var it=b.getHeldSkills().iterator();
                while(it.hasNext())if(it.next().matches(i.getSkill(),0,slot.index())){
                    it.remove();i.getSkill().removeAttributeModifiers(i,a,0);
                }
            }
        });
    }
}
