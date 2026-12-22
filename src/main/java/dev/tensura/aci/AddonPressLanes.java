package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;

/** Audited single-input addons using the normal Manas pressed path and native resource debit. */
final class AddonPressLanes {
    private static final ResourceLocation NIGHTMARE_ENDING_ID=ResourceLocation.parse("trnightmare:ending");
    private enum Lane {
        ENDING("trvirtuoso:ending","com.github.lucifel.trvirtuoso.ability.skills.unique.EndingSkill","trvirtuoso",
            "2b8f158f2fdb92c88436edd9ec03d156d5ff1d520d168660fa4ca270249d3bbb",3),
        NIGHTMARE_ENDING("trnightmare:ending","com.github.hvnbael.trnightmare.ability.skill.unique.EndingSkill","trnightmare",
            "46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0",3),
        MITHRIL("mysticism:mithril_strength","io.github.Memoires.mysticism.ability.skill.extra.MithrilStrengthSkill","mysticism",
            "61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3",1);
        final String id,type,provider,digest;
        final int modes;
        Lane(String id,String type,String provider,String digest,int modes){
            this.id=id;this.type=type;this.provider=provider;this.digest=digest;this.modes=modes;
        }
    }
    private record Config(Object data,java.lang.reflect.Field first,java.lang.reflect.Field second,java.lang.reflect.Field third) {
        int a() throws IllegalAccessException{return first.getInt(data);}
        int b() throws IllegalAccessException{return second.getInt(data);}
        int c() throws IllegalAccessException{return third==null?0:third.getInt(data);}
    }
    private static final class EndingConfig {static final Config CONFIG=load(Lane.ENDING,"pullDamage","pullCooldown",null);}
    private static final class NightmareEndingConfig {static final Config CONFIG=load(Lane.NIGHTMARE_ENDING,"pullDamage","pullCooldown",null);}
    private static final class MithrilConfig {static final Config CONFIG=load(Lane.MITHRIL,"strengthenDuration","strengthenLevel","strengthenLevelMastered");}
    private static Config load(Lane policy,String first,String second,String third){
        try {
            if(!NightmareDiscovery.hasDigest(policy.provider,policy.digest))return null;
            var config=Class.forName(policy.type,false,AddonPressLanes.class.getClassLoader()).getDeclaredField("CONFIG");
            if(!config.trySetAccessible())return null;
            var klass=config.getType();
            return new Config(config.get(null),klass.getField(first),klass.getField(second),third==null?null:klass.getField(third));
        }catch(ReflectiveOperationException|java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError ignored){return null;}
    }
    private static final AciApi.Adapter ENDING=new StandardCast.Profile(AciApi.Role.DAMAGE,0,67,false,false,
        (a,i)->10,(a,i,r)->ObjectSelectionHelper.getTargetingEntity(a,r,false),
        (a,t,i)->t==Combat.currentHostile(a)&&candidate(a,i),t->null,true);
    private static final AciApi.Adapter MITHRIL=new StandardCast.Profile(AciApi.Role.BUFF,0,74,false,true,
        (a,i)->1,(a,i,r)->null,(a,t,i)->t==a&&candidate(a,i),t->null,true);
    static boolean routed(AciApi.Adapter a){return a==ENDING||a==MITHRIL;}
    private static Lane lane(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!(i.getSkill() instanceof Skill s))return null;
        String id=i.getSkillId().toString();
        Lane l=switch(id){case "trvirtuoso:ending"->Lane.ENDING;case "trnightmare:ending"->Lane.NIGHTMARE_ENDING;case "mysticism:mithril_strength"->Lane.MITHRIL;default->null;};
        if(l==null||!l.type.equals(s.getClass().getName())||i.getModes()!=l.modes)return null;
        if(l!=Lane.MITHRIL&&!"ending.pull".equals(s.getModeId(i,0)))return null;
        return l;
    }
    static AciApi.Adapter adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.addonPressLanes||!Settings.verifiedDefaults||Settings.legacyNativeAdapters)return null;
        var l=lane(i);
        if(l==null)return null;
        var c=configuration(l);
        return c==null?null:l==Lane.MITHRIL?MITHRIL:ENDING;
    }
    private static Config configuration(Lane l){
        return switch(l){case ENDING->EndingConfig.CONFIG;case NIGHTMARE_ENDING->NightmareEndingConfig.CONFIG;case MITHRIL->MithrilConfig.CONFIG;};
    }
    private static boolean fallbackBlocked(ManasSkillInstance other,Mob actor){
        // Both IDs are separate native instances. Do not alternate them to get two copies of Pull.
        if(lane(other)!=Lane.NIGHTMARE_ENDING||other.shouldRemove()||other.isTemporarySkill()||other.isToggled()
                ||!(other.getMastery()>=0))return false;
        var c=NightmareEndingConfig.CONFIG;
        try {
            double cost=((Skill)other.getSkill()).getMagiculeCost(actor,other,0);
            return c!=null&&boundedEnding(c.a(),c.b())&&Double.isFinite(cost)&&cost>0;
        }catch(IllegalAccessException|RuntimeException ex){return false;}
    }
    static boolean boundedEnding(int damage,int cooldown){return damage>0&&damage<=128&&cooldown>0&&cooldown<=1200;}
    static boolean boundedMithril(int duration,int normal,int mastered){
        return duration>0&&duration<=3600&&normal>=1&&normal<=8&&mastered>=1&&mastered<=8;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var route=adapter(i);
        if(route==null)return false;
        var t=opponent(a,i);
        if(t==null)return false;
        var store=SkillAPI.getSkillsFrom(a);
        double d=a.distanceToSqr(t), cost=((Skill)i.getSkill()).getMagiculeCost(a,i,0);
        if(!Double.isFinite(cost)||cost<=0)return false;
        try{
            if(route==ENDING){
                var l=lane(i);
                var c=configuration(l);
                return d>16&&d<=100&&boundedEnding(c.a(),c.b())
                    &&(l!=Lane.ENDING||!fallbackBlocked(store.getSkill(NIGHTMARE_ENDING_ID).orElse(null),a));
            }
            var c=MithrilConfig.CONFIG;
            return d<=64&&boundedMithril(c.a(),c.b(),c.c())
                &&!a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.STRENGTHEN));
        }catch(IllegalAccessException|RuntimeException ex){return false;}
    }
    static Mob opponent(Mob a,ManasSkillInstance i){return opponent(a,i,false);}
    static Mob opponent(Mob a,ManasSkillInstance i,boolean requireToggled){
        if(!OfflinePackProjectileProfile.matches()||a.isBaby()||a.isPassenger()||a.isVehicle()
                ||a.isSleeping()||a.isUsingItem()||a.isNoAi()||Combat.owner(a)!=null||StockCastOwnership.blocksAci(a)
                ||i.shouldRemove()||i.isTemporarySkill()||i.isToggled()!=requireToggled||!(i.getMastery()>=0))return null;
        if(a.getClass()!=Zombie.class&&!VerifiedLanes.extendedActor(a,i))return null;
        var store=SkillAPI.getSkillsFrom(a);
        if(store==null||store.getSkill(i.getSkillId()).orElse(null)!=i)return null;
        if(!(Combat.currentHostile(a) instanceof Mob t)||!Combat.ordinaryMovementMob(t)||Combat.owner(t)!=null
                ||t.isPassenger()||t.isVehicle()||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.stillTargets(a,t)
                ||!NativeOwnership.singleOwnerLane(a,t,null))return null;
        return t;
    }
    private AddonPressLanes(){}

}
