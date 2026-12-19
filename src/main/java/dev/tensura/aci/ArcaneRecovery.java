package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** TR Arcane's instantaneous self refills. Native input owns the refill and cooldown. */
final class ArcaneRecovery {
    private static final String PREFIX="org.adiris.trarcane.ability.skill.extra.";
    private static final class Provider {
        static final boolean MATCHED=check();
        private static boolean check(){
            try{return NightmareDiscovery.hasDigest("trarcane","95244f59c6b0e6848527d9f2123ba3dd454488a5e659c5c9f6a7dada14b7b6d6");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return false;}
        }
    }
    private static final AciApi.Adapter REPLENISH=profile(89), REST=profile(86);
    private static AciApi.Adapter profile(double priority){
        return new StandardCast.Profile(AciApi.Role.BUFF,0,priority,false,true,(actor,i)->1,
            (actor,i,range)->null,(actor,target,i)->target==actor&&candidate(actor,i),target->null,true);
    }
    static int shape(String id,String type,int modes){
        if(modes!=1)return 0;
        if("trarcane:replenish".equals(id)&&(PREFIX+"ReplenishSkill").equals(type))return 1;
        if("trarcane:rest".equals(id)&&(PREFIX+"RestSkill").equals(type))return 2;
        return 0;
    }
    private static int shape(ManasSkillInstance i){
        return i!=null&&i.getSkillId()!=null&&i.getSkill() instanceof Skill
            ?shape(i.getSkillId().toString(),i.getSkill().getClass().getName(),i.getModes()):0;
    }
    private static boolean enabled(){
        return Settings.enabled&&Settings.arcaneRecovery&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters;
    }
    static AciApi.Adapter adapter(ManasSkillInstance i){
        int k=shape(i);
        return k==0||!enabled()||!Provider.MATCHED?null:k==1?REPLENISH:REST;
    }
    static boolean routed(AciApi.Adapter a){return a==REPLENISH||a==REST;}
    static boolean depleted(double value,double maximum){
        return Double.isFinite(value)&&Double.isFinite(maximum)&&value>=0&&maximum>0&&value<=maximum*.25;
    }
    static boolean candidate(Mob actor,ManasSkillInstance i){
        if(!enabled())return false;
        int kind=shape(i);
        if(kind==0||!OfflinePackProjectileProfile.matches()||!Provider.MATCHED
                || i.shouldRemove()||i.isTemporarySkill()||i.isToggled()||!(i.getMastery()>=0)
                || actor.isBaby()||actor.isPassenger()||actor.isVehicle()||actor.isSleeping()||actor.isUsingItem()
                || actor.isNoAi()||Combat.owner(actor)!=null||StockCastOwnership.blocksAci(actor))return false;
        var storage=SkillAPI.getSkillsFrom(actor);
        if(storage==null||storage.getSkill(i.getSkillId()).orElse(null)!=i)return false;
        if(!(Combat.currentHostile(actor) instanceof Mob foe)||!Combat.ordinaryMovementMob(foe)
                || Combat.owner(foe)!=null||actor.distanceToSqr(foe)>144
                || !NativeOwnership.singleOwnerLane(actor,foe,null))return false;
        if(actor.getClass()!=Zombie.class&&!VerifiedLanes.extendedActor(actor,i))return false;
        var data=TensuraStorages.getExistenceFrom(actor);
        return data!=null&&(kind==1?depleted(data.getMagicule(), EnergyHelper.getMaxMagicule(actor))
            :depleted(data.getAura(),EnergyHelper.getMaxAura(actor)));
    }
    private ArcaneRecovery(){}
}
