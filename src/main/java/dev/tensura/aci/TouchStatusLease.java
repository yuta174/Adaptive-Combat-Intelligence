package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.skill.common.PoisonSkill;
import io.github.manasmods.tensura.ability.skill.common.CorrosionSkill;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.race.RaceUtils;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Exact durable provenance of ACI-owned delayed native melee effects. */
public final class TouchStatusLease {
    public enum Kind {
        FATAL("tensura_aci_fatal_poison_v1",TouchContact.POISON_ID,PoisonSkill.class),
        CORROSION("tensura_aci_corrosion_v1",TouchContact.CORROSION_ID,CorrosionSkill.class),
        WITHER("tensura_aci_corrosion_wither_v1",TouchContact.CORROSION_ID,CorrosionSkill.class),
        FIELD_CORROSION("tensura_aci_field_corrosion_v1",TouchContact.CORROSION_ID,CorrosionSkill.class),
        MYSTIC_CORROSION("tensura_aci_mystic_corrosion_v1",ScopedMysticToxins.ID,null);
        final String mark;
        final ResourceLocation skillId;
        final Class<? extends ManasSkill> skillClass;
        Kind(String mark,ResourceLocation skillId,Class<? extends ManasSkill> skillClass){
            this.mark=mark;this.skillId=skillId;this.skillClass=skillClass;
        }
        public Holder<MobEffect> type(){
            return switch(this){
                case FATAL -> TensuraMobEffects.getReference(TensuraMobEffects.FATAL_POISON);
                case CORROSION,FIELD_CORROSION,MYSTIC_CORROSION -> TensuraMobEffects.getReference(TensuraMobEffects.CORROSION);
                case WITHER -> MobEffects.WITHER;
            };
        }
        ResourceKey<DamageType> damage(){
            return switch(this){
                case FATAL -> TensuraDamageTypes.FATAL_POISON;
                case CORROSION,FIELD_CORROSION,MYSTIC_CORROSION -> TensuraDamageTypes.CORROSION;
                case WITHER -> DamageTypes.WITHER;
            };
        }
        boolean enabled(){
            return switch(this){
                case FATAL -> Settings.fatalPoison;
                case CORROSION -> Settings.corrosion;
                case FIELD_CORROSION -> ScopedFieldCorrosion.enabled();
                case MYSTIC_CORROSION -> ScopedMysticToxins.enabled();
                case WITHER -> Settings.corrosionWither;
            };
        }
        boolean mystic(){return this==MYSTIC_CORROSION;}
        boolean matchesSkill(ManasSkill skill){return skill!=null&&(mystic()?ScopedMysticToxins.nativeKind(skill)==this:skill.getClass()==skillClass);}
        boolean matchesMastery(ManasSkillInstance skill,LivingEntity actor){return mystic()||skill.isMastered(actor)==(this!=WITHER);}
        float amount(int amplifier){return this==WITHER?1f:2f*(amplifier+1);}
        boolean matchesSource(DamageSource source,Mob actor,LivingEntity victim){
            return this==WITHER?source==victim.damageSources().wither()&&source.getEntity()==null&&source.getDirectEntity()==null
                :source.getEntity()==actor;
        }
        boolean permits(LivingEntity victim){
            return this!=FATAL||!victim.getType().is(EntityTypeTags.IGNORES_POISON_AND_REGEN);
        }
    }
    private static final int MAX_LIFE=200;
    private static final ThreadLocal<Admission> PENDING=new ThreadLocal<>();

    private static final class Admission {
        final Kind kind; final Mob actor; final LivingEntity victim; final ManasSkillInstance skill;
        final int duration,amp; final UUID owner;
        final BooleanSupplier authority;
        boolean supplied;
        Admission(Kind kind,Mob actor,LivingEntity victim,ManasSkillInstance skill,int duration,int amp,UUID owner,BooleanSupplier authority){
            this.kind=kind;this.actor=actor;this.victim=victim;this.skill=skill;this.duration=duration;this.amp=amp;
            this.owner=owner;this.authority=authority;
        }
    }
    public record Merge(Kind kind,CompoundTag former,int amplifier,int duration,Kind incomingKind) {}
    public record Pulse(Kind kind,MobEffectInstance effect,Tag marker) {}

