package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.NightmareUltSkillConfig;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;

/** The existing no-fee provider response on a real physical hit; no extra native attack. */
public final class ScopedSandalphonDispel {
    public static final String SKILL="com.github.hvnbael.trnightmare.ability.skill.ultimate.SandalphonSkill";
    public static final String HELPER="com.github.hvnbael.trnightmare.ability.skill.ultimate.SandalphonHelper";
    public interface Woven {}
    private static final int MODE=1,CD=3;
    private static final ResourceLocation JUDGEMENT=ResourceLocation.parse("trnightmare:sandalphon_judgment");
    private static final ResourceLocation PUNISHMENT=ResourceLocation.parse("trnightmare:sandalphon_punishment");
    private static final List<ResourceLocation> ORDER=List.of(JUDGEMENT,PUNISHMENT);
    private static final List<String> CONFIG=List.of("tensura:multilayer_barrier","tensura:haki_coat","tensura:strengthen","minecraft:resistance","minecraft:absorption");
    private static final Set<String> VANILLA=Set.of("minecraft:speed","minecraft:strength","minecraft:regeneration","minecraft:invisibility","minecraft:resistance","minecraft:absorption");
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<Frame> HELPER_SCOPE=new ThreadLocal<>(),REQUEST=new ThreadLocal<>(),WRITE=new ThreadLocal<>();
    private static final Set<DamageSource> SPENT=Collections.newSetFromMap(new WeakHashMap<>());
    private static final class Pins {
        static final boolean EXACT=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static final class Frame {
        final Mob a,t;final DamageSource source;final SkillStorage store;final ManasSkillInstance skill;
        final NativeSlot slot;final MobEffectInstance exact;
        final int duration,amp;final boolean ambient,visible,icon;
        AbilitySlot assigned;boolean invalid,attempted;
        Frame(Mob a,Mob t,DamageSource d,SkillStorage s,ManasSkillInstance i,NativeSlot slot,MobEffectInstance e){
            this.a=a;this.t=t;source=d;store=s;skill=i;this.slot=slot;exact=e;
            duration=e.getDuration();amp=e.getAmplifier();ambient=e.isAmbient();visible=e.isVisible();icon=e.showIcon();
        }
        boolean effect(){
            return t.getEffect(exact.getEffect())==exact&&duration==exact.getDuration()&&amp==exact.getAmplifier()
                &&ambient==exact.isAmbient()&&visible==exact.isVisible()&&icon==exact.showIcon()&&plain(exact);
        }
        boolean live(){
            if(invalid||!pair(a,t,source)||!ready(a,store,skill))return false;
            var book=TensuraStorages.getAbilityFrom(a);
            if(book==null||book.getActivePreset()!=slot.preset()||!book.isAbilityInActivePreset(slot.index(),skill.getSkill(),MODE))return false;
            var slots=book.getAbilitySlots(slot.preset());
            if(slot.index()>=slots.size()||slots.get(slot.index())!=assigned)return false;
            for(int n=0;n<slots.size();n++)if(n!=slot.index()&&variant(slots.get(n)))return false;
            return true;
        }
    }
    private static boolean setup(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedSandalphonDispel&&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static boolean pair(Mob a,Mob t,DamageSource source){
        return setup()&&a.getClass()==GoblinEntity.class&&(t.getClass()==Zombie.class||t.getClass()==Spider.class)
            &&source!=null&&source.is(DamageTypes.MOB_ATTACK)&&source.getEntity()==a&&source.getDirectEntity()==a
            &&a.level() instanceof ServerLevel w&&w.getServer().isSameThread()&&t.level()==w
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&a.getTarget()==t&&t.getTarget()==a&&a.isAlive()&&t.isAlive()
            &&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&a.distanceToSqr(t)<=16D&&a.hasLineOfSight(t)&&a.canAttack(t)&&t.canAttack(a)&&!t.isInvulnerable()&&t.isPickable()
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null&&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&NativeOwnership.singleOwnerLane(a,t,null)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&!NativeOrigins.changing(a)
            &&!NativeOrigins.changing(t)&&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a);
    }
    private static boolean ready(Mob a,SkillStorage b,ManasSkillInstance i){
        if(i==null||!(i.getSkill() instanceof TensuraSkill s)||!(s instanceof Woven)||!SKILL.equals(s.getClass().getName())
            ||!ORDER.contains(i.getSkillId())||i.getModes()!=(JUDGEMENT.equals(i.getSkillId())?5:7)
            ||SkillAPI.getSkillsFrom(a)!=b||b.getSkill(i.getSkillId()).orElse(null)!=i||!b.getHeldSkills().isEmpty()
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0D||i.onCoolDown(MODE)||!i.canInteractSkill(a)||!i.canActivateSkill(a,MODE)
            ||s.getMagiculeCost(a,i,MODE)!=0D||s.getAuraCost(a,i,MODE)!=0D)return false;
        var config=ConfigRegistry.getConfig(NightmareUltSkillConfig.class).Sandalphon;
        return config!=null&&config.dispelCooldown==CD&&CONFIG.equals(config.conditionPurgeIds);
    }
    private static boolean variant(AbilitySlot slot){
        return slot!=null&&slot.getSkill()!=null&&SKILL.equals(slot.getSkill().getClass().getName());
    }
    private static boolean plain(MobEffectInstance e){
        var meta=(TensuraMobEffectInstance)(Object)e;
        return meta.tensura$getSource()==null&&meta.tensura$getSourceAbility()==null&&!meta.tensura$hasTag()
            &&!meta.tensura$shouldOverride()&&!ScopedNightmareHybridStatus.ownsCarrier(e)
            &&e instanceof ScopedNightmareHybridStatus.EffectBridge b&&b.aci$foreignHidden()==null;
    }
    private static MobEffectInstance positive(LivingEntity t){
        MobEffectInstance selected=null;
        var entries=t.getActiveEffects();
        if(entries.size()>9)return null;
        for(var entry:entries){
            var h=entry.getEffect();var id=BuiltInRegistries.MOB_EFFECT.getKey(h.value());
            if(id==null)return null;
            boolean include=h.value().getCategory()==MobEffectCategory.BENEFICIAL||CONFIG.contains(id.toString());
            if(!include)continue;
            if(selected!=null||!VANILLA.contains(id.toString())||!plain(entry)||entry.getAmplifier()>2||entry.getAmplifier()<0
                ||entry.getDuration()==0||entry.getDuration()<-1)return null;
            selected=entry;
        }
        return selected;
    }
    public static boolean response(ManasSkillInstance i,LivingEntity actor,LivingEntity foe,DamageSource s,Changeable<Float> damage,
                            BooleanSupplier stock){
        var outer=ACTIVE.get();
        if(outer!=null){
            // A real nested callback must not see the current actor's temporary selected mode.
            return outer.a==actor&&outer.skill==i||stock.getAsBoolean();
        }
        if(!(actor instanceof Mob a)||!(foe instanceof Mob t)||!pair(a,t,s)||SPENT.contains(s)||damage.get()==null
            ||!Float.isFinite(damage.get())||damage.get()<=0F)return stock.getAsBoolean();
        var b=SkillAPI.getSkillsFrom(a);var storage=TensuraStorages.getAbilityFrom(a);
        if(b==null||storage==null||b.getLearnedSkills().size()>128||storage.getAbilitySlots(storage.getActivePreset()).stream().anyMatch(ScopedSandalphonDispel::variant))
            return stock.getAsBoolean();
        var e=positive(t);if(e==null)return stock.getAsBoolean();
        for(var name:ORDER){
            var chosen=b.getSkill(name).orElse(null);
            if(!ready(a,b,chosen))continue;
            var slot=NativeSlot.choose(a,chosen,MODE,true);
            if(slot==null||!slot.temporary())continue;
            if(chosen!=i)return stock.getAsBoolean();
            var q=new Frame(a,t,s,b,i,slot,e);
            final boolean[] result={true};
            boolean ran=slot.perform(a,i,MODE,()->{
                q.assigned=storage.getAbilitySlots(slot.preset()).get(slot.index());
                if(!q.live()||!q.effect()||positive(t)!=e||!SPENT.add(s))return false;
                ACTIVE.set(q);
                try{result[0]=stock.getAsBoolean();return true;}
                finally{ACTIVE.remove();}
            });
            return !ran||result[0];
        }
        return stock.getAsBoolean();
    }
    public static void observeNativeHelper(ManasSkillInstance i,LivingEntity a,LivingEntity t,boolean judgement,Runnable ordinary){
        var q=ACTIVE.get();
        if(q==null||q.skill!=i||q.a!=a){
            var outer=HELPER_SCOPE.get();HELPER_SCOPE.remove();
            try{ordinary.run();}finally{if(outer!=null)HELPER_SCOPE.set(outer);}return;
        }
        if(t!=q.t||judgement||q.attempted||!q.live()||!q.effect()||positive(t)!=q.exact)return;
        // Set the permit only around the real selected native call. No direct calls to remove or to cooldown.
        q.attempted=true;HELPER_SCOPE.set(q);
        try{ordinary.run();}finally{HELPER_SCOPE.remove();}
    }
    public static boolean selectRemoval(LivingEntity t,Holder<MobEffect> kind,BooleanSupplier stock){
        var q=HELPER_SCOPE.get();
        if(q==null||!q.attempted||t!=q.t)return stock.getAsBoolean();
        if(REQUEST.get()!=null||WRITE.get()!=null||!kind.equals(q.exact.getEffect())||!q.effect()||!q.live())return false;
        REQUEST.set(q);try{return stock.getAsBoolean();}finally{REQUEST.remove();}
    }
    public static boolean onceRemoval(LivingEntity t,Holder<MobEffect> kind,BooleanSupplier stock){
        var q=REQUEST.get();var outer=WRITE.get();var scope=HELPER_SCOPE.get();REQUEST.remove();HELPER_SCOPE.remove();
        if(q!=null&&q.t==t&&kind.equals(q.exact.getEffect()))WRITE.set(q);else WRITE.remove();
        try{return q==null||q.t!=t?stock.getAsBoolean():q.effect()&&q.live()&&stock.getAsBoolean();}
        finally{if(outer==null)WRITE.remove();else WRITE.set(outer);if(q!=null)REQUEST.set(q);if(scope!=null)HELPER_SCOPE.set(scope);}
    }
    public static boolean finalRemoval(LivingEntity t,Holder<MobEffect> kind){
        var q=WRITE.get();return q==null||q.t==t&&kind.equals(q.exact.getEffect())&&q.effect()&&q.live();
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        var q=ACTIVE.get();if(q==null||e.isCanceled())return;
        var who=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        if(who==q.a&&next!=q.t||who==q.t&&next!=q.a)q.invalid=true;
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var q=ACTIVE.get();if(q!=null&&(e.getEntity()==q.a||e.getEntity()==q.t))q.invalid=true;
    }
    private ScopedSandalphonDispel(){}
}
