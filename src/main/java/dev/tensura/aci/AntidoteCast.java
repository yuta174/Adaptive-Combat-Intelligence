package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.aspectual.recovery.AntidoteMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Native Antidote with an empty native ray, so the only recipient is the caster. */
final class AntidoteCast {
    private static final String ID="tensura:antidote";
    private static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.BUFF,0,90,false,true,
        (actor,i)->config().range,
        (actor,i,range)->ObjectSelectionHelper.getTargetingEntity(actor,range,false),
        (actor,target,i)->target==actor&&candidate(actor,i),target->null);
    static boolean routed(AciApi.Adapter a){return a==INPUT;}
    static AciApi.Adapter adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.antidote&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            && i!=null&&i.getSkillId()!=null&&ID.equals(i.getSkillId().toString())
            && i.getSkill().getClass()==AntidoteMagic.class&&i.getModes()==1?INPUT:null;
    }
    static boolean bounded(double range,double cost,int ticks){
        return Double.isFinite(range)&&range>0&&range<=16&&Double.isFinite(cost)&&cost>0&&ticks>0&&ticks<=200;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(adapter(i)==null||!OfflinePackProjectileProfile.matches()||a.isBaby()||a.isPassenger()
                ||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isNoAi()||Combat.owner(a)!=null
                ||StockCastOwnership.blocksAci(a)||i.shouldRemove()||i.isTemporarySkill()||i.isToggled()
                ||!(i.getMastery()>=0)||!(Combat.currentHostile(a) instanceof Mob t)
                ||!Combat.ordinaryMovementMob(t)||Combat.owner(t)!=null||a.distanceToSqr(t)>144
                ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.stillTargets(a,t)
                ||!NativeOwnership.singleOwnerLane(a,t,null))return false;
        if(a.getClass()!=Zombie.class&&!VerifiedLanes.extendedActor(a,i))return false;
        var st=SkillAPI.getSkillsFrom(a);var cfg=config();
        if(st==null||st.getSkill(i.getSkillId()).orElse(null)!=i||cfg==null
                ||!bounded(cfg.range,cfg.magiculeCost,((AntidoteMagic)i.getSkill()).getCastingTime(i,a)))return false;
        var fatal=a.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.FATAL_POISON));
        // The addon switches to Fatal Poison handling when mastery crosses the threshold in this cast.
        // Admit ordinary ailments only if that native branch cannot extend or amplify an existing effect.
        if(fatal!=null&&(fatal.isInfiniteDuration()||cfg.fatalLevel<1||cfg.fatalDuration<1))return false;
        return a.hasEffect(MobEffects.CONFUSION)||a.hasEffect(MobEffects.POISON)||a.hasEffect(MobEffects.WEAKNESS)
            ||(fatal!=null&&i.isMastered(a));
    }
    private static AspectualMagicConfig.Antidote config(){return ConfigRegistry.getConfig(AspectualMagicConfig.class).Antidote;}
    private AntidoteCast(){}
}