    private static TensuraMobEffectInstance meta(MobEffectInstance effect){return (TensuraMobEffectInstance)(Object)effect;}
    static boolean marked(Kind kind,MobEffectInstance effect){
        if(effect==null)return false;
        var tag=meta(effect).tensura$getTag();
        return tag!=null&&tag.contains(kind.mark)&&effect.is(kind.type());
    }
    private static Kind markedKind(MobEffectInstance effect){
        if(effect==null)return null;
        var tag=meta(effect).tensura$getTag();
        if(tag==null)return null;
        for(var candidate:Kind.values())if(tag.contains(candidate.mark)&&effect.is(candidate.type()))return candidate;
        return null;
    }
    static boolean install(Kind kind,Mob actor,LivingEntity victim,ManasSkillInstance skill,int duration,int amp,UUID owner,
            BooleanSupplier authority,BooleanSupplier nativeHelper){
        if(PENDING.get()!=null||!kind.enabled()||!kind.matchesSkill(skill.getSkill())||!kind.matchesMastery(skill,actor)||duration<1||duration>MAX_LIFE||amp<0||amp>1||!authority.getAsBoolean())return false;
        var a=new Admission(kind,actor,victim,skill,duration,amp,owner,authority);
        PENDING.set(a);
        try{return nativeHelper.getAsBoolean();}
        finally{PENDING.remove();}
    }

    /** Runs at the exact Tensura helper's native addEffect call, after native source properties are attached. */
    public static boolean beforeInstall(LivingEntity victim,MobEffectInstance effect,UUID source,ManasSkill ability,int mode){
        var a=PENDING.get();
        if(a==null||victim!=a.victim||!effect.is(a.kind.type()))return true;
        if(!a.actor.getUUID().equals(source)||ability!=a.skill.getSkill()||mode!=0)return false;
        if(a.supplied||!(victim.level() instanceof ServerLevel world)||victim.hasEffect(a.kind.type())
                ||effect.getDuration()!=a.duration||effect.getAmplifier()!=a.amp||!a.authority.getAsBoolean())return false;
        var nativeSource=meta(effect);
        var slot=nativeSource.tensura$getSourceAbility();
        if(!source.equals(nativeSource.tensura$getSource())||slot==null||slot.getSkill()!=ability||slot.getMode()!=0)return false;
        var tag=new CompoundTag();
        tag.putUUID("actor",source);
        tag.putUUID("victim",victim.getUUID());
        if(a.owner!=null)tag.putUUID("owner",a.owner);
        tag.putInt("duration",a.duration);
        tag.putInt("amp",a.amp);
        tag.putLong("until",world.getGameTime()+a.duration+1);
        nativeSource.tensura$getOrCreateTag().put(a.kind.mark,tag);
        a.supplied=true;
        return true;
    }

    // Tensura can retain or overwrite the custom tag independent of what actually became
    // the visible effect. Copy instead of mutating shared tag objects in hidden instances.
    public static Merge beforeMerge(MobEffectInstance current,MobEffectInstance incoming) {
        var kind=markedKind(current);
        if(kind==null||!incoming.is(kind.type()))return null;
        var original=meta(current).tensura$getTag();
        return new Merge(kind,original.copy(),current.getAmplifier(),current.getDuration(),markedKind(incoming));
    }
    public static void afterMerge(MobEffectInstance current,MobEffectInstance incoming,Merge previous){
        if(previous==null)return;
        var m=meta(current);
        String mark=previous.kind.mark;
        boolean visibleRefresh=(incoming.getAmplifier()>previous.amplifier
                || incoming.getAmplifier()==previous.amplifier&&previous.duration>=0
                    &&(incoming.isInfiniteDuration()||incoming.getDuration()>previous.duration))
                &&current.getAmplifier()==incoming.getAmplifier()&&current.getDuration()==incoming.getDuration();
        var nativeTag=m.tensura$getTag();
        var copy=nativeTag==null?new CompoundTag():nativeTag.copy();
        for(var q:Kind.values())if(q.type().equals(previous.kind.type()))copy.remove(q.mark);
        if(visibleRefresh){
            var selected=previous.incomingKind;
            var source=selected==null?null:meta(incoming).tensura$getTag();
            if(selected!=null&&selected.type().equals(previous.kind.type())&&source!=null&&source.contains(selected.mark))
                copy.put(selected.mark,source.get(selected.mark).copy());
        }else if(previous.former.get(mark)!=null)copy.put(mark,previous.former.get(mark).copy());
        m.tensura$setTag(copy);
    }

