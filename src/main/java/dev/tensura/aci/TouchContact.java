package dev.tensura.aci;

import dev.tensura.aci.mixin.ParalysisConfigAccessor;
import dev.tensura.aci.mixin.CorrosionConfigAccessor;
import io.github.manasmods.tensura.ability.skill.common.CorrosionSkill;
import dev.tensura.aci.mixin.PoisonConfigAccessor;
import io.github.manasmods.tensura.ability.skill.common.PoisonSkill;
import net.minecraft.core.Holder;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.common.ParalysisSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** This lane borrows an empty preset slot inside the original native contact, never initiates an attack. */
public final class TouchContact {
    static final ResourceLocation PARALYSIS_ID=ResourceLocation.parse("tensura:paralysis");
    static final ResourceLocation POISON_ID=ResourceLocation.parse("tensura:poison");
    static final ResourceLocation CORROSION_ID=ResourceLocation.parse("tensura:corrosion");
    private enum Lane {
        PARALYSIS, POISON, FATAL, CORROSION, WITHER;
        Holder<MobEffect> effect(){
            return switch(this){
                case POISON -> MobEffects.POISON;
                case PARALYSIS -> TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS);
                case FATAL, CORROSION, WITHER -> lease().type();
            };
        }
        TouchStatusLease.Kind lease(){
            return switch(this){
                case FATAL -> TouchStatusLease.Kind.FATAL;
                case CORROSION -> TouchStatusLease.Kind.CORROSION;
                case WITHER -> TouchStatusLease.Kind.WITHER;
                default -> null;
            };
        }
        boolean permits(LivingEntity victim){
            return switch(this) {
                case PARALYSIS -> true;
                case POISON -> !victim.getType().is(EntityTypeTags.IGNORES_POISON_AND_REGEN)
                    && !victim.hasEffect(TouchStatusLease.Kind.FATAL.type());
                case FATAL -> Settings.fatalPoison
                    && !victim.getType().is(EntityTypeTags.IGNORES_POISON_AND_REGEN)
                    && !victim.hasEffect(MobEffects.POISON);
                case CORROSION -> Settings.corrosion && !victim.hasEffect(MobEffects.WITHER);
                case WITHER -> Settings.corrosionWither && !victim.hasEffect(TouchStatusLease.Kind.CORROSION.type());
            };
        }
    }
    private static final int INTERVAL=20;
    private static final double MAX_DISTANCE_SQUARED=3.25*3.25;
    private static final ThreadLocal<Contact> ACTIVE=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Long> LAST_ATTEMPT=new WeakHashMap<>();

    private record Config(int duration,int weak,int mastered) {
        int amplifier(boolean isMastered){return (isMastered?mastered:weak)-1;}
    }
    private static final class Contact {
        final Mob caster; final LivingEntity victim; final ManasSkillInstance skill;
        final DamageSource source; final Changeable<Float> amount; final UUID owner;
        final ServerLevel world; final NativeSlot slot; final Config config; final Lane lane; final int amp;
        boolean entered, dispatched, applied;
        Contact(Mob caster,LivingEntity victim,ManasSkillInstance skill,DamageSource source,
                Changeable<Float> amount,ServerLevel world,NativeSlot slot,Config config,Lane lane) {
            this.caster=caster;this.victim=victim;this.skill=skill;this.source=source;this.amount=amount;
            this.owner=Combat.owner(caster);this.world=world;this.slot=slot;this.config=config;this.lane=lane;
            this.amp=config.amplifier(skill.isMastered(caster));
        }
    }

    private static Lane lane(ManasSkillInstance skill) {
        if(!ScopedFields.baseVersion())return null;
        if(PARALYSIS_ID.equals(skill.getSkillId())&&skill.getSkill().getClass()==ParalysisSkill.class)return Lane.PARALYSIS;
        if(POISON_ID.equals(skill.getSkillId())&&skill.getSkill().getClass()==PoisonSkill.class)return Lane.POISON;
        if(CORROSION_ID.equals(skill.getSkillId())&&skill.getSkill().getClass()==CorrosionSkill.class)return Lane.CORROSION;
        return null;
    }
    // Both stock entity classes apply their own venom/control inside doHurtTarget.
    // Do not borrow a second slot; naturally equipped/toggled callbacks still run normally.
    static boolean stockVenom(Mob a,ManasSkillInstance i){
        return i!=null&&a!=null&&POISON_ID.equals(i.getSkillId())&&i.getSkill().getClass()==PoisonSkill.class
            &&(a.getClass()==io.github.manasmods.tensura.entity.monster.ArmyWaspEntity.class
             ||a.getClass()==io.github.manasmods.tensura.entity.monster.PhantasporeEntity.class)
            &&NativeOwnership.matched()&&OfflinePackProjectileProfile.matches()
            &&SkillAPI.getSkillsFrom(a)!=null&&SkillAPI.getSkillsFrom(a).getSkill(POISON_ID).orElse(null)==i;
    }
    static boolean exact(ManasSkillInstance skill){return lane(skill)!=null;}
    private static Config tuning(Lane lane){
        if(lane==Lane.POISON||lane==Lane.FATAL){
            var c=PoisonConfigAccessor.aci$config();
            if(c==null||c.poisonDuration<1||c.poisonDuration>200||c.poisonLevel<1||c.poisonLevel>2)return null;
            return new Config(c.poisonDuration,c.poisonLevel,c.poisonLevel);
        }
        if(lane==Lane.CORROSION||lane==Lane.WITHER){
            var c=CorrosionConfigAccessor.aci$config();
            if(c==null||c.corrosionDuration<1||c.corrosionDuration>200||c.corrosionLevel<1||c.corrosionLevel>2)return null;
            return new Config(c.corrosionDuration,c.corrosionLevel,c.corrosionLevel);
        }
        var c=ParalysisConfigAccessor.aci$config();
        if(c==null||c.paralysisDuration<1||c.paralysisDuration>600||c.paralysisLevel<1||c.paralysisLevel>8
                ||c.paralysisLevelMastered<1||c.paralysisLevelMastered>8)return null;
        return new Config(c.paralysisDuration,c.paralysisLevel,c.paralysisLevelMastered);
    }
    private static boolean realContact(Mob caster,LivingEntity victim,DamageSource source,Changeable<Float> amount){
        Float damage=amount.get();
        return caster!=victim && source.getDirectEntity()==caster && source.getEntity()==caster
            && source.is(DamageTypes.MOB_ATTACK) && TensuraDamageHelper.isPhysicalAttack(source)
            && damage!=null && Float.isFinite(damage) && damage>0
            && caster.distanceToSqr(victim)<=MAX_DISTANCE_SQUARED;
    }
    private static boolean targetAllowed(Mob caster,LivingEntity victim){
        return victim instanceof Mob && BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).getNamespace().equals("minecraft")
            && !RaceUtils.isSpiritual(victim) && Combat.eligibleTouch(caster,victim);
    }
    static boolean authorizedSkill(Mob caster,ManasSkillInstance skill){
        var skills=SkillAPI.getSkillsFrom(caster);
        return skills!=null && skills.getSkill(skill.getSkillId()).orElse(null)==skill && !skill.shouldRemove()
            && skill.canInteractSkill(caster) && skill.getModes()==1
            && (!NightmaresOgres.matches(caster)||NightmaresOgres.ownsSkillLane(skill.getSkillId()));
    }
    private static boolean improve(LivingEntity victim,Lane lane,int amp,int time) {
        var effect=victim.getEffect(lane.effect());
        return effect==null || !effect.isInfiniteDuration() && effect.getAmplifier()<=amp && effect.getDuration()<time;
    }
    private static boolean nativelyEquipped(Mob caster,ManasSkillInstance skill){
        var abilities=TensuraStorages.getAbilityFrom(caster);
        return abilities!=null&&abilities.getAbilitySlots(abilities.getActivePreset()).stream()
            .anyMatch(s->s.getSkill()==skill.getSkill());
    }

    public static boolean invoke(LivingEntity actor,LivingEntity victim,ManasSkillInstance skill,DamageSource source,
            Changeable<Float> amount,BooleanSupplier original){
        var active=ACTIVE.get();
        if(active!=null)return active.caster==actor?true:original.getAsBoolean();
        if(!Settings.enabled||!Settings.touchSkills||!(actor instanceof Mob caster)||!(actor.level() instanceof ServerLevel world)
                ||!world.getServer().isSameThread()||!exact(skill)||stockVenom(caster,skill)||OrcStockCorrosion.owns(caster,victim,skill)||skill.isToggled()||nativelyEquipped(caster,skill)
                ||!realContact(caster,victim,source,amount)||!targetAllowed(caster,victim)||!authorizedSkill(caster,skill))
            return original.getAsBoolean();
        var lane=lane(skill);
        if(lane==Lane.POISON&&skill.isMastered(caster))lane=Lane.FATAL;
        if(lane==Lane.CORROSION&&!skill.isMastered(caster))lane=Lane.WITHER;
        if(lane==null||!lane.permits(victim)
                ||lane.lease()!=null&&victim.hasEffect(lane.effect()))
            return original.getAsBoolean();
        var config=tuning(lane);
        if(config==null||!improve(victim,lane,config.amplifier(skill.isMastered(caster)),config.duration))
            return original.getAsBoolean();
        long now=world.getGameTime();
        var last=LAST_ATTEMPT.get(caster);
        if(last!=null&&now>=last&&now-last<INTERVAL)return original.getAsBoolean();
        var slot=NativeSlot.choose(caster,skill,0,true);
        if(slot==null||!slot.temporary())return original.getAsBoolean();
        var c=new Contact(caster,victim,skill,source,amount,world,slot,config,lane);
        boolean result=slot.perform(caster,skill,0,()->{
            c.entered=true;
            ACTIVE.set(c);
            LAST_ATTEMPT.put(caster,now);
            try{
                boolean nativeResult=original.getAsBoolean();
                if(c.applied)Combat.directControlOutcome(caster,victim,skill,true);
                return nativeResult;
            } finally {ACTIVE.remove();}
        });
        return c.entered?result:original.getAsBoolean();
    }

    private static Contact scope(LivingEntity actor){
        var c=ACTIVE.get();return c!=null&&c.caster==actor?c:null;
    }
    public static boolean borrowedCorrosion(LivingEntity actor,ManasSkillInstance skill){
        var c=scope(actor);return c!=null&&(c.lane==Lane.CORROSION||c.lane==Lane.WITHER)&&c.skill==skill;
    }
    static boolean active(LivingEntity actor,ManasSkillInstance skill){var c=scope(actor);return c!=null&&c.skill==skill;}
    private static boolean live(Contact c,LivingEntity victim,ManasSkillInstance skill){
        if(!Settings.touchSkills||c.victim!=victim||c.skill!=skill||c.world!=c.caster.level()
                ||!Objects.equals(c.owner,Combat.owner(c.caster))||!c.config.equals(tuning(c.lane))||!c.lane.permits(victim)
                ||!realContact(c.caster,victim,c.source,c.amount)||!targetAllowed(c.caster,victim)
                ||!authorizedSkill(c.caster,skill)||skill.isToggled())return false;
        var abilities=TensuraStorages.getAbilityFrom(c.caster);
        return abilities!=null&&abilities.getActivePreset()==c.slot.preset()
            &&abilities.isAbilityInActivePreset(c.slot.index(),skill.getSkill(),0);
    }
    public static boolean permitEffect(LivingEntity actor,LivingEntity victim,ManasSkillInstance skill,MobEffectInstance effect){
        var c=scope(actor);if(c==null)return true;
        if(c.lane!=Lane.PARALYSIS||c.dispatched||!live(c,victim,skill)||!effect.is(c.lane.effect())
                ||effect.getAmplifier()!=c.amp||effect.getDuration()!=c.config.duration
                ||!improve(victim,c.lane,c.amp,c.config.duration))return false;
        c.dispatched=true;return true;
    }
    public static boolean permitSourcedEffect(LivingEntity actor,LivingEntity victim,ManasSkillInstance skill,
            Holder<MobEffect> effect,int duration,int amp,UUID owner,io.github.manasmods.manascore.skill.api.ManasSkill source,int mode) {
        var c=scope(actor);if(c==null)return true;
        if(c.lane==Lane.PARALYSIS||c.dispatched||!live(c,victim,skill)
                ||(c.lane.lease()==null?skill.isMastered(actor):!c.lane.lease().matchesMastery(skill,actor))
                ||!effect.equals(c.lane.effect())||duration!=c.config.duration||amp!=c.amp||!actor.getUUID().equals(owner)
                ||source!=skill.getSkill()||mode!=0
                ||c.lane.lease()!=null&&victim.hasEffect(c.lane.effect())
                ||!improve(victim,c.lane,c.amp,c.config.duration))return false;
        c.dispatched=true;return true;
    }

    public static boolean applySourcedHelper(LivingEntity actor,LivingEntity victim,ManasSkillInstance skill,
            Holder<MobEffect> effect,BooleanSupplier nativeHelper){
        var c=scope(actor);
        if(c==null||c.lane.lease()==null)return nativeHelper.getAsBoolean();
        return TouchStatusLease.install(c.lane.lease(),c.caster,c.victim,c.skill,c.config.duration,c.amp,c.owner,
            ()->c.dispatched&&effect.equals(c.lane.effect())&&live(c,victim,skill)&&c.lane.lease().matchesMastery(skill,actor),nativeHelper);
    }

    public static void observeEffect(LivingEntity actor,LivingEntity victim,ManasSkillInstance skill,boolean changed){
        var c=scope(actor);
        if(c!=null&&c.victim==victim&&c.skill==skill&&c.dispatched&&changed){
            var effect=victim.getEffect(c.lane.effect());
            c.applied=effect!=null&&effect.getAmplifier()>=c.amp&&(c.lane.lease()==null||TouchStatusLease.marked(c.lane.lease(),effect));
        }
    }
    public static boolean permitSecondary(LivingEntity actor,LivingEntity victim,ManasSkillInstance skill){
        var c=scope(actor);return c==null||c.applied&&live(c,victim,skill);
    }
    private TouchContact(){}
}
