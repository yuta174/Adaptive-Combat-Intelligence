package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.reflect.Field;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Native Light Beam is a single-target synchronous press. Do not route Halo area skills. */
final class AscensionLight {
    private static final String ID="ascension:light_beam";
    private static final String TYPE="com.simplygray.tensuraaddon.skill.LightBeamSkill";
    private static final double MAX_ACI_RANGE=16;
    private record Config(Field on,Field reach,Field strength,Field cooldown){}
    private record Beam(double range,double damage,int cooldown){}
    private static final class Provider {
        static final Config CONFIG=resolve();
        private static Config resolve(){
            try{
                if(!NightmareDiscovery.hasDigest("ascension","e60daf54c5728a900c65a49bb34723f7b20b4b3efb856a25bae44714cebb35b6"))return null;
                var c=Class.forName("com.simplygray.tensuraaddon.AddonSkillConfig",false,AscensionLight.class.getClassLoader());
                return new Config(c.getField("HALO_SKILLS_ENABLED"),c.getField("LIGHT_BEAM_RANGE"),
                    c.getField("LIGHT_BEAM_DAMAGE"),c.getField("LIGHT_BEAM_COOLDOWN"));
            }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ex){return null;}
        }
    }
    static boolean shape(String id,String type,int modes){return modes==1&&ID.equals(id)&&TYPE.equals(type);}
    static boolean bounded(double range,double damage,int cooldown){
        return Double.isFinite(range)&&range>0&&range<=64&&Double.isFinite(damage)&&damage>0&&damage<=128&&cooldown>0;
    }
    private static Beam config(){
        var c=Provider.CONFIG;
        if(c==null)return null;
        try{
            if(!((ModConfigSpec.BooleanValue)c.on.get(null)).get())return null;
            double r=((ModConfigSpec.DoubleValue)c.reach.get(null)).get(), d=((ModConfigSpec.DoubleValue)c.strength.get(null)).get();
            int cd=((ModConfigSpec.IntValue)c.cooldown.get(null)).get();
            return bounded(r,d,cd)?new Beam(r,d,cd):null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
    }
    private static final AciApi.Adapter INPUT=new StandardCast.Profile(AciApi.Role.DAMAGE,0,62,false,false,
        (actor,i)->{var b=config();return b==null?0:Math.min(MAX_ACI_RANGE,b.range);},
        (actor,i,range)->{var b=config();return b==null?null:ObjectSelectionHelper.getTargetingEntity(actor,b.range,false);},
        (actor,target,i)->target==Combat.currentHostile(actor)&&candidate(actor,i),target->null,true);
    static boolean routed(AciApi.Adapter a){return a==INPUT;}
    static AciApi.Adapter adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.ascensionLight&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            && i!=null&&i.getSkillId()!=null&&i.getSkill() instanceof Skill
            && shape(i.getSkillId().toString(),i.getSkill().getClass().getName(),i.getModes())
            && Provider.CONFIG!=null?INPUT:null;
    }
    static boolean candidate(Mob actor,ManasSkillInstance i){
        if(adapter(i)==null||!OfflinePackProjectileProfile.matches()||actor.isBaby()||actor.isPassenger()
                ||actor.isVehicle()||actor.isSleeping()||actor.isUsingItem()||actor.isNoAi()
                ||Combat.owner(actor)!=null||StockCastOwnership.blocksAci(actor)
                ||i.shouldRemove()||i.isTemporarySkill()||i.isToggled()||i.getMastery()<0)return false;
        if(actor.getClass()!=Zombie.class&&!VerifiedLanes.extendedActor(actor,i))return false;
        var storage=SkillAPI.getSkillsFrom(actor);
        if(storage==null||storage.getSkill(i.getSkillId()).orElse(null)!=i)return false;
        var b=config();
        if(b==null||!(Combat.currentHostile(actor) instanceof Mob foe)||!Combat.ordinaryMovementMob(foe)
                ||Combat.owner(foe)!=null||!Combat.eligibleBaseDelayedAttack(actor,foe)
                ||!Combat.stillTargets(actor,foe)||!NativeOwnership.singleOwnerLane(actor,foe,null))return false;
        double range=Math.min(MAX_ACI_RANGE,b.range);
        double cost=((Skill)i.getSkill()).getMagiculeCost(actor,i,0);
        return actor.distanceToSqr(foe)<=range*range&&Double.isFinite(cost)&&cost>0;
    }
    private AscensionLight(){}
}