    /** Native unmarked effects bypass ACI policy, including after a real unmarked refresh. */
    public static Pulse capture(Kind kind,MobEffectInstance nativeInstance){
        var selected=markedKind(nativeInstance);
        return selected!=null&&(selected==kind||(selected.mystic()||selected==Kind.FIELD_CORROSION)&&selected.type().equals(kind.type()))
            ?new Pulse(selected,nativeInstance,meta(nativeInstance).tensura$getTag().get(selected.mark).copy()):null;
    }

    public static boolean mayDamage(Pulse pulse,LivingEntity victim,DamageSource source,float amount){
        return pulse==null||amount==pulse.kind.amount(pulse.effect.getAmplifier())&&authorized(pulse,victim,source);
    }

    public static boolean mayWear(Pulse pulse,LivingEntity victim,DamageSource source,int amount,
            EquipmentSlot slot,ItemStack item){
        return pulse==null||(pulse.kind==Kind.CORROSION||pulse.kind==Kind.FIELD_CORROSION||pulse.kind==Kind.MYSTIC_CORROSION)&&amount==15*(pulse.effect.getAmplifier()+1)
            &&victim.getItemBySlot(slot)==item&&!item.isEmpty()&&authorized(pulse,victim,source);
    }

    public static boolean authorized(Pulse pulse,LivingEntity victim,DamageSource source){
        if(pulse==null)return true;
        var kind=pulse.kind;
        var effect=victim.getEffect(kind.type());
        if(effect!=pulse.effect()||!marked(kind,effect)
                ||!pulse.marker().equals(meta(effect).tensura$getTag().get(kind.mark)))return false;
        if(!Settings.enabled||(!kind.mystic()&&kind!=Kind.FIELD_CORROSION&&!Settings.touchSkills)||!kind.enabled()||!ScopedFields.baseVersion()
                ||!(victim instanceof Mob)||!victim.isAlive()||victim.isRemoved()
                ||!BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).getNamespace().equals("minecraft")
                ||!kind.permits(victim)||RaceUtils.isSpiritual(victim)
                ||!(victim.level() instanceof ServerLevel world)||!world.getServer().isSameThread()
                ||source==null||!source.is(kind.damage()))return false;
        var nativeMetadata=meta(effect);
        var data=nativeMetadata.tensura$getTag();
        if(!data.contains(kind.mark,Tag.TAG_COMPOUND))return false;
        var tag=data.getCompound(kind.mark);
        if(!tag.hasUUID("actor")||!tag.hasUUID("victim")||!victim.getUUID().equals(tag.getUUID("victim"))
                ||!tag.contains("until",Tag.TAG_LONG)||!tag.contains("duration",Tag.TAG_INT)||!tag.contains("amp",Tag.TAG_INT)
                ||tag.contains("owner")&&!tag.hasUUID("owner"))return false;
        int duration=tag.getInt("duration"),amp=tag.getInt("amp");
        long now=world.getGameTime(),until=tag.getLong("until");
        if(duration<1||duration>MAX_LIFE||amp<0||amp>1||until<=now||until-now>duration+1L
                ||effect.isInfiniteDuration()||effect.getDuration()>duration||amp!=effect.getAmplifier())return false;
        UUID actorId=tag.getUUID("actor");
        UUID owner=tag.hasUUID("owner")?tag.getUUID("owner"):null;
        var slot=nativeMetadata.tensura$getSourceAbility();
        if(!actorId.equals(nativeMetadata.tensura$getSource())||slot==null||slot.getMode()!=0
                ||!kind.matchesSkill(slot.getSkill())
                ||!(world.getEntity(actorId) instanceof Mob actor)||!kind.matchesSource(source,actor,victim)
                ||!Objects.equals(Combat.owner(actor),owner)||!Combat.eligibleDelayedTouch(actor,victim))return false;
        var skills=SkillAPI.getSkillsFrom(actor);
        var skill=skills==null?null:skills.getSkill(kind.skillId).orElse(null);
        return skill!=null&&skill.getSkill()==slot.getSkill()&&kind.matchesMastery(skill,actor)&&(kind==Kind.FIELD_CORROSION?ScopedFieldCorrosion.residue(actor,victim,skill):kind.mystic()?ScopedMysticToxins.residue(actor,victim,skill,kind):TouchContact.authorizedSkill(actor,skill));
    }

    private TouchStatusLease(){}
}
