package dev.tensura.aci;

import com.github.hvnbael.trnightmare.entity.boundless.LimitlessHelper;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.OrcLordEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.IAbility;
import io.github.manasmods.tensura.storage.ep.IExistence;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.warden.Warden;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

/** Unmastered Never Zero: one paid native response to an original Warden melee. */
public final class ScopedBoundlessNeverZero {
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.skill.unique.BoundlessSkill";
    public interface ProviderWoven {}
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:boundless");
    private static final ResourceLocation REGEN=ResourceLocation.parse("tensura:self_regeneration");
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);
    }
    private record Hit(OrcLordEntity defender,Warden attacker,ServerLevel world,DamageSource source,long time) {}
    private static final class Episode {
        final Hit m;final float before;final MobEffectInstance healing;
        boolean entered,inside,attempt;
        DamageContainer container;int incomingDepth;float eventRaw;
        Frame f;
        Episode(Hit m){this.m=m;before=m.defender.getHealth();healing=healing(m.defender);}
    }
    private static final class Frame {
        final Episode e;final ManasSkillInstance i;final SkillStorage book;final NativeSlot slot;final IAbility bar;
        final IExistence pool;final float raw;final double mp,ap,fee;
        boolean provider,reading,asked,eligible,charging,tried,paid,cue,nativeBlock,canceled;
        Frame(Episode e,ManasSkillInstance i,SkillStorage book,NativeSlot slot,IAbility bar,IExistence pool,float raw){
            this.e=e;this.i=i;this.book=book;this.slot=slot;this.bar=bar;this.pool=pool;this.raw=raw;
            mp=pool.getMagicule();ap=pool.getAura();fee=(double)raw*25D;
        }
    }
    private static final ThreadLocal<Episode> ORIGINAL=new ThreadLocal<>();
    private static final ThreadLocal<Frame> LIVE=new ThreadLocal<>();
    private ScopedBoundlessNeverZero(){}
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedBoundlessNeverZero
            &&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static boolean source(Hit m){
        var s=m.source;
        return s!=null&&s.is(DamageTypes.MOB_ATTACK)&&s.isDirect()&&s.getEntity()==m.attacker&&s.getDirectEntity()==m.attacker
            &&!s.is(DamageTypeTags.IS_PROJECTILE)&&!s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            &&s instanceof TensuraDamageSource t&&t.tensura$getAbilityInstance()==null
            &&TensuraDamageHelper.isPhysicalAttack(s)&&!TensuraDamageHelper.isTensuraMagic(s)
            &&t.tensura$getSkillType()!=io.github.manasmods.tensura.ability.skill.Skill.SkillType.ULTIMATE;
    }
    private static MobEffectInstance healing(LivingEntity a){
        return a.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.SELF_REGENERATION));
    }
    private static boolean nativeRegeneration(OrcLordEntity a){
        if(a.getActiveEffects().isEmpty())return true;
        var e=healing(a);var b=SkillAPI.getSkillsFrom(a);
        var i=b==null?null:b.getSkill(REGEN).orElse(null);
        return e!=null&&a.getActiveEffects().size()==1&&i!=null&&i.isToggled()&&!i.shouldRemove()
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&i.getOwningStorage()==b&&b.getOwner()==a
            &&"io.github.manasmods.tensura.ability.skill.common.SelfRegenerationSkill".equals(i.getSkill().getClass().getName())
            &&e.getDuration()>0&&e.getDuration()<=250&&e.getAmplifier()>=0&&e.getAmplifier()<=2
            &&!e.isAmbient()&&!e.isVisible()&&!e.showIcon();
    }
    private static boolean same(Hit m){
        var a=m.defender;var t=m.attacker;var w=m.world;
        return enabled()&&w.getServer().isSameThread()&&a.level()==w&&t.level()==w&&w.getGameTime()==m.time
            &&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t&&!a.isRemoved()&&!t.isRemoved()
            &&ScopedNightmareSlotReactions.ordinary(a,t)&&Combat.ordinaryMovementMob(a)&&Combat.eligibleBaseDelayedAttack(a,t)
            &&!Combat.operatorDisabled(a)&&!SpellcraftPriority.blocks(a)&&!a.hasInfiniteMaterials()&&!t.hasInfiniteMaterials()
            &&a.onGround()&&t.onGround()&&!a.isBaby()&&!a.isInLiquid()&&!t.isInLiquid()
            &&!a.isSleeping()&&!a.isUsingItem()&&!t.isUsingItem()&&!a.isInvulnerable()&&!t.isInvulnerable()
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&a.getAbsorptionAmount()==0F
            &&nativeRegeneration(a)&&t.getMainHandItem().isEmpty()&&t.getOffhandItem().isEmpty()
            &&t.distanceToSqr(a)<=25D&&t.hasLineOfSight(a)&&w.getNearestPlayer(a,48D)==null&&w.getNearestPlayer(t,48D)==null
            &&ScopedNuclearProtection.clear(a)&&source(m);
    }
    private static boolean incoming(float raw){return Float.isFinite(raw)&&raw>0F&&raw<=48F;}
    public static boolean melee(Mob attacker,Entity receiver,DamageSource s,float raw,BooleanSupplier stock){
        if(!enabled()||attacker.getClass()!=Warden.class||receiver==null||receiver.getClass()!=OrcLordEntity.class
            ||!(attacker.level() instanceof ServerLevel w)||!incoming(raw)||ORIGINAL.get()!=null)return stock.getAsBoolean();
        var m=new Hit((OrcLordEntity)receiver,(Warden)attacker,w,s,w.getGameTime());
        var a=m.defender;
        if(!same(m)||!Float.isFinite(a.getHealth())||a.getHealth()<=raw+1F||a.invulnerableTime>0)
            return stock.getAsBoolean();
        var receiverFrame=new Episode(m);
        ORIGINAL.set(receiverFrame);
        try{
            boolean r=stock.getAsBoolean();
            var f=receiverFrame.f;
            if(!r&&f!=null&&f.nativeBlock&&f.paid&&f.canceled&&f.cue&&a.getHealth()==receiverFrame.before
                &&same(m)&&healing(a)==receiverFrame.healing&&f.pool==TensuraStorages.getExistenceFrom(a)&&f.pool.getMagicule()==f.mp-f.fee
                &&f.pool.getAura()==f.ap)Combat.directOutcome(a,m.attacker,ID,true);
            return r;
        }finally{ORIGINAL.remove();}
    }
    public static <T> T window(LivingEntity a,DamageSource s,float raw,Supplier<T> stock){
        var f=ORIGINAL.get();
        if(f==null||f.incomingDepth!=1||f.container==null||f.entered||f.m.defender!=a||f.m.source!=s||!incoming(raw)||!same(f.m))return stock.get();
        f.entered=true;f.inside=true;f.eventRaw=raw;
        try{return stock.get();}finally{f.inside=false;}
    }
    private static boolean learned(Episode e,ManasSkillInstance i,SkillStorage b){
        var a=e.m.defender;
        return i!=null&&ID.equals(i.getSkillId())&&i.getSkill() instanceof TensuraSkill sk&&sk instanceof ProviderWoven
            &&IMPL.equals(sk.getClass().getName())&&b!=null&&b.getOwner()==a&&b==i.getOwningStorage()
            &&SkillAPI.getSkillsFrom(a)==b&&b.getSkill(ID).orElse(null)==i&&b.getHeldSkills().isEmpty()
            &&!i.shouldRemove()&&!i.isTemporarySkill()&&!i.isSubInstance()&&i.getParentSkill()==null&&!i.isToggled()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&!i.isMastered(a)&&i.getModes()==4
            &&!i.onCoolDown(0)&&sk.getMagiculeCost(a,i,0)==0D&&sk.getAuraCost(a,i,0)==0D;
    }
    private static boolean below(Hit m){
        double our=LimitlessHelper.ep(m.defender),other=LimitlessHelper.ep(m.attacker);
        return Double.isFinite(our)&&Double.isFinite(other)&&our>0D&&other>0D&&other<our*.75D;
    }
    private static boolean nativeConfig(){
        var c=LimitlessHelper.cfg();
        return c!=null&&c.blockCostMultiplier==25D;
    }
    private static boolean original(Frame f){
        var m=f.e.m;var a=m.defender;
        return LIVE.get()==f&&ORIGINAL.get()==f.e&&f.e.inside&&f.e.incomingDepth==1&&f.e.eventRaw==f.raw&&same(m)&&healing(a)==f.e.healing&&a.getHealth()==f.e.before
            &&incoming(f.raw)&&a.getHealth()>f.raw+1F&&learned(f.e,f.i,f.book)&&nativeConfig()
            &&(!LimitlessHelper.hasSixEyes(a)||!LimitlessHelper.isAbsoluteToggled(a))&&below(m)
            &&TensuraStorages.getExistenceFrom(a)==f.pool&&TensuraStorages.getAbilityFrom(a)==f.bar
            &&f.bar.getActivePreset()==f.slot.preset()&&f.pool.getAura()==f.ap;
    }
    private static boolean noSlot(Frame f){
        var l=f.bar.getAbilitySlots(f.slot.preset());int n=f.slot.index();
        return n>=0&&n<l.size()&&l.get(n)==f.slot.original()&&f.slot.original().isEmpty()
            &&!f.bar.isAbilityInActivePreset(f.i.getSkill());
    }
    public static boolean learned(ManasSkillInstance i,LivingEntity a,DamageSource s,float raw,BooleanSupplier stock){
        var e=ORIGINAL.get();
        if(e==null||!e.inside||e.incomingDepth!=1||e.eventRaw!=raw||e.attempt||e.m.defender!=a||e.m.source!=s||!incoming(raw)||!same(e.m)
            ||LIVE.get()!=null||i==null||!ID.equals(i.getSkillId())||a.getHealth()!=e.before||a.getHealth()<=raw+1F)
            return stock.getAsBoolean();
        var d=e.m.defender;var book=SkillAPI.getSkillsFrom(d);
        var bar=TensuraStorages.getAbilityFrom(d);var x=TensuraStorages.getExistenceFrom(d);
        if(!learned(e,i,book)||bar==null||x==null||bar.isAbilityInActivePreset(i.getSkill())||!nativeConfig()
            ||LimitlessHelper.hasSixEyes(a)&&LimitlessHelper.isAbsoluteToggled(a)||!below(e.m)
            ||!Double.isFinite(x.getMagicule())||x.getMagicule()<raw*25D||!Double.isFinite(x.getAura())||x.getAura()<0D
            ||!i.canInteractSkill(a)||!i.canActivateSkill(a,0))return stock.getAsBoolean();
        var plan=NativeSlot.choose(d,i,0,true);
        if(plan==null||!plan.temporary()||plan.original().getSkill()!=null)return stock.getAsBoolean();
        var f=new Frame(e,i,book,plan,bar,x,raw);
        e.attempt=true;e.f=f;LIVE.set(f);
        try{
            boolean result=stock.getAsBoolean();
            f.nativeBlock=!result&&f.provider&&f.paid&&f.cue;
            return result;
        }finally{LIVE.remove();}
    }
    public static boolean provider(ManasSkillInstance i,LivingEntity a,DamageSource s,float raw,BooleanSupplier stock){
        var f=LIVE.get();
        if(f==null||f.i!=i||f.e.m.defender!=a)return stock.getAsBoolean();
        // Never expose the borrowed slot to a reentrant provider call.
        if(f.provider)return f.reading?true:stock.getAsBoolean();
        if(f.e.m.source!=s||raw!=f.raw||!original(f)||!noSlot(f)||f.pool.getMagicule()!=f.mp)return stock.getAsBoolean();
        f.provider=true;
        boolean nativeResult=stock.getAsBoolean();
        return f.eligible&&!f.paid?true:nativeResult;
    }
    public static boolean active(ManasSkillInstance i,LivingEntity a,DamageSource s,float raw,BooleanSupplier stock){
        var f=LIVE.get();
        if(f==null||f.i!=i||f.e.m.defender!=a)return stock.getAsBoolean();
        if(!f.provider||f.e.m.source!=s||raw!=f.raw)return stock.getAsBoolean();
        if(f.asked||!original(f)||!noSlot(f)||f.pool.getMagicule()!=f.mp)return false;
        f.asked=true;f.reading=true;
        try{
            // Exact native isInSlot query; no event, press, fee, tick, UI or save inside this borrowed window.
            f.eligible=f.slot.perform(f.e.m.defender,i,0,stock);
        }finally{f.reading=false;}
        return f.eligible&&original(f)&&noSlot(f)&&f.pool.getMagicule()==f.mp;
    }
    public static double charge(LivingEntity a,double fee,ManasSkillInstance i,DamageSource s,float raw,DoubleSupplier stock){
        var f=LIVE.get();
        if(f==null||f.i!=i||f.e.m.defender!=a||f.e.m.source!=s||raw!=f.raw)return stock.getAsDouble();
        if(!f.provider||!f.eligible||f.tried||f.reading||f.charging||fee!=f.fee||!original(f)||!noSlot(f)
            ||fee<=0D||f.pool.getMagicule()!=f.mp||f.mp<fee)return fee;
        f.tried=true;f.charging=true;
        try{
            double unpaid=stock.getAsDouble();
            f.paid=unpaid==0D&&f.pool.getMagicule()==f.mp-fee&&f.pool.getAura()==f.ap;
            return unpaid;
        }finally{f.charging=false;}
    }
    public static void ripple(LivingEntity a,DamageSource s,ManasSkillInstance i,Runnable stock){
        var f=LIVE.get();
        if(f==null||f.i!=i||f.e.m.defender!=a||f.e.m.source!=s){stock.run();return;}
        if(!f.provider||!f.paid||f.cue||f.pool.getMagicule()!=f.mp-f.fee||!original(f)||!noSlot(f))return;
        f.cue=true;stock.run();
    }
    public static boolean incoming(LivingEntity a,DamageContainer container,BooleanSupplier stock){
        var e=ORIGINAL.get();
        if(e==null)return stock.getAsBoolean();
        boolean first=e.container==null&&e.incomingDepth==0&&container!=null&&e.m.defender==a&&e.m.source==container.getSource();
        if(first)e.container=container;
        ++e.incomingDepth;
        try{
            boolean canceled=stock.getAsBoolean();
            if(first&&canceled&&e.f!=null&&e.f.nativeBlock)e.f.canceled=true;
            return canceled;
        }finally{--e.incomingDepth;}
    }
}
