package dev.tensura.aci;

import com.github.hvnbael.trnightmare.entity.spirit.SpiritStagEntity;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Element;
import io.github.manasmods.tensura.ability.skill.intrinsic.LightTransformSkill;
import io.github.manasmods.tensura.config.ability.skill.IntrinsicSkillConfig;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Native Light Transform contact on a resting, naturally skilled Spirit Stag. Not the Light placement spell. */
final class StagLightPulse {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:light_transform");
    private static final int SPACING=170, RETRY=12;
    private static final Map<Mob,Long> PAID=new WeakHashMap<>(), ATTEMPTED=new WeakHashMap<>();
    private static final ThreadLocal<Mob> ACTIVE=new ThreadLocal<>();
    private StagLightPulse(){}
    static boolean exact(ManasSkillInstance i){
        return i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill().getClass()==LightTransformSkill.class
            &&i.getSkill() instanceof SpiritPulse.Scoped;
    }
    static boolean scoped(LivingEntity a){return ACTIVE.get()==a;}
    static boolean authority(Mob a,LivingEntity foe,ManasSkillInstance i){
        if(!Settings.stagLightPulse||!SpiritStagSolarWave.wild(a)||!(a instanceof SpiritStagEntity stag)||stag.darkSpirit()
            ||stag.getElemental()!=Element.LIGHT||!(a.level() instanceof ServerLevel l)||l.getEntity(a.getUUID())!=a
            ||!(foe instanceof Mob t)||t.level()!=l||l.getEntity(t.getUUID())!=t||!t.isAlive()||t.isRemoved()
            ||t.isNoAi()||t.isBaby()||t.isUsingItem()||t.isInvulnerable()||t.hurtTime!=0||t.invulnerableTime>10
            ||!NativeOwnership.confirmedUnowned(t)||SerpentLance.summoned(t)||a.getTarget()!=t
            ||!ResourceLocation.DEFAULT_NAMESPACE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace())
            ||!VerifiedLanes.fieldOpponent(a,t)||!a.hasLineOfSight(t)||a.distanceToSqr(t)<6.25||a.distanceToSqr(t)>16
            ||!a.getBoundingBox().inflate(5).intersects(t.getBoundingBox())||!ShadowImpPulse.mediumResting(a)
            ||t.hasEffect(MobEffects.CONFUSION)||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.MAGIC_INTERFERENCE))
            ||!exact(i)||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())||i.getMastery()<0
            ||i.isMastered(a)||i.onCoolDown(0)||!i.canActivateSkill(a,0)||!i.canInteractSkill(a))return false;
        if(!DirectVoiceCannon.loaded(l,a.getEyePosition(),t.getEyePosition())||!DirectVoiceCannon.clear(l,a,a.getEyePosition(),t.getEyePosition())
            ||l.players().stream().anyMatch(p->a.getBoundingBox().inflate(8).intersects(p.getBoundingBox())))return false;
        var book=SkillAPI.getSkillsFrom(a);var x=TensuraStorages.getExistenceFrom(a);
        var c=ConfigRegistry.getConfig(IntrinsicSkillConfig.class).ElementalTransform;var s=(LightTransformSkill)i.getSkill();
        return book!=null&&i==book.getSkill(ID).orElse(null)&&x!=null&&x.getHarvestTick()<=0&&x.getHarvestGiftTick()<=0
            &&c!=null&&c.radius==5&&c.damage==2&&c.effectDuration==160&&c.magiculeCost==30
            &&s.getMagiculeCost(a,i,0)==30&&s.getAuraCost(a,i,0)==0&&!s.isAlreadyTransformed(a,null);
    }
    static void tick(EntityTickEvent.Post e){
        if(!Settings.stagLightPulse||!(e.getEntity() instanceof SpiritStagEntity a)||!(a.level() instanceof ServerLevel l)
            ||a.tickCount<8||a.tickCount%3!=0||ACTIVE.get()!=null||!(a.getTarget() instanceof Mob t)||Combat.progressionBusy(a))return;
        long n=l.getGameTime();
        if(n-PAID.getOrDefault(a,-300L)<SPACING||n-ATTEMPTED.getOrDefault(a,-300L)<RETRY)return;
        var b=SkillAPI.getSkillsFrom(a);if(b==null||!b.getHeldSkills().isEmpty())return;
        var i=b.getSkill(ID).orElse(null);if(!authority(a,t,i))return;
        var x=TensuraStorages.getExistenceFrom(a);
        double mp=x.getMagicule(),max=EnergyHelper.getMaxMagicule(a);
        if(!Double.isFinite(mp)||!Double.isFinite(max)||mp<30+Math.max(1,max*.1))return;
        var slot=NativeSlot.choose(a,i,0,true);if(slot==null||!slot.temporary())return;
        ACTIVE.set(a);ATTEMPTED.put(a,n);
        try{
            boolean used=slot.perform(a,i,0,()->authority(a,t,i)&&b.startHoldSkill(i,slot.index(),0)
                &&b.getHeldSkills().stream().anyMatch(h->h.matches(i.getSkill(),0,slot.index()))
                &&SpiritPulse.stag(new Combat.FieldInput(a,t,i,null),slot.index()));
            if(used||mp-x.getMagicule()>0)PAID.put(a,n);
        }finally{
            ACTIVE.remove();var held=b.getHeldSkills().iterator();
            while(held.hasNext())if(held.next().matches(i.getSkill(),0,slot.index())){
                held.remove();i.getSkill().removeAttributeModifiers(i,a,0);
            }
        }
    }
}
