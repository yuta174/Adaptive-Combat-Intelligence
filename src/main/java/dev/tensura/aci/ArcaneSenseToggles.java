package dev.tensura.aci;

import dev.architectury.event.EventResult;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.Skill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.attribute.TensuraGlobalAttributeIds;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.util.AttributeHelper;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.function.BooleanSupplier;
import java.lang.ref.WeakReference;
import java.util.*;
import io.github.manasmods.manascore.attribute.api.ManasCoreAttributes;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Source draft only. Two actual native TR Arcane self-sense stances, not the player-only press. */
public final class ArcaneSenseToggles {
    private static final String TAG="tensura_aci_arcane_sense";
    public static final String NIGHT_INVESTIGATOR="com.github.hvnbael.trnightmare.ability.skill.unique.InvestigatorSkill",
        NIGHT_FAUST="com.github.hvnbael.trnightmare.ability.skill.ultimate.FaustSkill",
        NIGHT_NYARLA="com.github.hvnbael.trnightmare.ability.skill.ultimate.NyarlathotepSkill";
    private static final ResourceLocation PRESENCE=TensuraGlobalAttributeIds.PRESENCE_SENSE;
    private static final ResourceLocation CHANT=TensuraGlobalAttributeIds.CHANT_SPEED;
    private static final ResourceLocation SOUND=ResourceLocation.parse("tensura:sound_sense"),
        HEAT=ResourceLocation.parse("tensura:heat_sense"),BLOCK=ResourceLocation.parse("tensura:block_sense");
    private static final double SENSE_TICK_MP=25D, PHASER_TICK_MP=50D;
    public static final String MYSTIC_PHASER="io.github.Memoires.mysticism.ability.skill.unique.PhaserSkill";
    public interface BasePresenceWoven {}
    public interface PhaserWoven {}
    public interface UniversalWoven {}
    public interface PetalsSenseWoven {}
    public interface AnalystWoven {}
    public interface NightmareSenseWoven {}
    private static final ResourceLocation FATE_KEY=ResourceLocation.parse("trnightmare:fortuna_fates");
    private static final ResourceLocation FATE_SPEED=ResourceLocation.parse("trnightmare:fortuna_thought");
    private static final ResourceLocation AZ_LEARN=ResourceLocation.parse("trnightmare:azazel_thought_magic_learn");
    private static final ResourceLocation AZ_MASTER=ResourceLocation.parse("trnightmare:azazel_thought_magic_master");
    private static final ResourceLocation CLAW=ResourceLocation.parse("trnightmare:divide_dragons_claw");
    private static final ResourceLocation EYE_CRIT=ResourceLocation.parse("trnightmare:bestia_blazing_eye");
    private static final ResourceLocation ACCEL=ResourceLocation.parse("trarcane:investigator_acceleration");
    private static final ResourceLocation INVESTIGATOR_DODGE=ResourceLocation.parse("trnightmare:investigator_dodge"),
        FAUST_DODGE=ResourceLocation.parse("trnightmare:faust_dodge"),
        NYARLA_DODGE=ResourceLocation.parse("trnightmare:nyarla_dodge");
    private enum Route {
        INVESTIGATOR("investigator","InvestigatorSkill",3,4),
        EYE("milim_eye","MilimEyeSkill",2,6),
        SAGE("great_sage","GreatSageSkill",3,2,true),
        SEEKER("seeker","SeekerSkill",1,2,true),
        SUPPRESSOR("suppressor","SuppressorSkill",3,2,true),
        GODWOLF("tensura:godwolf_sense",1,"io.github.manasmods.tensura.ability.skill.extra.GodwolfSenseSkill",0D),
        HEAVENLY("tensura:heavenly_eye",1,"io.github.manasmods.tensura.ability.skill.extra.HeavenlyEyeSkill",0D),
        TRUTH("tensura:eye_of_truth",1,"io.github.manasmods.tensura.ability.skill.intrinsic.EyeOfTruthSkill",0D),
        UNIVERSAL("universal_perception","UniversalPerceptionSkill",1,3,true),
        PROCESSOR("trvirtuoso:processor",2,"com.github.lucifel.trvirtuoso.ability.skills.unique.ProcessorSkill",2D),
        ENIGMA("enigma",2,"EnigmaSkill",true),
        PERFECT_ENIGMA("perfect_enigma",3,"PerfectEnigmaSkill",true),
        EAR("dragon_ear","DragonEarSkill",1,30,true),
        THERMAL("sense_heat_source","SenseHeatSourceSkill",1,20,true),
        ANALYST("analyst","AnalystSkill",2,2,true),
        OBSERVER("observer","ObserverSkill",2,20,true),
        NIGHT_INQUIRY("investigator","InvestigatorSkill",4,3D,"unique"),
        FAUST_SENSE("faust","FaustSkill",5,4D,"ultimate"),
        NYARLA_SENSE("nyarlathotep","NyarlathotepSkill",6,5D,"ultimate"),
        KNOWLEDGE("raphael_knowledge","RaphaelSkill",6),
        WISDOM("raphael_wisdom","RaphaelWisdomSkill",7),
        YELLOW("king_in_yellow","KingInYellowSkill",5),
        MOON("tsukiyomi","TsukiyomiSkill",6),
        STAR_WIND("hastur","HasturSkill",3),
        SAMAEL("samael","SamaelSkill",6),
        CRASHER(2,"crasher","CrasherSkill"),
        SPIRITUALIST(3,"spiritualist","SpiritualistSkill"),
        HARBINGER(2,"victorious_harbinger","VictoriousHarbingerSkill"),
        PHASER(4,"phaser","PhaserSkill"),
        SCORCH("acceleration",3,"AccelerationSkill"),
        ELEMENTS("elementalist",2,"ElementalistSkill"),
        ENVY("envy","EnvySkill",2,0,true),
        BESTIA("bestia_lustitia",4,"BestiaLustitiaSkill"),
        DIVIDE("divide",1,"DivideSkill"),
        SUSANOO("susanoo","SusanooSkill",2),
        FATES("fortuna","FortunaSkill",3),
        AZAZEL("azazel","AzazelSkill",7),
        CULTIVATOR(1,"cultivator","CultivatorSkill"),
        REDUCER(2,"reducer","ReducerSkill"),
        COMMANDER("commander","CommanderSkill",3,0,true);
        boolean nightmareSense(){return this==NIGHT_INQUIRY||this==FAUST_SENSE||this==NYARLA_SENSE;}
        ResourceLocation senseKey(){return this==NIGHT_INQUIRY?INVESTIGATOR_DODGE:this==FAUST_SENSE?FAUST_DODGE:NYARLA_DODGE;}
        Route(String path,String type,int modes,double amount,String folder){
            id=ResourceLocation.parse("trnightmare:"+path);
            owner="com.github.hvnbael.trnightmare.ability.skill."+folder+"."+type;
            this.modes=modes;this.amount=amount;core=true;
        }
        Route(String fullId,int count,String provider,double bonus){
            id=ResourceLocation.parse(fullId);modes=count;owner=provider;amount=bonus;core=true;
        }
        boolean petals(){return this==ENIGMA||this==PERFECT_ENIGMA;}
        boolean perception(){return this==UNIVERSAL||petals();}
        Route(String path,int modes,String type,boolean petals){
            id=ResourceLocation.parse("petals:"+path);owner="org.petalsdereincarnation.petals.ability.skill.unique."+type;
            this.modes=modes;amount=3;core=true;
        }
        boolean economy(){return this==CULTIVATOR||this==REDUCER;}
        boolean personalSense(){return this==GODWOLF||this==HEAVENLY||this==TRUTH;}
        boolean exactTransient(){return personalSense()||nightmareSense()||this==PHASER;}
        boolean advancedThought(){return this==FATES||this==AZAZEL;}
        boolean duel(){return this==DIVIDE||this==ENVY||this==BESTIA||this==SUSANOO;}
        boolean elemental(){return this==PROCESSOR||this==REDUCER||this==SCORCH||this==ELEMENTS;}
        Route(String path,int modes,String type){
            id=ResourceLocation.parse("trnightmare:"+path);
            owner="com.github.hvnbael.trnightmare.ability.skill.unique."+type;
            this.modes=modes;amount=0;core=true;
        }
        Route(int modes,String path,String type){
            id=ResourceLocation.parse("mysticism:"+path);
            owner="io.github.Memoires.mysticism.ability.skill.unique."+type;
            this.modes=modes;amount=0;core=true;
        }
        boolean mystic(){return this==CRASHER||this==SPIRITUALIST||this==HARBINGER;}
        boolean acceleration(){return this==COMMANDER||advancedThought()||mystic()||this==YELLOW||this==MOON||this==STAR_WIND||this==SAMAEL;}
        ResourceLocation accelerationKey(){return switch(this){
            case MOON -> MOON_KEY;
            case STAR_WIND -> WIND_KEY;
            case SAMAEL -> POISON_KEY;
            default -> id;
        };}
        boolean raphael(){return this==KNOWLEDGE||this==WISDOM;}
        Route(String path,String type,int modes){
            id=ResourceLocation.parse("trnightmare:"+path);
            owner="com.github.hvnbael.trnightmare.ability.skill.ultimate."+type;
            this.modes=modes;amount=4;core=true;
        }
        boolean radius(){return this==EAR||this==THERMAL;}
        final ResourceLocation id;final String owner;final int modes;final double amount;final boolean core;
        Route(String id,String owner,int modes,double amount){this(id,owner,modes,amount,false);}
        Route(String id,String owner,int modes,double amount,boolean core){
            this.id=ResourceLocation.parse((core?"tensura:":"trarcane:")+id);
            this.owner=(core?("dragon_ear".equals(id)?"io.github.manasmods.tensura.ability.skill.intrinsic.":("universal_perception".equals(id)||"sense_heat_source".equals(id))?"io.github.manasmods.tensura.ability.skill.extra.":"io.github.manasmods.tensura.ability.skill.unique."):"org.adiris.trarcane.ability.skill.unique.")+owner;
            this.modes=modes;this.amount=amount;this.core=core;
        }
    }
    private static final class Stack {
        static final boolean TRUSTED=exact();
        private static boolean exact(){
            try{return StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matches()
                &&NightmareDiscovery.hasDigest("trarcane","95244f59c6b0e6848527d9f2123ba3dd454488a5e659c5c9f6a7dada14b7b6d6");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError e){return false;}
        }
    }
    private static final class CoreStack{
        static final boolean TRUSTED=OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static final ResourceLocation PROC_KEY=ResourceLocation.parse("trvirtuoso:processor_acceleration");
    private static final ResourceLocation NIGHT_PROCESSOR=ResourceLocation.parse("trnightmare:processor");
    private static final class VirtuosoPin{
        static final boolean MATCH=match();
        private static boolean match(){
            try{return CoreStack.TRUSTED&&NightmareDiscovery.hasDigest("trvirtuoso",
                "2b8f158f2fdb92c88436edd9ec03d156d5ff1d520d168660fa4ca270249d3bbb");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError e){return false;}
        }
    }
    private static final class PetalsPin{
        static final boolean MATCH=match();
        private static boolean match(){
            try{return CoreStack.TRUSTED&&NightmareDiscovery.hasDigest("petalsdereincarnation_tensura_addon",
                "8cb31faa8d514f5d04b5ded344ba2571616e4d0fbc419e52076b34f75231ce16");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError e){return false;}
        }
    }
    private static final class NightmareSensePin{
        static final boolean MATCH=match();
        private static boolean match(){
            try{return CoreStack.TRUSTED&&NightmareDiscovery.hasDigest("trnightmare",
                "46b7164fdbbc01e3261d85f8fd967133ae0f9ac3aa4bb1e479c797ae85db0fd0");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError unsupported){return false;}
        }
    }
    private static boolean trusted(Route r){return r!=null&&(r.personalSense()?VerifiedLanes.resistanceProfile():r==Route.PROCESSOR?VirtuosoPin.MATCH:r.nightmareSense()?NightmareSensePin.MATCH:r.petals()?PetalsPin.MATCH:r==Route.PHASER?CoreStack.TRUSTED&&MysticPin.MATCH:r.core?CoreStack.TRUSTED:Stack.TRUSTED);}
    private record Stat(AttributeInstance a,ResourceLocation key){
        AttributeModifier mod(){return a==null?null:a.getModifier(key);}
    }
    // Both variants write the same provider key, distinct from either registry ID.
    private static final ResourceLocation RAPHAEL=ResourceLocation.parse("trnightmare:raphael");
    private static final ResourceLocation WIND_KEY=ResourceLocation.parse("trnightmare:hastur_thought_accel"),
        POISON_KEY=ResourceLocation.parse("trnightmare:deadly_poison_thought_accel"),
        POISON_SKILL=ResourceLocation.parse("trnightmare:deadly_poison");
    private static final ResourceLocation MOON_KEY=ResourceLocation.parse("trnightmare:tsukiyomi_attribute");
    private static final ResourceLocation SCORCH_KEY=ResourceLocation.parse("trnightmare:acceleration_scorching_flames"),
        ELEMENTS_KEY=ResourceLocation.parse("trnightmare:elementalist_passive_boost");
    private static Stat[] stats(Mob a,Route r){
        if(r.personalSense()){
            var presence=new Stat(a.getAttribute(TensuraAttributes.PRESENCE_SENSE),PRESENCE);
            return r==Route.HEAVENLY?new Stat[]{presence,new Stat(a.getAttribute(TensuraAttributes.DODGE_NEGATE_CHANCE),r.id)}:new Stat[]{presence};
        }
        if(r.nightmareSense()){
            var p=new Stat(a.getAttribute(TensuraAttributes.PRESENCE_SENSE),PRESENCE);
            var radius=new Stat(a.getAttribute(TensuraAttributes.PRESENCE_SENSE_RADIUS),r.senseKey());
            if(r==Route.NYARLA_SENSE){
                var k=TensuraGlobalAttributeIds.ELEMENTAL_BOOST;
                return new Stat[]{p,radius,new Stat(a.getAttribute(TensuraAttributes.LIGHTNING_BOOST),k),
                    new Stat(a.getAttribute(TensuraAttributes.WATER_BOOST),k),new Stat(a.getAttribute(TensuraAttributes.SPACE_BOOST),k),
                    new Stat(a.getAttribute(TensuraAttributes.WIND_BOOST),k)};
            }
            var k=r.senseKey();
            return new Stat[]{p,radius,new Stat(a.getAttribute(TensuraAttributes.AUTO_MELEE_DODGE_CHANCE),k),
                new Stat(a.getAttribute(TensuraAttributes.AUTO_PROJECTILE_DODGE_CHANCE),k),
                new Stat(a.getAttribute(TensuraAttributes.DODGE_NEGATE_CHANCE),k),
                new Stat(a.getAttribute(ManasCoreAttributes.CRITICAL_ATTACK_CHANCE),k)};
        }
        // Native off removes both keys even on an unmastered user. Capture
        // the vacant second key too, so foreign writes prevent native removal.
        if(r==Route.PROCESSOR)return new Stat[]{
            new Stat(a.getAttribute(TensuraAttributes.CHANT_SPEED),PROC_KEY),
            new Stat(a.getAttribute(TensuraAttributes.DODGE_INVULNERABILITY),PROC_KEY)};
        if(r==Route.SCORCH)return new Stat[]{new Stat(a.getAttribute(TensuraAttributes.FLAME_BOOST),SCORCH_KEY)};
        if(r==Route.ELEMENTS)return new Stat[]{
            new Stat(a.getAttribute(TensuraAttributes.FLAME_BOOST),ELEMENTS_KEY),
            new Stat(a.getAttribute(TensuraAttributes.EARTH_BOOST),ELEMENTS_KEY),
            new Stat(a.getAttribute(TensuraAttributes.SPACE_BOOST),ELEMENTS_KEY),
            new Stat(a.getAttribute(TensuraAttributes.WATER_BOOST),ELEMENTS_KEY),
            new Stat(a.getAttribute(TensuraAttributes.WIND_BOOST),ELEMENTS_KEY),
            new Stat(a.getAttribute(TensuraAttributes.LIGHT_BOOST),ELEMENTS_KEY),
            new Stat(a.getAttribute(TensuraAttributes.DARKNESS_BOOST),ELEMENTS_KEY),
            new Stat(a.getAttribute(TensuraAttributes.LIGHTNING_BOOST),ELEMENTS_KEY)};
        if(r==Route.PHASER)return new Stat[]{
            new Stat(a.getAttribute(TensuraAttributes.PRESENCE_SENSE),PRESENCE),
            new Stat(a.getAttribute(Attributes.MOVEMENT_SPEED),r.id),
            new Stat(a.getAttribute(Attributes.ATTACK_SPEED),r.id)};
        if(r==Route.HARBINGER)return new Stat[]{new Stat(a.getAttribute(Attributes.ATTACK_SPEED),r.id)};
        if(r==Route.SPIRITUALIST)return new Stat[]{
            new Stat(a.getAttribute(Attributes.MOVEMENT_SPEED),r.id),
            new Stat(a.getAttribute(Attributes.ATTACK_SPEED),r.id),
            new Stat(a.getAttribute(TensuraAttributes.CHANT_SPEED),CHANT)};
        if(r==Route.CULTIVATOR)return new Stat[]{new Stat(a.getAttribute(TensuraAttributes.MAGICULE_GAIN),r.id)};
        if(r==Route.REDUCER)return new Stat[]{new Stat(a.getAttribute(TensuraAttributes.MAGIC_COST_MULTIPLIER),r.id)};
        if(r==Route.COMMANDER)return new Stat[]{
            new Stat(a.getAttribute(Attributes.MOVEMENT_SPEED),r.id),
            new Stat(a.getAttribute(Attributes.ATTACK_SPEED),r.id),
            new Stat(a.getAttribute(TensuraAttributes.CHANT_SPEED),CHANT),
            new Stat(a.getAttribute(TensuraAttributes.RESISTANCE_DEGRADATION),r.id),
            new Stat(a.getAttribute(TensuraAttributes.AUTO_MELEE_DODGE_CHANCE),r.id),
            new Stat(a.getAttribute(TensuraAttributes.AUTO_PROJECTILE_DODGE_CHANCE),r.id),
            new Stat(a.getAttribute(TensuraAttributes.DODGE_NEGATE_CHANCE),r.id)};
        if(r==Route.FATES)return new Stat[]{
            new Stat(a.getAttribute(Attributes.MOVEMENT_SPEED),FATE_SPEED),
            new Stat(a.getAttribute(Attributes.ATTACK_SPEED),FATE_SPEED),
            new Stat(a.getAttribute(TensuraAttributes.ABILITY_LEARNING_GAIN),FATE_KEY),
            new Stat(a.getAttribute(TensuraAttributes.ABILITY_MASTERY_GAIN),FATE_KEY),
            new Stat(a.getAttribute(TensuraAttributes.AUTO_MELEE_DODGE_CHANCE),FATE_KEY),
            new Stat(a.getAttribute(TensuraAttributes.AUTO_PROJECTILE_DODGE_CHANCE),FATE_KEY),
            new Stat(a.getAttribute(TensuraAttributes.DODGE_NEGATE_CHANCE),FATE_KEY),
            new Stat(a.getAttribute(ManasCoreAttributes.CRITICAL_ATTACK_CHANCE),FATE_KEY),
            new Stat(a.getAttribute(TensuraAttributes.RESISTANCE_DEGRADATION),FATE_KEY)};
        if(r==Route.AZAZEL)return new Stat[]{
            new Stat(a.getAttribute(Attributes.MOVEMENT_SPEED),r.id),
            new Stat(a.getAttribute(Attributes.ATTACK_SPEED),r.id),
            new Stat(a.getAttribute(TensuraAttributes.ABILITY_LEARNING_GAIN),AZ_LEARN),
            new Stat(a.getAttribute(TensuraAttributes.ABILITY_MASTERY_GAIN),AZ_MASTER),
            new Stat(a.getAttribute(TensuraAttributes.CHANT_SPEED),r.id),
            new Stat(a.getAttribute(TensuraAttributes.DODGE_INVULNERABILITY),r.id)};
        if(r==Route.STAR_WIND)return new Stat[]{
            new Stat(a.getAttribute(Attributes.MOVEMENT_SPEED),WIND_KEY),
            new Stat(a.getAttribute(Attributes.ATTACK_SPEED),WIND_KEY),
            new Stat(a.getAttribute(TensuraAttributes.CHANT_SPEED),WIND_KEY)};
        if(r.acceleration())return new Stat[]{
            new Stat(a.getAttribute(Attributes.MOVEMENT_SPEED),r.accelerationKey()),
            new Stat(a.getAttribute(Attributes.ATTACK_SPEED),r.accelerationKey())};
        if(r.raphael())return new Stat[]{
            new Stat(a.getAttribute(TensuraAttributes.CHANT_SPEED),CHANT),
            new Stat(a.getAttribute(Attributes.MOVEMENT_SPEED),RAPHAEL),
            new Stat(a.getAttribute(Attributes.ATTACK_SPEED),RAPHAEL),
            new Stat(a.getAttribute(TensuraAttributes.ABILITY_LEARNING_GAIN),RAPHAEL),
            new Stat(a.getAttribute(TensuraAttributes.ABILITY_MASTERY_GAIN),RAPHAEL)};
        if(r==Route.EAR)return new Stat[]{new Stat(a.getAttribute(TensuraAttributes.PRESENCE_SENSE_RADIUS),SOUND)};
        if(r==Route.THERMAL)return new Stat[]{new Stat(a.getAttribute(TensuraAttributes.HEAT_SENSE_RADIUS),HEAT)};
        if(r==Route.DIVIDE)return new Stat[]{new Stat(a.getAttribute(Attributes.ATTACK_DAMAGE),CLAW)};
        if(r==Route.BESTIA)return new Stat[]{new Stat(a.getAttribute(ManasCoreAttributes.CRITICAL_ATTACK_CHANCE),EYE_CRIT)};
        if(r==Route.SUSANOO)return new Stat[]{
            new Stat(a.getAttribute(TensuraAttributes.RESISTANCE_DEGRADATION),r.id),
            new Stat(a.getAttribute(ManasCoreAttributes.CRITICAL_ATTACK_CHANCE),r.id),
            new Stat(a.getAttribute(TensuraAttributes.DODGE_NEGATE_CHANCE),r.id),
            new Stat(a.getAttribute(TensuraAttributes.ABILITY_LEARNING_GAIN),r.id),
            new Stat(a.getAttribute(TensuraAttributes.ABILITY_MASTERY_GAIN),r.id)};
        if(r==Route.ENVY||r==Route.OBSERVER)return new Stat[]{new Stat(a.getAttribute(TensuraAttributes.AUTO_MELEE_DODGE_CHANCE),r.id),
            new Stat(a.getAttribute(TensuraAttributes.AUTO_PROJECTILE_DODGE_CHANCE),r.id)};
        if(r.perception())return new Stat[]{
            new Stat(a.getAttribute(TensuraAttributes.PRESENCE_SENSE),PRESENCE),
            new Stat(a.getAttribute(TensuraAttributes.PRESENCE_SENSE_RADIUS),Route.UNIVERSAL.id),
            new Stat(a.getAttribute(TensuraAttributes.PRESENCE_SENSE_RADIUS),SOUND),
            new Stat(a.getAttribute(TensuraAttributes.HEAT_SENSE_RADIUS),HEAT)
        };
        if(r.core){
            var common=new Stat[]{new Stat(a.getAttribute(TensuraAttributes.CHANT_SPEED),CHANT),
                new Stat(a.getAttribute(Attributes.MOVEMENT_SPEED),r.id),new Stat(a.getAttribute(Attributes.ATTACK_SPEED),r.id)};
            if(r!=Route.SAGE&&r!=Route.ANALYST)return common;
            return new Stat[]{common[0],common[1],common[2],new Stat(a.getAttribute(TensuraAttributes.ABILITY_LEARNING_GAIN),r.id),
                new Stat(a.getAttribute(TensuraAttributes.ABILITY_MASTERY_GAIN),r.id)};
        }
        var s=new Stat(a.getAttribute(TensuraAttributes.PRESENCE_SENSE),PRESENCE);
        if(r==Route.EYE)return new Stat[]{s};
        return new Stat[]{s,new Stat(a.getAttribute(Attributes.MOVEMENT_SPEED),ACCEL),
            new Stat(a.getAttribute(Attributes.ATTACK_SPEED),ACCEL),new Stat(a.getAttribute(TensuraAttributes.CHANT_SPEED),ACCEL),
            new Stat(a.getAttribute(TensuraAttributes.DODGE_INVULNERABILITY),ACCEL)};
    }
    private static final class Lease {
        final Route route;final WeakReference<Mob> actor;final WeakReference<Mob> foe;final WeakReference<ManasSkillInstance> ability;
        WeakReference<ManasSkillInstance> lance;
        final long until;AttributeModifier[] captured,installed;boolean finishOnReturn,universalBilled;int universalLastAttempt=Integer.MIN_VALUE;long universalDue=Long.MAX_VALUE;
        Lease(Route r,Mob a,Mob t,ManasSkillInstance i,long until){
            route=r;actor=new WeakReference<>(a);foe=new WeakReference<>(t);ability=new WeakReference<>(i);this.until=until;
            if((r==Route.UNIVERSAL||r==Route.PHASER)&&a.level() instanceof ServerLevel w)
                universalDue=w.getGameTime()+100-Math.floorMod(w.getServer().getTickCount(),100);
        }
    }
    private static final Map<Mob,Lease> ACTIVE=new WeakHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final Map<ManasSkillInstance,Lease> OBSERVED=new WeakHashMap<>();
    private static final ThreadLocal<Lease> NATIVE=new ThreadLocal<>(), SIMPLE_SENSE=new ThreadLocal<>();
    private enum PhaserPart { THOUGHT_ON,THOUGHT_OFF,PRESENCE_ON,PRESENCE_OFF }
    private record PhaserWrite(Lease lease,PhaserPart part){}
    private static final ThreadLocal<PhaserWrite> PHASER_WRITE=new ThreadLocal<>();
    private static final ThreadLocal<Lease> PHASER_TICK=new ThreadLocal<>();
    private static Route route(ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof Skill sk))return null;
        for(var r:Route.values())if(r.id.equals(i.getSkillId())&&r.owner.equals(sk.getClass().getName())&&r.modes==i.getModes()&&(!r.personalSense()||sk instanceof BasePresenceWoven)&&(!r.nightmareSense()||sk instanceof NightmareSenseWoven)&&(r!=Route.UNIVERSAL||sk instanceof UniversalWoven)&&(!r.petals()||sk instanceof PetalsSenseWoven)&&(r!=Route.ANALYST||sk instanceof AnalystWoven)&&(r!=Route.PHASER||sk instanceof PhaserWoven))return r;
        return null;
    }
    private static boolean available(Route r){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&trusted(r)
            &&(r.personalSense()?Settings.basePresenceStances:r==Route.PROCESSOR?Settings.scopedVirtuosoChant:r.nightmareSense()?Settings.scopedNightmareSenses:r.petals()?Settings.petalsSenses:r==Route.PHASER?Settings.mysticPhaser:r==Route.COMMANDER?Settings.commanderStance:r.economy()?Settings.mysticEconomy&&MysticPin.MATCH:r.advancedThought()?Settings.advancedThought:r==Route.DIVIDE?Settings.scopedDivideClaw:r.duel()?(r==Route.ENVY?Settings.envyGuard:Settings.nightmareDuel):r.elemental()?Settings.lanceBoosts:r.mystic()?Settings.mysticCombatStances&&MysticPin.MATCH:r.acceleration()?Settings.nightmareAcceleration:r.raphael()?Settings.raphaelThought:r==Route.OBSERVER?Settings.coreScopedDodge:r==Route.ANALYST?Settings.masteredAnalyst:r.radius()?Settings.coreRadiusSenses:r==Route.UNIVERSAL?Settings.coreUniversalSense:r.core?Settings.coreThoughtStances:Settings.arcaneSenseToggles);
    }
    static boolean offersUniversal(ManasSkillInstance i){return route(i)==Route.UNIVERSAL&&available(Route.UNIVERSAL);}
    private static boolean universalConfig(Mob a,ManasSkillInstance i){
        var c=ConfigRegistry.getConfig(ExtraSkillConfig.class).UniversalPerception;var skill=(Skill)i.getSkill();
        return c!=null&&c.presenceSense==3D&&c.presenceRadius==20D&&c.heatRadius==30D&&c.magiculeCost==SENSE_TICK_MP
            &&skill.getMagiculeCost(a,i,0)==SENSE_TICK_MP&&skill.getAuraCost(a,i,0)==0;
    }
    private static boolean petalsConfig(Mob a,ManasSkillInstance i){
        var c=ConfigRegistry.getConfig(ExtraSkillConfig.class).UniversalPerception;
        var skill=(Skill)i.getSkill();
        if(c==null||c.presenceSense!=3D||c.presenceRadius!=20D||c.heatRadius!=30D
                ||skill.getMagiculeCost(a,i,0)!=0||skill.getAuraCost(a,i,0)!=0
                ||i.getTag()!=null&&i.getTag().getBoolean("CancelBlockSense"))return false;
        return true;
    }
    private static boolean phaserReady(Mob a,Mob t,SkillStorage b,ManasSkillInstance i){
        if(!i.isMastered(a)||i.getMastery()!=i.getMaxMastery()||!a.onGround()||a.isInLiquid()||t.isInLiquid()
            ||a.isAlliedTo(t)||t.isAlliedTo(a)||NativeOrigins.changing(t)||TensuraStorages.getPlayerDataFrom(a)!=null
            ||!b.getHeldSkills().isEmpty()||b.getLearnedSkills().size()>128
            ||b.getLearnedSkills().stream().anyMatch(o->o!=i&&o.isToggled()))return false;
        var st=i.getTag();
        if(st!=null&&(st.getBoolean("IntangibilityActive")||st.getBoolean("MasteryToggle")||st.getBoolean("PassiveRunning")))return false;
        for(int mode=0;mode<i.getModes();mode++)if(i.onCoolDown(mode))return false;
        var slots=TensuraStorages.getAbilityFrom(a);
        if(slots==null||slots.getAbilitySlots(slots.getActivePreset()).stream().anyMatch(s->s!=null&&s.getSkill()==i.getSkill()))return false;
        try{
            var tcfg=ConfigRegistry.getConfig(ExtraSkillConfig.class).ThoughtAcceleration;
            var field=i.getSkill().getClass().getDeclaredField("CONFIG");
            if(tcfg==null||tcfg.movementSpeedMastered!=.02D||tcfg.attackSpeedMastered!=.4D||!field.trySetAccessible())return false;
            var c=field.get(null);
            return c!=null&&c.getClass().getField("presenceSense").getDouble(c)==2D
                &&c.getClass().getField("eyeOfInsightCost").getDouble(c)==PHASER_TICK_MP;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean phaserBudget(Mob a){
        return tickBudget(a,PHASER_TICK_MP);
    }
    private static boolean universalBudget(Mob a){
        return tickBudget(a,SENSE_TICK_MP);
    }
    private static boolean tickBudget(Mob a,double price){
        if(!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=price+Math.max(1D,max*.1D);
    }
    // Native toggle only. Never simulate Dragon Ear held training or Heat Source block-sense input.
    private static boolean radiusReady(Route r,Mob a,Mob t,ManasSkillInstance i){
        if(!t.isInvisible()&&!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT)))return false;
        var sk=(Skill)i.getSkill();
        if(sk.getMagiculeCost(a,i,0)!=0||sk.getAuraCost(a,i,0)!=0||a.isAlliedTo(t)||t.isAlliedTo(a)
                ||NativeOrigins.changing(t)||TensuraStorages.getPlayerDataFrom(a)!=null)return false;
        var stat=stats(a,r)[0];
        if(stat.a==null||!Double.isFinite(stat.a.getValue()))return false;
        if(r==Route.EAR)return ConfigRegistry.getConfig(io.github.manasmods.tensura.config.ability.skill.IntrinsicSkillConfig.class)
            .DragonEar.bonusRadius==30;
        return ConfigRegistry.getConfig(ExtraSkillConfig.class).SenseHeatSource.heatRadius==20D
            &&stat.a.getModifier(BLOCK)==null&&(i.getTag()==null||!i.getTag().getBoolean("CancelBlockSense"));
    }
    // Already mastered only: native Analyst.canTick then declines mastery progression.
    // Never enter either appraisal input or invoke onSkillMastered (Law Manipulation).
    private static boolean analystReady(Mob a,Mob t,ManasSkillInstance i){
        if(!i.isMastered(a)||i.getMaxMastery()<=0||i.getMastery()!=i.getMaxMastery()||i.canTick(a)||i.onCoolDown(0)||i.onCoolDown(1)||NativeOrigins.changing(t)
            ||a.isAlliedTo(t)||t.isAlliedTo(a)||TensuraStorages.getPlayerDataFrom(a)!=null)return false;
        var sk=(Skill)i.getSkill();
        var cfg=ConfigRegistry.getConfig(io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig.class).Analyst;
        var speed=ConfigRegistry.getConfig(ExtraSkillConfig.class).ThoughtAcceleration;
        return cfg.chantSpeed==2&&cfg.learningPoint==2&&cfg.masteryPoint==2
            &&speed.movementSpeedMastered==.02&&speed.attackSpeedMastered==.4
            &&sk.getMagiculeCost(a,i,0)==0&&sk.getAuraCost(a,i,0)==0;
    }
    private static boolean observerReady(Mob a,Mob t,ManasSkillInstance i){
        var c=ConfigRegistry.getConfig(io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig.class).Observer;
        return c!=null&&c.meleeDodge==20D&&c.projectileDodge==100D&&!i.canTick(a)
            &&!NativeOrigins.changing(t)&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)
            &&a.canAttack(t)&&t.canAttack(a)&&a.getHealth()>0
            &&TensuraStorages.getPlayerDataFrom(a)==null;
    }
    private static boolean linked(CompoundTag tag){
        if(tag==null)return false;
        for(String key:tag.getAllKeys()){
            String k=key.toLowerCase(java.util.Locale.ROOT);
            if(k.contains("raphael")||k.contains("ego_body")||k.contains("alternative_parallel_clone"))return true;
        }
        return false;
    }
    private static final class RaphaelProvider {
        static boolean ready(Mob a){
            var cfg=ConfigRegistry.getConfig(com.github.hvnbael.trnightmare.config.ability.skill.NightmareUltSkillConfig.class).Raphael;
            var speed=ConfigRegistry.getConfig(ExtraSkillConfig.class).ThoughtAcceleration;
            return cfg.chantSpeed==4&&cfg.learningPoint==24&&cfg.masteryPoint==24
                &&speed.movementSpeedMastered==.02&&speed.attackSpeedMastered==.4
                &&!com.github.hvnbael.trnightmare.ability.skill.ultimate.RaphaelSkill.isEgoSlotPassiveActive(a);
        }
    }
    private static boolean raphaelReady(Route r,Mob a,Mob t,SkillStorage b,ManasSkillInstance i){
        if(!i.isMastered(a)||a.isAlliedTo(t)||t.isAlliedTo(a)||NativeOrigins.changing(t)
                ||TensuraStorages.getPlayerDataFrom(a)!=null||linked(a.getPersistentData())||linked(i.getTag())
                ||b.getSkill((r==Route.WISDOM?Route.KNOWLEDGE:Route.WISDOM).id).isPresent()
                ||!b.getHeldSkills().isEmpty()||b.getLearnedSkills().size()>128
                ||b.getLearnedSkills().stream().anyMatch(other->other!=i&&other.isToggled()))return false;
        for(int mode=0;mode<r.modes;mode++)if(i.onCoolDown(mode))return false;
        try{
            var sk=(Skill)i.getSkill();
            return sk.getMagiculeCost(a,i,0)==0&&sk.getAuraCost(a,i,0)==0&&RaphaelProvider.ready(a);
        }catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static final class MysticPin {
        static final boolean MATCH=pin();
        static boolean pin(){
            try{return NightmareDiscovery.hasDigest("mysticism","61e98fe4666cb2baa35396dca7d4e1bb7e41069f2ddfc4af9799b2bb5eb442d3");}
            catch(java.io.IOException|java.security.GeneralSecurityException|RuntimeException|LinkageError e){return false;}
        }
    }
    private static final class FateProvider {
        static boolean defaultsMatch(){
            try{
                var c=ConfigRegistry.getConfig(com.github.hvnbael.trnightmare.config.ability.skill.NightmareUltSkillConfig.class).Fortuna;
                return c.fatesLearning==8&&c.fatesMastery==8&&c.fatesDodge==50&&c.fatesDodgeNegate==75;
            }catch(RuntimeException|LinkageError missing){return false;}
        }
    }
    private static final class WindProvider {
        static boolean ready(){
            var c=ConfigRegistry.getConfig(com.github.hvnbael.trnightmare.config.ability.skill.NightmareUltSkillConfig.class).Hastur;
            return c.chantSpeedBonus==2&&c.movementSpeedMastered==.04&&c.attackSpeedMastered==.6;
        }
    }
    // Native ThoughtAccelerationSkill or Hastur's own three modifiers. No press input:
    // Tsukiyomi mode 0 is Kill, whose quote is only a conservative admission floor here.
    private static boolean accelerationReady(Route r,Mob a,Mob t,SkillStorage b,ManasSkillInstance i){
        if(!i.isMastered(a)||a.isAlliedTo(t)||t.isAlliedTo(a)||NativeOrigins.changing(t)
            ||TensuraStorages.getPlayerDataFrom(a)!=null||!b.getHeldSkills().isEmpty()
            ||b.getLearnedSkills().size()>128||b.getLearnedSkills().stream().anyMatch(o->o!=i&&o.isToggled())
            ||r==Route.MOON&&i.getTag()!=null&&i.getTag().getBoolean("eyeOfMoon"))return false;
        for(int mode=0;mode<r.modes;mode++)if(i.onCoolDown(mode))return false;
        if(r==Route.COMMANDER){
            if(!duelReady(r,a,t,i)||i.getMastery()!=i.getMaxMastery())return false;
            var c=ConfigRegistry.getConfig(io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig.class).Commander;
            if(c.chantSpeed!=2||c.meleeDodge!=10||c.projectileDodge!=10||c.dodgeNegation!=50
                ||c.inspireRadius!=30||!(a.level() instanceof ServerLevel w))return false;
            // Leave native Inspiration entirely to Commander.onTick. Its own allied
            // subordinate and caster UUID checks select recipients. Never issue orders.
            var box=a.getBoundingBox().inflate(c.inspireRadius);
            if(!w.getWorldBorder().isWithinBounds(box)||!w.hasChunksAt(
                net.minecraft.core.BlockPos.containing(box.minX,box.minY,box.minZ),
                net.minecraft.core.BlockPos.containing(box.maxX,box.maxY,box.maxZ)))return false;
        }
        // Neither an ongoing domain nor an inner-world session belongs to this lane.
        if(r.advancedThought()){
            if(!duelReady(r,a,t,i)||i.getMastery()!=i.getMaxMastery())return false;
            var state=i.getTag();
            if(state!=null&&state.getAllKeys().stream().anyMatch(k->!TAG.equals(k)))return false;
            if(r==Route.FATES&&!FateProvider.defaultsMatch())return false;
        }
        // Deadly Poison's own toggle uses the same key, including its provider removal hook.
        if(r==Route.SAMAEL&&b.getSkill(POISON_SKILL).isPresent())return false;
        if(r==Route.STAR_WIND){
            if(i.getTag()!=null&&(i.getTag().contains("hastur_apocalypse_held")||i.getTag().contains("hastur_death_storm")))return false;
            try{if(!WindProvider.ready())return false;}
            catch(RuntimeException|LinkageError missing){return false;}
        }
        var speed=ConfigRegistry.getConfig(ExtraSkillConfig.class).ThoughtAcceleration;
        var sk=(Skill)i.getSkill();
        var ep=TensuraStorages.getExistenceFrom(a);
        double mp=sk.getMagiculeCost(a,i,0),ap=sk.getAuraCost(a,i,0);
        return speed.movementSpeedMastered==.02&&speed.attackSpeedMastered==.4&&ep!=null
            &&Double.isFinite(mp)&&mp>=0&&Double.isFinite(ap)&&ap>=0
            &&Double.isFinite(ep.getMagicule())&&ep.getMagicule()>=mp&&Double.isFinite(ep.getAura())&&ep.getAura()>=ap;
    }
    // Do not cast a follow-up here. Bind to a genuinely eligible lance in the ordinary scheduler.
    private static ManasSkillInstance lance(Mob a,Mob t,SkillStorage b,Route r){
        if(!Settings.fieldSalvos||a.distanceToSqr(t)<=16)return null;
        for(var id:java.util.List.of(ProjectileSpells.FIRE_ID,ProjectileSpells.THUNDER_ID)){
            if(r==Route.SCORCH&&!id.equals(ProjectileSpells.FIRE_ID))continue;
            var j=b.getSkill(id).orElse(null);
            if(j==null||j.isSubInstance()||j.isTemporarySkill()||j.shouldRemove()||j.isToggled()
                ||j.onCoolDown(0)||!j.canInteractSkill(a)||!j.canActivateSkill(a,0)||!ProjectileSpells.fieldSalvo(a,j))continue;
            var adapter=ProjectileSpells.adapter(j);
            if(adapter!=null&&adapter.mode()==0&&AciApi.adapters(j).contains(adapter)&&VerifiedLanes.allows(a,j,adapter)
                &&adapter.eligible(a,t,j))return j;
        }
        return null;
    }
    private static boolean economyReady(Route r,Mob a,Mob t,SkillStorage b,ManasSkillInstance i){
        var slots=TensuraStorages.getAbilityFrom(a);
        if(!i.isMastered(a)||i.getMastery()!=i.getMaxMastery()||slots==null||a.isAlliedTo(t)||t.isAlliedTo(a)
            ||NativeOrigins.changing(t)||a.isInvulnerable()||t.isInvulnerable()
            ||slots.getAbilitySlots(slots.getActivePreset()).stream().anyMatch(slot->slot!=null&&slot.getSkill()==i.getSkill())
            ||b.getLearnedSkills().size()>128||b.getLearnedSkills().stream().anyMatch(x->x!=i&&x.isToggled()))return false;
        for(int m=0;m<r.modes;m++)if(i.onCoolDown(m))return false;
        // Reducer's mode-zero quote belongs to the separate Emancipation press.
        // Require the reserve on entry. The toggle never invokes that press.
        if(!i.isToggled()){
            var ep=TensuraStorages.getExistenceFrom(a);
            var skill=(Skill)i.getSkill();
            double mp=skill.getMagiculeCost(a,i,0),ap=skill.getAuraCost(a,i,0);
            if(ep==null||!Double.isFinite(mp)||mp<0||!Double.isFinite(ap)||ap<0
                ||!Double.isFinite(ep.getMagicule())||ep.getMagicule()<mp
                ||!Double.isFinite(ep.getAura())||ep.getAura()<ap)return false;
        }
        return r==Route.CULTIVATOR?b.getHeldSkills().isEmpty():elementalReady(r,a,t,b,i);
    }
    // No allocation or Overclock press. Native Processor charges on press,
    // while its own tick and VMagic casting limit continue independently.
    private static boolean processorReady(Mob a,Mob t,SkillStorage b,ManasSkillInstance i){
        var n=i.getTag();
        if(!Settings.fieldSalvos||i.isMastered(a)||i.getMaxMastery()<=0||i.getMastery()>=i.getMaxMastery()
            ||b.getOwner()!=a||b.getSkill(NIGHT_PROCESSOR).isPresent()||n==null||!n.contains("Allocated",3)
            ||n.getInt("Allocated")!=2||n.contains("Burnout")&&(!n.contains("Burnout",6)||n.getDouble("Burnout")!=0D)
            ||i.onCoolDown(0)||i.onCoolDown(1)||a.isAlliedTo(t)||t.isAlliedTo(a)||a.isInvulnerable()||t.isInvulnerable()
            ||NativeOrigins.changing(t)||StockCastOwnership.blocksAci(t)||TensuraStorages.getPlayerDataFrom(a)!=null
            ||b.getLearnedSkills().size()>128||b.getLearnedSkills().stream().anyMatch(x->x!=i&&x.isToggled())
            ||a.getActiveEffects().stream().anyMatch(e->e.getEffect().unwrapKey()
                .map(k->k.location().getPath().equals("overclock")).orElse(true))
            ||!boundLance(Route.PROCESSOR,a,b))return false;
        var bar=TensuraStorages.getAbilityFrom(a);
        if(bar==null||bar.isAbilityInActivePreset(i.getSkill()))return false;
        var skill=(Skill)i.getSkill();
        if(!"processor.allocate".equals(skill.getModeId(i,0))||!"processor.overclock".equals(skill.getModeId(i,1)))return false;
        try{
            var c=skill.getClass().getField("CONFIG").get(null);
            if(c==null||c.getClass().getField("castBuff").getInt(c)!=2
                ||c.getClass().getField("defaultThreads").getInt(c)!=2)return false;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){return false;}
        if(!i.isToggled()){
            var ep=TensuraStorages.getExistenceFrom(a);
            var speed=a.getAttribute(Attributes.MOVEMENT_SPEED);
            if(ep==null||!Double.isFinite(ep.getMagicule())||ep.getMagicule()<1000D
                ||skill.getMagiculeCost(a,i,0)!=1000D||skill.getAuraCost(a,i,0)!=0D
                ||speed==null||speed.getModifiers().stream().anyMatch(x->x.id().getPath().endsWith("_casting"))
                ||!b.getHeldSkills().isEmpty())return false;
        }
        return true;
    }
    private static boolean elementalReady(Route r,Mob a,Mob t,SkillStorage b,ManasSkillInstance i){
        if(!Settings.fieldSalvos||!i.isMastered(a)||a.isAlliedTo(t)||t.isAlliedTo(a)||NativeOrigins.changing(t)
            ||TensuraStorages.getPlayerDataFrom(a)!=null||b.getLearnedSkills().size()>128
            ||b.getLearnedSkills().stream().anyMatch(o->o!=i&&o.isToggled())
            ||i.getTag()!=null&&i.getTag().getInt("SelectedElement")!=0)return false;
        for(int mode=0;mode<r.modes;mode++)if(i.onCoolDown(mode))return false;
        var sk=(Skill)i.getSkill();
        if(r!=Route.REDUCER&&(sk.getMagiculeCost(a,i,0)!=0||sk.getAuraCost(a,i,0)!=0))return false;
        return boundLance(r,a,b);
    }
    private static boolean boundLance(Route r,Mob a,SkillStorage b){
        var f=ACTIVE.get(a);
        if(f==null)return b.getHeldSkills().isEmpty();
        var j=f.lance==null?null:f.lance.get();
        return f.route==r&&j!=null&&!j.shouldRemove()&&!j.isTemporarySkill()&&!j.isSubInstance()&&!j.isToggled()
            &&b.getSkill(j.getSkillId()).orElse(null)==j&&b.getHeldSkills().size()<=1
            &&b.getHeldSkills().stream().allMatch(h->h.getSkill()==j.getSkill()&&h.getMode()==0);
    }
    // Only borrow the toggle. Do not equip these skills: equipped Susanoo
    // and Bestia have additional native damage callbacks independent of toggling.
    private static boolean duelReady(Route r,Mob a,Mob t,ManasSkillInstance i){
        // The toggle scales only with existing mastery. Never buy a claw slash or
        // leave a skill equipped to collect the unrelated Cut Through modifier.
        if(r==Route.DIVIDE&&(i.getMastery()<=0||i.getMastery()>i.getMaxMastery()
            ||!a.getMainHandItem().isEmpty()||!a.getOffhandItem().isEmpty()
            ||!a.isWithinMeleeAttackRange(t)))return false;
        var slots=TensuraStorages.getAbilityFrom(a);
        if(slots==null||t.isInvulnerable()||a.isInvulnerable()||a.isInLiquid()||t.isInLiquid()
            ||NativeOrigins.changing(t)||a.isAlliedTo(t)||t.isAlliedTo(a)
            ||slots.getAbilitySlots(slots.getActivePreset()).stream()
                .anyMatch(slot->slot!=null&&slot.getSkill()==i.getSkill()))return false;
        var skill=(Skill)i.getSkill();
        if(skill.getMagiculeCost(a,i,0)!=0||skill.getAuraCost(a,i,0)!=0)return false;
        for(int m=0;m<i.getModes();m++)if(i.onCoolDown(m))return false;
        return true;
    }
    private static boolean stanceReady(Route r,Mob a,Mob t,ManasSkillInstance i){
        if(!r.nightmareSense())return true;
        if(!(a.level() instanceof ServerLevel w)||a.isAlliedTo(t)||t.isAlliedTo(a)||NativeOrigins.changing(t)
            ||TensuraStorages.getPlayerDataFrom(a)!=null||i.getTag()!=null&&i.getTag().getBoolean("Probable"))return false;
        var slots=TensuraStorages.getAbilityFrom(a);
        if(slots==null||slots.getAbilitySlots(slots.getActivePreset()).stream().anyMatch(s->s!=null&&s.getSkill()==i.getSkill()))return false;
        for(int m=0;m<r.modes;m++)if(i.onCoolDown(m))return false;
        if(r==Route.NIGHT_INQUIRY){
            var c=com.github.hvnbael.trnightmare.ability.skill.unique.InvestigatorSkill.CONFIG;
            if(c==null||c.presenceSense!=3D||c.presenceRadius!=20D||c.dodgeChance!=50D||c.dodgeChanceProjectile!=25D
                ||c.dodgeChanceIgnore!=40D||c.critChance!=30D)return false;
        }else if(r==Route.FAUST_SENSE){
            var c=com.github.hvnbael.trnightmare.ability.skill.ultimate.FaustSkill.CONFIG;
            if(c==null||c.presenceSense!=4D||c.presenceRadius!=30D||c.dodgeChance!=50D||c.dodgeChanceProjectile!=25D
                ||c.dodgeChanceIgnore!=40D||c.critChance!=30D)return false;
        }else{
            var c=com.github.hvnbael.trnightmare.ability.skill.ultimate.NyarlathotepSkill.CONFIG;
            if(c==null||c.presenceSense!=5D||c.presenceRadius!=50D||c.damageMultiplier!=4D)return false;
            for(var h:List.of(TensuraAttributes.AUTO_MELEE_DODGE_CHANCE,TensuraAttributes.AUTO_PROJECTILE_DODGE_CHANCE,
                TensuraAttributes.DODGE_NEGATE_CHANCE,ManasCoreAttributes.CRITICAL_ATTACK_CHANCE)){
                var attr=a.getAttribute(h);if(attr!=null&&attr.getModifier(NYARLA_DODGE)!=null)return false;
            }
        }
        var area=a.getBoundingBox().minmax(t.getBoundingBox()).inflate(8D);
        if(!w.getWorldBorder().isWithinBounds(area)||!w.hasChunksAt(net.minecraft.core.BlockPos.containing(area.minX,area.minY,area.minZ),
            net.minecraft.core.BlockPos.containing(area.maxX,area.maxY,area.maxZ)))return false;
        return w.getEntitiesOfClass(Mob.class,area,e->e!=a&&e!=t&&e.isAlive()&&!a.isAlliedTo(e)&&a.canAttack(e)).isEmpty();
    }
    private static boolean same(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Route r){
        return available(r)&&t!=null&&(r.personalSense()?Combat.ordinaryMovementMob(t)&&a.canAttack(t)&&t.canAttack(a)&&!NativeOrigins.changing(t)
            :a.getClass()==GoblinEntity.class&&(t.getClass()==Zombie.class||r==Route.OBSERVER&&t.getClass()==Skeleton.class))
            &&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&w.getNearestPlayer(a,64)==null&&w.getNearestPlayer(t,64)==null
            &&a.isAlive()&&t.isAlive()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()
            &&a.getTarget()==t&&t.getTarget()==a&&a.distanceToSqr(t)<=144&&a.hasLineOfSight(t)
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)&&!StockCastOwnership.blocksAci(a)
            &&!NativeOrigins.changing(a)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&((r.core&&!r.perception())?a.onGround()&&!a.isInWaterOrBubble():t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT)))
            &&stanceReady(r,a,t,i)&&route(i)==r&&SkillAPI.getSkillsFrom(a)==b&&b.getSkill(r.id).orElse(null)==i&&!i.isTemporarySkill()&&!i.shouldRemove()
            &&!i.isSubInstance()&&i.getMastery()>=0&&Double.isFinite(i.getMastery())&&(r.personalSense()?personalReady(r,a,t,b,i):r==Route.PROCESSOR?processorReady(a,t,b,i):r==Route.PHASER?phaserReady(a,t,b,i):r.economy()?economyReady(r,a,t,b,i):r.duel()?duelReady(r,a,t,i):r.elemental()?elementalReady(r,a,t,b,i):r.acceleration()?accelerationReady(r,a,t,b,i):r.raphael()?raphaelReady(r,a,t,b,i):r==Route.OBSERVER?observerReady(a,t,i)&&!i.isMastered(a):r==Route.ANALYST?analystReady(a,t,i):r.petals()?i.isMastered(a):r.radius()?i.isMastered(a)&&radiusReady(r,a,t,i):!i.isMastered(a))&&i.canInteractSkill(a)&&i.canBeToggled(a)
            &&(r.perception()?(r.petals()?petalsConfig(a,i):universalConfig(a,i))&&a.onGround()&&!a.isInLiquid()&&!t.isInLiquid()
                    &&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&t.getAttributes().hasAttribute(TensuraAttributes.PRESENCE_CONCEALMENT)
                    &&!NativeOrigins.changing(t)&&TensuraStorages.getPlayerDataFrom(a)==null
                :r.core||((Skill)i.getSkill()).getMagiculeCost(a,i,0)==0&&((Skill)i.getSkill()).getAuraCost(a,i,0)==0);
    }
    private static double presenceGain(Route r){
        return switch(r){
            case GODWOLF -> ConfigRegistry.getConfig(ExtraSkillConfig.class).GodwolfSense.presenceSense;
            case HEAVENLY -> ConfigRegistry.getConfig(ExtraSkillConfig.class).HeavenlyEye.presenceSense;
            case TRUTH -> ConfigRegistry.getConfig(io.github.manasmods.tensura.config.ability.skill.IntrinsicSkillConfig.class).EyeOfTruth.senseLevel;
            default -> Double.NaN;
        };
    }
    private static boolean personalReady(Route r,Mob a,Mob t,SkillStorage b,ManasSkillInstance i){
        if(b.getOwner()!=a||i.getOwningStorage()!=b||!b.getHeldSkills().isEmpty()||b.getLearnedSkills().size()>128
            ||b.getLearnedSkills().stream().anyMatch(q->q!=i&&q.isToggled())||t.isInvulnerable()||a.isAlliedTo(t)||t.isAlliedTo(a))return false;
        double sense=presenceGain(r);if(!Double.isFinite(sense)||sense<=0)return false;
        for(var stat:stats(a,r))if(stat.a==null||!Double.isFinite(stat.a.getValue()))return false;
        var skill=(Skill)i.getSkill();
        double cost=skill.getMagiculeCost(a,i,0);
        return Double.isFinite(cost)&&cost>=0&&skill.getAuraCost(a,i,0)==0&&(r==Route.GODWOLF?cost==0||tickBudget(a,cost):cost==0);
    }
    private static boolean canStart(Mob a,Mob t,SkillStorage b,ManasSkillInstance i,Route r){
        if(!same(a,t,b,i,r)||i.isToggled()||i.onCoolDown(0)||!i.canActivateSkill(a,0)||DragonForceModes.carrying(a)
            ||!b.getHeldSkills().isEmpty()||a.getPersistentData().contains(TAG)||b.getLearnedSkills().size()>128
            ||b.getLearnedSkills().stream().anyMatch(s->s.isToggled()))return false;
        var attrs=stats(a,r);if(attrs[0].a==null||Arrays.stream(attrs).anyMatch(s->s.mod()!=null))return false;
        if(r.personalSense()){
            if(r==Route.GODWOLF&&((Skill)i.getSkill()).getMagiculeCost(a,i,0)>0){
                int offset=Math.floorMod(((ServerLevel)a.level()).getServer().getTickCount(),100);
                if(offset<70||offset>95)return false; // bounded window includes a natural payment/tick
            }
            var conceal=t.getAttribute(TensuraAttributes.PRESENCE_CONCEALMENT);
            if(conceal==null)return false;
            double sense=attrs[0].a.getValue(),hidden=conceal.getValue();
            boolean threshold=Double.isFinite(hidden)&&hidden>0&&sense<=hidden&&sense+presenceGain(r)>hidden;
            if(r==Route.HEAVENLY&&t.getAttributes().hasAttribute(TensuraAttributes.AUTO_MELEE_DODGE_CHANCE)
                    &&t.getAttributeValue(TensuraAttributes.AUTO_MELEE_DODGE_CHANCE)>0D&&a.distanceToSqr(t)<=36D)return true;
            return threshold||((a.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)||t.isInvisible())
                &&!io.github.manasmods.tensura.ability.SkillUtils.canSeeIllusion(a)&&sense<3D&&sense+presenceGain(r)>=3D);
        }
        if(r.nightmareSense()){
            if(Arrays.stream(attrs).anyMatch(x->x.a==null||!Double.isFinite(x.a.getValue())))return false;
            double cap=t.getAttributes().hasAttribute(TensuraAttributes.PRESENCE_CONCEALMENT)
                ?t.getAttributeValue(TensuraAttributes.PRESENCE_CONCEALMENT):0D,sense=attrs[0].a.getValue();
            boolean threatened=t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT))
                &&Double.isFinite(cap)&&cap>=1D&&sense<=cap&&sense+r.amount>cap;
            if(r==Route.NYARLA_SENSE)return threatened;
            return threatened||a.getHealth()<a.getMaxHealth()*.9F&&a.distanceToSqr(t)<=16D&&attrs[2].a.getValue()==0D;
        }
        if(r==Route.PHASER){
            int offset=Math.floorMod(((ServerLevel)a.level()).getServer().getTickCount(),100);
            if(offset<70||offset>95||!phaserBudget(a)||a.distanceToSqr(t)<16
                ||Arrays.stream(attrs).anyMatch(x->x.a==null||!Double.isFinite(x.a.getValue())))return false;
            double move=attrs[1].a.getValue(),swing=attrs[2].a.getValue();
            return move>0D&&move+.02D<.5D&&swing>0D;
        }
        if(r==Route.CULTIVATOR)return t.getHealth()>0&&t.getHealth()<t.getMaxHealth()*.5F
            &&a.distanceToSqr(t)<=16&&Double.isFinite(attrs[0].a.getValue());
        if(r==Route.REDUCER&&attrs[0].a.getValue()!=1D)return false;
        if(r.duel()){
            if(a.distanceToSqr(t)>16||Arrays.stream(attrs).anyMatch(x->x.a==null||!Double.isFinite(x.a.getValue())))return false;
            if(r==Route.ENVY)return a.getHealth()<a.getMaxHealth()*.85F
                &&Arrays.stream(attrs).allMatch(x->x.a.getValue()==0)
                &&!a.hasEffect(net.minecraft.world.effect.MobEffects.LUCK);
            return a.getHealth()<a.getMaxHealth()&&t.getHealth()>0;
        }
        if(r.elemental())return Arrays.stream(attrs).allMatch(x->x.a!=null&&Double.isFinite(x.a.getValue()))
            &&lance(a,t,b,r)!=null;
        if(r==Route.UNIVERSAL){
            var w=(ServerLevel)a.level();int offset=Math.floorMod(w.getServer().getTickCount(),100);
            if(offset<70||offset>95||Arrays.stream(attrs).anyMatch(x->x.a==null)||!universalBudget(a)
                ||attrs[3].a.getModifier(BLOCK)!=null||i.getTag()!=null&&i.getTag().getBoolean("CancelBlockSense"))return false;
        }
        if(r.petals()){
            var effect=t.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.PRESENCE_CONCEALMENT));
            if(effect==null||effect.getDuration()<10||Arrays.stream(attrs).anyMatch(x->x.a==null||!Double.isFinite(x.a.getValue()))
                ||attrs[3].a.getModifier(BLOCK)!=null||NativeOrigins.changing(t)
                ||i.getTag()!=null&&i.getTag().getBoolean("CancelBlockSense"))return false;
            for(int m=0;m<i.getModes();m++)if(i.onCoolDown(m))return false;
        }
        if(r.radius()){
            double reach=attrs[0].a.getValue(),d=a.distanceToSqr(t);
            return reach>=0&&d>=16&&d>reach*reach&&d<=(reach+r.amount)*(reach+r.amount);
        }
        // The Harbinger's only native toggle stat multiplies the base, not the total.
        if(r==Route.HARBINGER)return a.distanceToSqr(t)<=16
            &&Double.isFinite(attrs[0].a.getBaseValue())&&attrs[0].a.getBaseValue()>0;
        if(r==Route.SPIRITUALIST&&attrs[2].a==null)return false;
        if(r==Route.COMMANDER&&(Arrays.stream(attrs).anyMatch(s->s.a==null||!Double.isFinite(s.a.getValue()))
            ||attrs[4].a.getValue()!=0||attrs[5].a.getValue()!=0||a.getHealth()>=a.getMaxHealth()))return false;
        if(r.advancedThought()&&(Arrays.stream(attrs).anyMatch(s->s.a==null||!Double.isFinite(s.a.getValue()))
            ||r==Route.FATES&&(attrs[4].a.getValue()!=0||attrs[5].a.getValue()!=0)))return false;
        if(r.acceleration())return attrs[1].a!=null&&(r!=Route.STAR_WIND||attrs[2].a!=null)&&a.distanceToSqr(t)>=16
            &&attrs[0].a.getValue()>0&&attrs[0].a.getValue()+(r==Route.STAR_WIND?.04:.02)<.5
            &&Double.isFinite(attrs[1].a.getValue())&&attrs[1].a.getValue()>0;
        if(r==Route.OBSERVER)return a.getHealth()<a.getMaxHealth()*.9F&&!i.onCoolDown(1)
            &&(t.getClass()==Skeleton.class||a.distanceToSqr(t)<=16)
            &&Arrays.stream(attrs).allMatch(s->s.a!=null&&s.a.getValue()==0D);
        if((r.raphael()||r==Route.ANALYST)&&(attrs[2].a==null||attrs[1].a==null
            ||attrs[1].a.getValue()+.02>=.5))return false;
        if(r.core&&!r.perception())return a.distanceToSqr(t)>=16&&attrs[1].a!=null&&Double.isFinite(attrs[1].a.getValue())
            &&attrs[1].a.getValue()>0&&attrs[1].a.getValue()<.5;
        double present=attrs[0].a.getValue(), hidden=t.getAttributeValue(TensuraAttributes.PRESENCE_CONCEALMENT);
        return Double.isFinite(present)&&Double.isFinite(hidden)&&hidden>=1&&present<=hidden&&present+r.amount>hidden;
    }
    private static boolean matches(CompoundTag tag,int n,AttributeModifier x){
        String k="m"+n;
        return x==null?!tag.contains(k):tag.contains(k)&&x.amount()==tag.getDouble(k)
            &&x.operation()==(tag.getBoolean("total"+n)?AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL:tag.getBoolean("base"+n)?AttributeModifier.Operation.ADD_MULTIPLIED_BASE:AttributeModifier.Operation.ADD_VALUE);
    }
    private static boolean expected(Route r,int n,AttributeModifier x){
        if(r.personalSense())return x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE
            &&Double.isFinite(x.amount())&&x.amount()==(n==0?presenceGain(r):50D);
        if(r.nightmareSense()){
            if(x==null)return false;
            boolean total=r==Route.NYARLA_SENSE&&n>=2;
            double value=switch(n){case 0->r.amount;case 1->r==Route.NIGHT_INQUIRY?20D:r==Route.FAUST_SENSE?30D:50D;
                case 2->total?3D:50D;case 3->total?3D:25D;case 4->total?3D:40D;case 5->total?3D:30D;default->Double.NaN;};
            return x.amount()==value&&x.operation()==(total?AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL:AttributeModifier.Operation.ADD_VALUE);
        }
        if(r==Route.PHASER)return x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE
            &&x.amount()==(n==0?2D:n==1?.02D:.4D);
        if(r==Route.PROCESSOR)return n==0?x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE
            &&x.amount()==r.amount:n==1&&x==null;
        if(r==Route.SCORCH)return x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE&&x.amount()==4;
        if(r==Route.ELEMENTS)return x!=null&&x.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL&&x.amount()==.4;
        if(r==Route.HARBINGER)return n==0&&x!=null&&x.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_BASE&&x.amount()==.1;
        if(r==Route.SPIRITUALIST&&n==2)return x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE&&x.amount()==2;
        if(r.economy())return n==0&&x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE
            &&x.amount()==(r==Route.REDUCER?-.33:15D);
        if(r==Route.COMMANDER)return x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE
            &&x.amount()==switch(n){case 0->.02D;case 1->.4D;case 2->2D;case 3->1D;case 4,5->10D;default->50D;};
        if(r==Route.FATES)return x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE
            &&x.amount()==switch(n){case 0->.02D;case 1->.4D;case 2,3->8D;case 4,5->50D;case 6->75D;case 7->100D;default->1D;};
        if(r==Route.AZAZEL&&n>=2)return x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE
            &&Double.isFinite(x.amount())&&x.amount()>0;
        if(r.duel())return x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE
            &&Double.isFinite(x.amount())&&x.amount()>0;
        if(r==Route.OBSERVER)return x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE&&x.amount()==(n==0?20D:100D);
        if(r==Route.STAR_WIND)return x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE
            &&x.amount()==(n==0?.04:n==1?.6:2);
        if(r.acceleration())return x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE&&x.amount()==(n==0?.02:.4);
        if(r.raphael())return n>=3&&x==null||x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE
            &&x.amount()==switch(n){case 0->4D;case 1->.02D;case 2->.4D;default->24D;};
        if(r==Route.ANALYST)return n>=3&&x==null||x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE
            &&x.amount()==(n==1?.02:n==2?.4:2);
        if(r.radius())return x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE&&x.amount()==r.amount;
        if(r.perception())return x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE
            &&x.amount()==switch(n){case 0->3D;case 1->20D;case 2->.1D;case 3->30D;default->Double.NaN;};
        if(r.core)return (n>=2&&x==null)||(x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE
            &&x.amount()==(n==0?2D:n==1?.01D:n==2?.2D:9D));

        if(n==0)return x!=null&&x.amount()==r.amount&&x.operation()==AttributeModifier.Operation.ADD_VALUE;
        if(n==4)return x==null; // never run the mastered dodge toggle
        return x==null||x.operation()==AttributeModifier.Operation.ADD_VALUE&&x.amount()==(n==1?0.01:n==2?0.2:2);
    }
    static boolean start(Mob a,LivingEntity target,SkillStorage b){
        if(!Settings.basePresenceStances&&!Settings.scopedVirtuosoChant&&!Settings.scopedDivideClaw&&!Settings.mysticPhaser&&!Settings.scopedNightmareSenses&&!Settings.commanderStance&&!Settings.mysticEconomy&&!Settings.advancedThought&&!Settings.envyGuard&&!Settings.nightmareDuel&&!Settings.arcaneSenseToggles&&!Settings.coreThoughtStances&&!Settings.coreUniversalSense&&!Settings.petalsSenses&&!Settings.coreRadiusSenses&&!Settings.masteredAnalyst&&!Settings.coreScopedDodge&&!Settings.mysticCombatStances&&!Settings.lanceBoosts&&!Settings.nightmareAcceleration&&!Settings.raphaelThought||NATIVE.get()!=null||a.getClass()!=GoblinEntity.class&&!Settings.basePresenceStances||!(target instanceof Mob t)||ACTIVE.containsKey(a)
            ||a.level().getGameTime()<NEXT.getOrDefault(a,0L))return false;
        for(var r:Route.values()){
            if(!r.personalSense()&&a.getClass()!=GoblinEntity.class)continue;
            var i=b.getSkill(r.id).orElse(null);if(i==null||!canStart(a,t,b,i,r))continue;
            long now=a.level().getGameTime();var f=new Lease(r,a,t,i,now+60);NEXT.put(a,now+160);
            boolean done=false;
            if(r.exactTransient())f.installed=new AttributeModifier[stats(a,r).length];
            try{
                done=ExtraToggles.change(a,b,i,true,()->{
                    if(!canStart(a,t,b,i,r))return false;
                    if(r.elemental()){
                        var follow=lance(a,t,b,r);if(follow==null)return false;
                        f.lance=new WeakReference<>(follow);
                    }
                    var tag=new CompoundTag();tag.putString("skill",r.id.toString());a.getPersistentData().put(TAG,tag);
                    i.getOrCreateTag().putUUID(TAG,a.getUUID());ACTIVE.put(a,f);OBSERVED.put(i,f);NATIVE.set(f);return true;
                });
            }catch(RuntimeException|LinkageError ignored){}
            finally{
                if(NATIVE.get()==f){
                    var data=a.getPersistentData().getCompound(TAG);var attrs=stats(a,r);
                    f.captured=new AttributeModifier[attrs.length];boolean sane=true;
                    for(int n=0;n<attrs.length;n++){
                        var x=attrs[n].mod();
                        if(r.exactTransient()&&x!=f.installed[n]){sane=false;x=f.installed[n];}
                        f.captured[n]=x;
                        if(x!=null&&x.operation()==AttributeModifier.Operation.ADD_VALUE)data.putDouble("m"+n,x.amount());
                        if(r==Route.HARBINGER&&x!=null&&x.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_BASE){
                            data.putDouble("m"+n,x.amount());data.putBoolean("base"+n,true);
                        }
                        if((r==Route.ELEMENTS||r==Route.NYARLA_SENSE)&&x!=null&&x.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL){
                            data.putDouble("m"+n,x.amount());data.putBoolean("total"+n,true);
                        }
                        sane&=expected(r,n,x);
                    }
                    data.putBoolean("captured",true);a.getPersistentData().put(TAG,data);NATIVE.remove();
                    if(!done||!sane||f.finishOnReturn||!i.isToggled())retire(a);
                }
            }
            return done&&ACTIVE.get(a)==f;
        }
        return false;
    }
    private static void retire(Mob a){
        if(!a.getPersistentData().contains(TAG)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var l=ACTIVE.get(a);if(l!=null&&NATIVE.get()==l){l.finishOnReturn=true;return;}
        var b=SkillAPI.getSkillsFrom(a);if(b==null)return;
        var data=a.getPersistentData().getCompound(TAG);var id=ResourceLocation.tryParse(data.getString("skill"));
        var saved=Arrays.stream(Route.values()).filter(q->q.id.equals(id)).findFirst().orElse(null);
        if(!trusted(saved))return;
        var i=id==null?null:b.getSkill(id).orElse(null);var r=route(i);var st=i==null?null:i.getTag();
        if(l!=null)ACTIVE.remove(a,l);
        if(l!=null)OBSERVED.values().removeIf(f->f==l);
        if(r==null||st==null||!st.hasUUID(TAG)||!a.getUUID().equals(st.getUUID(TAG))||l!=null&&l.ability.get()!=i){
            if(l!=null&&l.route==Route.PHASER)phaserRemoveTransients(a,l);
            a.getPersistentData().remove(TAG);return;
        }
        var attrs=stats(a,r);boolean exact=data.getBoolean("captured")&&(!r.exactTransient()||l!=null);
        for(int n=0;n<attrs.length;n++){
            var x=attrs[n].mod();
            exact&=matches(data,n,x)&&(l==null||l.captured!=null&&l.captured[n]==x);
        }
        a.getPersistentData().remove(TAG);st.remove(TAG);
        if(!i.isToggled()&&!r.exactTransient())return;
        var context=l==null?new Lease(r,a,null,i,w.getGameTime()):l;NATIVE.set(context);
        try{
            boolean wasOn=i.isToggled();
            if(wasOn)i.setToggled(false);
            if(exact&&wasOn){
                i.onToggleOff(a);
                // Provider Investigator's on=+4, off=+6. The second native helper removes only our own +4.
                if(r==Route.INVESTIGATOR&&attrs[0].mod()!=null&&matches(data,0,attrs[0].mod()))
                    AttributeHelper.removePresenceSense(a,r.amount);
            }else if(l!=null&&l.captured!=null){
                // A direct foreign attribute writer bypassed the native helper. Retire only in-memory
                // object identities ACI actually installed; do not run provider off on the replacements.
                for(int n=0;n<attrs.length;n++)if(l.captured[n]!=null&&attrs[n].mod()==l.captured[n]
                    &&matches(data,n,l.captured[n]))attrs[n].a.removeModifier(attrs[n].key);
            }
            b.checkAndMarkDirty(i);
        }finally{
            // A config reload may make the provider's numeric off guard refuse our old amount.
            // Exact transient identities are still ours, even on a native callback exception.
            if(r.exactTransient()&&l!=null&&l.captured!=null){
                for(int n=0;n<attrs.length;n++){
                    var x=l.captured[n];
                    if(x!=null&&attrs[n].mod()==x)attrs[n].a.removeModifier(attrs[n].key);
                }
            }
            NATIVE.remove();
        }
    }
    /** Only the exact provider onToggleOn / onToggleOff may enter its shared native helper. */
    public static void personalPart(ManasSkillInstance i,LivingEntity actor,double value,boolean on,Runnable stock){
        var l=NATIVE.get();
        if(l==null||!l.route.personalSense()||l.actor.get()!=actor||l.ability.get()!=i){stock.run();return;}
        if(!(actor instanceof Mob a)||SIMPLE_SENSE.get()!=null||value!=presenceGain(l.route)||i.isToggled()!=on){l.finishOnReturn=true;return;}
        var stat=stats(a,l.route)[0];if(stat.a==null)return;
        if(on?(l.finishOnReturn||stat.mod()!=null):(l.captured==null||stat.mod()!=l.captured[0])){l.finishOnReturn=true;return;}
        SIMPLE_SENSE.set(l);try{stock.run();}finally{SIMPLE_SENSE.remove();}
    }
    public static boolean personalDirect(ManasSkillInstance i,LivingEntity actor,AttributeInstance dst,AttributeModifier value){
        var l=NATIVE.get();
        return l!=null&&l.route==Route.HEAVENLY&&l.actor.get()==actor&&l.ability.get()==i&&writePetalsPresence(actor,dst,value.id(),value);
    }
    public static boolean personalMayRemove(ManasSkillInstance i,LivingEntity actor,AttributeInstance dst,ResourceLocation key){
        var l=NATIVE.get();
        return l==null||l.route!=Route.HEAVENLY||l.actor.get()!=actor||l.ability.get()!=i||
            l.captured!=null&&l.captured.length==2&&l.captured[1]!=null&&key.equals(l.route.id)&&dst.getModifier(key)==l.captured[1];
    }
    /** Native constructed modifier, transient only for an exact bounded NPC lease. */
    public static boolean writePetalsPresence(LivingEntity actor,AttributeInstance selected,ResourceLocation id,AttributeModifier nativeValue){
        var l=NATIVE.get();
        if(l==null||(!l.route.petals()&&!l.route.exactTransient())||l.actor.get()!=actor||!(actor instanceof Mob a))return false;
        if(l.route.personalSense()&&PRESENCE.equals(id)&&SIMPLE_SENSE.get()!=l)return false;
        if(l.route==Route.PHASER&&(PHASER_WRITE.get()==null||PHASER_WRITE.get().lease!=l
            ||PHASER_WRITE.get().part!=PhaserPart.PRESENCE_ON&&PHASER_WRITE.get().part!=PhaserPart.THOUGHT_ON))return false;
        if(l.route==Route.PHASER&&(PRESENCE.equals(id)!=(PHASER_WRITE.get().part==PhaserPart.PRESENCE_ON)))return false;
        var attrs=stats(a,l.route);
        for(int n=0;n<attrs.length;n++){
            var stat=attrs[n];
            if(stat.a!=selected||!stat.key.equals(id))continue;
            if(selected.getModifier(id)!=null||!nativeValue.id().equals(id)||!expected(l.route,n,nativeValue))
                throw new IllegalStateException("Native sense modifier authority changed");
            if(l.route.exactTransient()&&(l.finishOnReturn||l.installed==null||l.installed[n]!=null))
                throw new IllegalStateException("Native sensing callback no longer owns this modifier");
            selected.addTransientModifier(nativeValue);
            if(l.route.exactTransient()&&selected.getModifier(id)==nativeValue)l.installed[n]=nativeValue;
            return true;
        }
        return false;
    }
    public static boolean directNightSense(ManasSkillInstance i,LivingEntity actor,AttributeInstance dest,AttributeModifier mod){
        var f=NATIVE.get();
        return f!=null&&f.route.nightmareSense()&&f.actor.get()==actor&&f.ability.get()==i&&writePetalsPresence(actor,dest,mod.id(),mod);
    }
    private static boolean nightKey(ResourceLocation r,ResourceLocation key){
        return (Route.NIGHT_INQUIRY.id.equals(r)&&INVESTIGATOR_DODGE.equals(key))
            ||(Route.FAUST_SENSE.id.equals(r)&&FAUST_DODGE.equals(key))
            ||(Route.NYARLA_SENSE.id.equals(r)&&(NYARLA_DODGE.equals(key)||TensuraGlobalAttributeIds.ELEMENTAL_BOOST.equals(key)))
            ||PRESENCE.equals(key)&&(Route.NIGHT_INQUIRY.id.equals(r)||Route.FAUST_SENSE.id.equals(r)||Route.NYARLA_SENSE.id.equals(r));
    }
    /** Retire before foreign shared-id helpers compute their own result, rather than owning their writes. */
    public static void foreign(LivingEntity actor,ResourceLocation id){
        if(!(actor instanceof Mob a)||!a.getPersistentData().contains(TAG))return;
        var r=ResourceLocation.tryParse(a.getPersistentData().getCompound(TAG).getString("skill"));
        if(r==null)return;
        if(Route.PHASER.id.equals(r)){
            if(!PRESENCE.equals(id)&&!r.equals(id))return;
            var f=NATIVE.get();var p=PHASER_WRITE.get();
            if(f!=null&&f.route==Route.PHASER&&f.actor.get()==a){
                boolean own=p!=null&&p.lease==f&&(PRESENCE.equals(id)
                    ?p.part==PhaserPart.PRESENCE_ON||p.part==PhaserPart.PRESENCE_OFF
                    :p.part==PhaserPart.THOUGHT_ON||p.part==PhaserPart.THOUGHT_OFF);
                if(!own)f.finishOnReturn=true;
                return;
            }
            retire(a);return;
        }
        if((Route.TRUTH.id.equals(r)||Route.HEAVENLY.id.equals(r)||Route.GODWOLF.id.equals(r))&&(PRESENCE.equals(id)||r.equals(id))){
            var f=NATIVE.get();if(f!=null&&f.actor.get()==a&&f.route.personalSense()){
                if(PRESENCE.equals(id)&&SIMPLE_SENSE.get()!=f)f.finishOnReturn=true;
            }else retire(a);
            return;
        }
        boolean conflict=nightKey(r,id)|| (Route.EAR.id.equals(r)?SOUND.equals(id)
            :Route.SCORCH.id.equals(r)?SCORCH_KEY.equals(id):Route.ELEMENTS.id.equals(r)?ELEMENTS_KEY.equals(id)
            :Route.SPIRITUALIST.id.equals(r)?CHANT.equals(id)||r.equals(id)
            :(Route.CRASHER.id.equals(r)||Route.HARBINGER.id.equals(r))?r.equals(id)
            :Route.STAR_WIND.id.equals(r)?WIND_KEY.equals(id):Route.SAMAEL.id.equals(r)?POISON_KEY.equals(id)
            :Route.YELLOW.id.equals(r)?r.equals(id):Route.MOON.id.equals(r)?MOON_KEY.equals(id)
            :Route.THERMAL.id.equals(r)?HEAT.equals(id)||BLOCK.equals(id)
            :(Route.UNIVERSAL.id.equals(r)||Route.ENIGMA.id.equals(r)||Route.PERFECT_ENIGMA.id.equals(r))?PRESENCE.equals(id)||SOUND.equals(id)||HEAT.equals(id)||Route.UNIVERSAL.id.equals(id)||BLOCK.equals(id)
            :(Route.CULTIVATOR.id.equals(r)||Route.REDUCER.id.equals(r))?r.equals(id)
            :Route.COMMANDER.id.equals(r)?CHANT.equals(id)||r.equals(id)
            :Route.FATES.id.equals(r)?FATE_KEY.equals(id)||FATE_SPEED.equals(id)
            :Route.AZAZEL.id.equals(r)?r.equals(id)||AZ_LEARN.equals(id)||AZ_MASTER.equals(id)
            :Route.DIVIDE.id.equals(r)?CLAW.equals(id)
            :Route.BESTIA.id.equals(r)?EYE_CRIT.equals(id)
            :(Route.ENVY.id.equals(r)||Route.SUSANOO.id.equals(r))?r.equals(id)
            :Route.OBSERVER.id.equals(r)?Route.OBSERVER.id.equals(id)
            :(Route.KNOWLEDGE.id.equals(r)||Route.WISDOM.id.equals(r))?CHANT.equals(id)||RAPHAEL.equals(id)
            :Route.ANALYST.id.equals(r)?CHANT.equals(id)||Route.ANALYST.id.equals(id)
            :((PRESENCE.equals(id)||CHANT.equals(id))&&("tensura".equals(r.getNamespace())==CHANT.equals(id))));
        if(!conflict)return;
        var l=NATIVE.get();if(l==null||l.actor.get()!=a)retire(a);
    }
    // Phaser's two helper boundaries are independent: never capture a coincident native shared-key writer.
    private static Lease phaserContext(LivingEntity a,ManasSkillInstance i){
        var f=NATIVE.get();
        return f!=null&&f.route==Route.PHASER&&f.actor.get()==a&&f.ability.get()==i?f:null;
    }
    public static void phaserPart(LivingEntity a,ManasSkillInstance i,boolean presence,boolean on,double amount,Runnable stock){
        var f=phaserContext(a,i);
        if(f==null){stock.run();return;}
        if(PHASER_WRITE.get()!=null||presence&&amount!=2D||on&&(f.finishOnReturn||!i.isToggled())||!on&&i.isToggled()){
            if(on)f.finishOnReturn=true;
            return;
        }
        if(on&&a instanceof Mob m){
            var attrs=stats(m,Route.PHASER);
            for(int n=presence?0:1;n<(presence?1:attrs.length);n++)if(attrs[n].a==null||attrs[n].mod()!=null){
                f.finishOnReturn=true;return;
            }
        }
        var p=presence?(on?PhaserPart.PRESENCE_ON:PhaserPart.PRESENCE_OFF):(on?PhaserPart.THOUGHT_ON:PhaserPart.THOUGHT_OFF);
        PHASER_WRITE.set(new PhaserWrite(f,p));
        try{stock.run();}finally{PHASER_WRITE.remove();}
    }
    public static boolean phaserThoughtAdd(LivingEntity a,ManasSkillInstance i,ResourceLocation key,AttributeInstance dest,AttributeModifier value){
        if(!Route.PHASER.id.equals(key))return false;
        var f=phaserContext(a,i);var w=PHASER_WRITE.get();
        if(f!=null&&w!=null&&w.lease==f&&w.part==PhaserPart.THOUGHT_ON){
            if(!writePetalsPresence(a,dest,key,value))f.finishOnReturn=true;
            return true;
        }
        foreign(a,key);
        return false;
    }
    public static boolean phaserThoughtMayRemove(LivingEntity a,ManasSkillInstance i,ResourceLocation key,AttributeInstance dst){
        if(!Route.PHASER.id.equals(key))return true;
        var f=phaserContext(a,i);var w=PHASER_WRITE.get();
        if(f!=null&&w!=null&&w.lease==f&&w.part==PhaserPart.THOUGHT_OFF)
            return exactPhaserRemoval(a,dst,key,w);
        foreign(a,key);
        return true;
    }
    public static boolean phaserPresenceMayReplace(LivingEntity a,AttributeInstance dst,ResourceLocation key){
        var simple=SIMPLE_SENSE.get();
        if(simple!=null&&simple.actor.get()==a&&PRESENCE.equals(key)){if(dst.getModifier(key)!=null)simple.finishOnReturn=true;return false;}
        var w=PHASER_WRITE.get();
        if(w==null||w.lease.actor.get()!=a||w.part!=PhaserPart.PRESENCE_ON||!PRESENCE.equals(key))return true;
        // Provider helper otherwise unconditionally removes by ID before calling its add.
        if(dst.getModifier(key)!=null)w.lease.finishOnReturn=true;
        return false;
    }
    private static void phaserRemoveTransients(Mob a,Lease f){
        var attrs=stats(a,Route.PHASER);
        for(int n=0;f.installed!=null&&n<attrs.length;n++){
            var ours=f.installed[n];
            if(ours!=null&&attrs[n].mod()==ours)attrs[n].a.removeModifier(attrs[n].key);
        }
    }
    private static boolean exactPhaserRemoval(LivingEntity a,AttributeInstance dst,ResourceLocation key,PhaserWrite w){
        if(!(a instanceof Mob m)||w.lease.captured==null)return false;
        var attrs=stats(m,Route.PHASER);
        for(int n=0;n<attrs.length;n++)if(attrs[n].a==dst&&attrs[n].key.equals(key)){
            var x=w.lease.captured[n];return x!=null&&attrs[n].mod()==x;
        }
        return false;
    }
    public static boolean phaserPresenceMayRemove(LivingEntity a,AttributeInstance dst,ResourceLocation key){
        var simple=SIMPLE_SENSE.get();if(simple!=null&&simple.actor.get()==a&&PRESENCE.equals(key))
            return simple.captured!=null&&simple.captured[0]!=null&&dst.getModifier(key)==simple.captured[0];
        var w=PHASER_WRITE.get();
        return w==null||w.lease.actor.get()!=a||w.part!=PhaserPart.PRESENCE_OFF||!PRESENCE.equals(key)
            ||exactPhaserRemoval(a,dst,key,w);
    }
    private static Lease phaserOwned(LivingEntity a,ManasSkillInstance i){
        if(!(a instanceof Mob m)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return null;
        var f=ACTIVE.get(m);
        return f!=null&&f.route==Route.PHASER&&f.ability.get()==i?f:null;
    }
    private static boolean phaserOrphan(Mob a,ManasSkillInstance i){
        if(route(i)!=Route.PHASER)return false;
        var data=a.getPersistentData().getCompound(TAG);var t=i.getTag();
        return Route.PHASER.id.toString().equals(data.getString("skill"))
            &&t!=null&&t.hasUUID(TAG)&&a.getUUID().equals(t.getUUID(TAG));
    }
    /** Actual ManasCore invoke after learned, canTick and PRE_TICK event filtering. */
    public static void phaserManasTick(LivingEntity holder,ManasSkillInstance i,Runnable stock){
        var f=phaserOwned(holder,i);
        if(f==null){stock.run();return;}
        var a=f.actor.get();var w=(ServerLevel)holder.level();
        if(a==null||w.getGameTime()!=f.universalDue||Math.floorMod(w.getServer().getTickCount(),100)!=0
            ||f.universalBilled||PHASER_TICK.get()!=null||!current(f,a,w)||!phaserBudget(a)){
            if(a!=null)retire(a);
            return;
        }
        PHASER_TICK.set(f);
        try{stock.run();}
        finally{PHASER_TICK.remove();if(!f.universalBilled||!current(f,a,w))retire(a);}
    }
    public static void phaserNativeTick(LivingEntity holder,ManasSkillInstance i,Runnable stock){
        var f=phaserOwned(holder,i);
        if(f!=null){if(PHASER_TICK.get()==f)stock.run();return;}
        if(holder instanceof Mob a&&holder.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&phaserOrphan(a,i)){
            retire(a);return;
        }
        stock.run();
    }
    public static boolean phaserBill(LivingEntity holder,ManasSkillInstance i,double aura,double mp,BooleanSupplier original){
        var f=phaserOwned(holder,i);
        if(f==null)return original.getAsBoolean();
        var a=f.actor.get();var w=(ServerLevel)holder.level();int count=w.getServer().getTickCount();
        if(a==null||PHASER_TICK.get()!=f||f.universalBilled||f.universalLastAttempt==count
            ||aura!=0D||mp!=PHASER_TICK_MP||Math.floorMod(count,100)!=0||w.getGameTime()!=f.universalDue
            ||!current(f,a,w)||!phaserBudget(a))return true;
        f.universalLastAttempt=count;
        var ep=TensuraStorages.getExistenceFrom(a);double before=ep.getMagicule(),beforeAura=ep.getAura();
        if(original.getAsBoolean())return true;
        f.universalBilled=ep==TensuraStorages.getExistenceFrom(a)
            &&Math.abs(before-ep.getMagicule()-PHASER_TICK_MP)<1e-6D&&ep.getAura()==beforeAura;
        return !f.universalBilled;
    }
    /** Scoped native failed-payment off is retired once by the Manas wrapper, including the true toggle bit. */
    public static boolean phaserDefersNativeOff(LivingEntity holder,ManasSkillInstance i){
        var f=phaserOwned(holder,i);
        return f!=null&&PHASER_TICK.get()==f;
    }
    public static boolean universalBill(LivingEntity holder,ManasSkillInstance i,int mode,BooleanSupplier original){
        if(!(holder instanceof Mob a))return original.getAsBoolean();
        var f=ACTIVE.get(a);
        if(f==null||f.route!=Route.UNIVERSAL||f.ability.get()!=i)return original.getAsBoolean();
        var w=(ServerLevel)a.level();int count=w.getServer().getTickCount();
        var b=SkillAPI.getSkillsFrom(a);
        if(mode!=0||count%100!=0||f.universalBilled||f.universalLastAttempt==count||!i.isToggled()
            ||b==null||w.getGameTime()>=f.until||!same(a,f.foe.get(),b,i,f.route)||!capturedStance(f,a)||!universalBudget(a))return true;
        f.universalLastAttempt=count;
        var ep=TensuraStorages.getExistenceFrom(a);
        double before=ep.getMagicule(),ap=ep.getAura();
        if(original.getAsBoolean())return true;
        f.universalBilled=ep==TensuraStorages.getExistenceFrom(a)&&Math.abs(before-ep.getMagicule()-SENSE_TICK_MP)<1e-6&&ep.getAura()==ap;
        return !f.universalBilled;
    }
    private static boolean capturedStance(Lease f,Mob a){
        var attrs=stats(a,f.route);
        if(f.captured==null||f.captured.length!=attrs.length||f.route.perception()&&(attrs[3].a==null||attrs[3].a.getModifier(BLOCK)!=null))return false;
        for(int n=0;n<attrs.length;n++)if(attrs[n].mod()!=f.captured[n]||!expected(f.route,n,f.captured[n]))return false;
        return true;
    }
    static boolean carryingAnalyst(Mob a){
        var data=a.getPersistentData();
        return data.contains(TAG)&&Route.ANALYST.id.toString().equals(data.getCompound(TAG).getString("skill"));
    }
    public static boolean ownsAnalystTick(LivingEntity e,ManasSkillInstance i){
        if(!(e instanceof Mob a)||!carryingAnalyst(a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return false;
        var lease=ACTIVE.get(a);var tag=i.getTag();var book=SkillAPI.getSkillsFrom(a);
        if(route(i)!=Route.ANALYST||book==null||book.getSkill(Route.ANALYST.id).orElse(null)!=i
            ||tag==null||!tag.hasUUID(TAG)||!a.getUUID().equals(tag.getUUID(TAG))
            ||lease!=null&&(lease.route!=Route.ANALYST||lease.ability.get()!=i))return false;
        // Protect the native queue even if the learned instance lost mastery after poll admission.
        if(!i.isMastered(a)||i.getMastery()!=i.getMaxMastery())retire(a);
        return true;
    }
    public static void foreignAnalystInput(LivingEntity e){
        if(e instanceof Mob a&&carryingAnalyst(a))retire(a);
    }
    /** Called at only the two native dodge-percent reads. A legitimate foe keeps provider RNG.
     * For an off-lane source, retire this lease before the original read, leaving other effects intact.
     * Reentrant native ON/OFF callbacks can momentarily delay that retirement; do not borrow the boost.
     */
    private static Route activeDodge(Mob defender){
        String id=defender.getPersistentData().getCompound(TAG).getString("skill");
        for(var r:Route.values())if((r==Route.OBSERVER||r==Route.NIGHT_INQUIRY||r==Route.FAUST_SENSE)&&r.id.toString().equals(id))return r;
        return null;
    }
    private static boolean current(Lease l,Mob a,ServerLevel w){
        var i=l.ability.get();var b=SkillAPI.getSkillsFrom(a);
        return i!=null&&b!=null&&i.isToggled()&&!l.finishOnReturn&&w.getGameTime()<l.until
            &&same(a,l.foe.get(),b,i,l.route)&&capturedStance(l,a);
    }
    public static boolean dodgeRead(LivingEntity defender,Holder<Attribute> attr,DamageSource damage,Projectile shot){
        boolean ranged=attr==TensuraAttributes.AUTO_PROJECTILE_DODGE_CHANCE;
        if((!ranged&&attr!=TensuraAttributes.AUTO_MELEE_DODGE_CHANCE)||defender.getClass()!=GoblinEntity.class
            ||!(defender instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return true;
        var r=activeDodge(a);
        if(r==null||!trusted(r))return true;
        var l=ACTIVE.get(a);var foe=l==null?null:l.foe.get();
        boolean original=foe!=null&&(ranged?r==Route.OBSERVER&&shot!=null&&shot.getClass()==Arrow.class&&foe.getClass()==Skeleton.class
                &&shot.getOwner()==foe&&shot.level()==w&&!shot.isRemoved()
            :damage!=null&&damage.is(DamageTypes.MOB_ATTACK)&&damage.getEntity()==foe&&damage.getDirectEntity()==foe);
        if(original&&current(l,a,w))return true;
        int slot=(r.nightmareSense()?2:0)+(ranged?1:0);
        var key=r.nightmareSense()?r.senseKey():r.id;
        var before=a.getAttribute(attr);
        var own=before==null?null:before.getModifier(key);
        boolean pending=own!=null&&(l!=null&&NATIVE.get()==l&&l.captured==null&&expected(r,slot,own)
            ||l!=null&&l.captured!=null&&l.captured[slot]==own
            ||l==null&&!r.nightmareSense()&&matches(a.getPersistentData().getCompound(TAG),slot,own));
        retire(a);
        return !pending||before.getModifier(key)!=own;
    }
    static void nightmareIncoming(LivingIncomingDamageEvent event){
        if(!Settings.scopedNightmareSenses||!(event.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var target=event.getEntity();var source=event.getSource();
        if(target instanceof Mob a){
            var f=ACTIVE.get(a);
            if(f!=null&&f.route.nightmareSense()&&(source.getEntity()!=f.foe.get()||source.getDirectEntity()!=f.foe.get()
                ||!source.is(DamageTypes.MOB_ATTACK)||!current(f,a,w)))retire(a);
        }
        if(source.getEntity() instanceof Mob a){
            var f=ACTIVE.get(a);
            if(f!=null&&f.route.nightmareSense()&&(target!=f.foe.get()||!current(f,a,w)))retire(a);
        }
    }
    public static void nightSkillTick(ManasSkillInstance i,LivingEntity holder){
        if(!(holder instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=ACTIVE.get(a);
        if(f!=null&&f.route.nightmareSense()&&f.ability.get()==i&&!current(f,a,w))retire(a);
    }
    public static void setter(ManasSkillInstance i){
        var f=OBSERVED.get(i);if(f==null||NATIVE.get()==f)return;
        var a=f.actor.get();if(a!=null)retire(a);
    }
    private static void check(Mob a,boolean force){
        if(!a.getPersistentData().contains(TAG)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var f=ACTIVE.get(a);var b=SkillAPI.getSkillsFrom(a);var i=f==null?null:f.ability.get();
        if(force||f==null||i==null||b==null||!i.isToggled()||w.getGameTime()>=f.until||!same(a,f.foe.get(),b,i,f.route)
            ||(f.route.personalSense()||f.route.nightmareSense()||f.route.economy()||f.route.duel()||f.route.elemental()||f.route.acceleration()||f.route.raphael()||f.route==Route.ANALYST||f.route==Route.OBSERVER)&&!capturedStance(f,a)
            ||f.route.radius()&&(f.captured==null||stats(a,f.route)[0].mod()!=f.captured[0])
            ||f.route.petals()&&!capturedStance(f,a)
            ||(f.route==Route.UNIVERSAL||f.route==Route.PHASER)&&(!capturedStance(f,a)||!f.universalBilled&&w.getGameTime()>f.universalDue))retire(a);
    }
    static void pre(EntityTickEvent.Pre e){if(e.getEntity() instanceof Mob a)check(a,false);}
    static void join(EntityJoinLevelEvent e){if(e.getEntity() instanceof Mob a)check(a,true);}
    static void leave(EntityLeaveLevelEvent e){
        for(var f:new ArrayList<>(ACTIVE.values())){ var a=f.actor.get(); if(a!=null&&(a==e.getEntity()||f.foe.get()==e.getEntity()))check(a,true); }
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:new ArrayList<>(ACTIVE.values())){
            var a=f.actor.get();var t=f.foe.get();
            if(a!=null&&(e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a))check(a,true);
        }
    }
    static void register(){
        SkillEvents.ACTIVATE_SKILL.register((i,e,k,m)->{
            foreignAnalystInput(e);
            if(e instanceof Mob a){var f=ACTIVE.get(a);if(f!=null&&f.route.exactTransient()&&f.ability.get()==i.get())retire(a);}
            return EventResult.pass();
        });
        SkillEvents.REMOVE_SKILL.register((i,e,m)->{
            var r=route(i);
            if(e instanceof Mob a&&r!=null&&(!r.economy()&&!r.duel()&&!r.radius()&&!r.elemental()&&!r.acceleration()&&!r.raphael()&&r!=Route.ANALYST||OBSERVED.containsKey(i)))check(a,true);
            return EventResult.pass();
        });
    }
    private ArcaneSenseToggles(){}
}
