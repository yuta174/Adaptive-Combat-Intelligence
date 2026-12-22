package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Authenticated unmastered True Dragon Blizzard: two native pulses within one paid Aura cycle. */
public final class ScopedFrostBlizzard implements AciApi.Adapter {
    static final ScopedFrostBlizzard INPUT=new ScopedFrostBlizzard();
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.magic.truedragon.frost.TrueDragonBlizzardMagic";
    public interface Hook {}
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:true_dragon_blizzard");
    private static final ResourceKey<MobEffect> CUE=ResourceKey.create(Registries.MOB_EFFECT,ID);
    private static final ResourceLocation MODIFIER=ResourceLocation.parse("tensura:chill");
    private static final ResourceKey<MobEffect> CHILL=ResourceKey.create(Registries.MOB_EFFECT,MODIFIER);
    private static final List<Holder<Attribute>> CHILL_ATTRIBUTES=List.of(Attributes.MOVEMENT_SPEED,Attributes.ATTACK_SPEED,Attributes.BLOCK_BREAK_SPEED);
    private static final String MARK="tensura_aci_frost_blizzard_chill";
    private static final int LAST=20, CHILL_TICKS=60, AMP=1;
    private static final double AP=2500D;
    private static final Map<Mob,Run> HOLDS=new WeakHashMap<>();
    private static final Map<MobEffectInstance,Residue> EFFECTS=new IdentityHashMap<>();
    private static final ThreadLocal<Run> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<StatusWrite> INSTALLING=new ThreadLocal<>();
    private static final ThreadLocal<StatusRemoval> RETIRING=new ThreadLocal<>();
    private static final class StatusWrite{
        final LivingEntity target;final MobEffectInstance incoming,expected;final Entity source;
        boolean entered,committing;
        StatusWrite(LivingEntity target,MobEffectInstance incoming,MobEffectInstance expected,Entity source){
            this.target=target;this.incoming=incoming;this.expected=expected;this.source=source;
        }
        boolean same(LivingEntity t,Holder<MobEffect> kind){return target==t&&incoming.is(kind);}
    }
    private record StatusRemoval(LivingEntity target,MobEffectInstance expected){}
    public record StatusAdmission(MobEffectInstance observed,boolean retireOwned){}
    private static final class Pin{
        static final boolean EXACT=OfflinePackProjectileProfile.matches()&&StockCastOwnership.pinnedPair()&&VerifiedLanes.pinnedCore();
    }
    private static final class Run{
        final Mob a,t;final ManasSkillInstance i;final SkillStorage book;final TickingSkill h;final ServerLevel w;final int key;
        int n=-1;boolean paid,payAttempt,entered,selected,struck,releasing,revoked;MobEffectInstance cue;
        Run(Mob a,Mob t,ManasSkillInstance i,SkillStorage book,TickingSkill h,int key){
            this.a=a;this.t=t;this.i=i;this.book=book;this.h=h;this.key=key;w=(ServerLevel)a.level();
        }
        boolean storage(){
            var slots=TensuraStorages.getAbilityFrom(a);
            return a.level()==w&&w.getServer().isSameThread()&&SkillAPI.getSkillsFrom(a)==book&&book.getSkill(ID).orElse(null)==i
                &&h.matches(i.getSkill(),0,key)&&book.getHeldSkills().stream().anyMatch(y->y==h)
                &&slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),0);
        }
    }
    private static final class Residue{
        final WeakReference<Mob> a,t;final WeakReference<ManasSkillInstance> i;final ServerLevel w;final UUID stamp=UUID.randomUUID();
        final Map<AttributeInstance,AttributeModifier> modifiers=new IdentityHashMap<>();
        long until;boolean revoked;
        Residue(Run r){a=new WeakReference<>(r.a);t=new WeakReference<>(r.t);i=new WeakReference<>(r.i);w=r.w;until=w.getGameTime()+CHILL_TICKS+1L;}
    }
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedFrostBlizzard&&!Settings.legacyNativeAdapters
            &&Pin.EXACT&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof Hook
            &&i.getSkill().getClass().getName().equals(IMPL);
    }
    private static Holder<MobEffect> chill(){return TensuraMobEffects.getReference(TensuraMobEffects.CHILL);}
    private static MobEffectInstance cue(Mob a){
        return a.getActiveEffects().stream().filter(x->x.getEffect().is(CUE)).findFirst().orElse(null);
    }
    private static boolean shape(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof Magic m)||!m.canLearnSkill(i,a)||m.getMagiculeCost(a,i,0)!=AP||m.getAuraCost(a,i,0)!=0D)return false;
        try{
            var f=m.getClass().getDeclaredMethod("cfg");if(!f.trySetAccessible())return false;
            var x=f.invoke(null);if(x==null)return false;var k=x.getClass();
            return k.getField("baseCost").getDouble(x)==AP&&k.getField("doublingTicks").getInt(x)==40
                &&k.getField("minRadius").getFloat(x)==4F&&k.getField("maxRadius").getFloat(x)==32F&&k.getField("rampTicks").getInt(x)==200
                &&k.getField("minDamage").getFloat(x)==75F&&k.getField("maxDamage").getFloat(x)==750F
                &&k.getField("chillTicks").getInt(x)==CHILL_TICKS&&k.getField("chillAmplifier").getInt(x)==AMP
                &&k.getField("masteryIntervalTicks").getInt(x)==100;
        }catch(ReflectiveOperationException|RuntimeException e){return false;}
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i,boolean origin){
        if(a==null||t==null||!matches(i)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||TensuraGameRules.canSkillGrief(w)||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||a.getTarget()!=t||t.getTarget()!=a||!a.hasLineOfSight(t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||a.isPassenger()||a.isVehicle()||a.isSleeping()
            ||a.isUsingItem()||a.isShiftKeyDown()||t.isInvulnerable()||!t.isPickable()||!t.canFreeze()
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.isMastered(a)
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!shape(a,i))return false;
        if(a.distanceToSqr(t)>(origin?12.25D:144D)||!loaded(w,a.getBoundingBox().inflate(8D)))return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean budget(Mob a){
        var d=TensuraStorages.getExistenceFrom(a);
        return d!=null&&Double.isFinite(d.getMagicule())&&Double.isFinite(d.getAura())&&d.getAura()>=AP+1D;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return a.getTarget() instanceof Mob t&&live(a,t,i,true)&&budget(a)
        &&!HOLDS.containsKey(a)&&cue(a)==null&&!t.hasEffect(chill())&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)
        &&!i.onCoolDown(0)&&i.canActivateSkill(a,0);}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return LAST+1;}
    public double priority(){return 74;}
    public double range(Mob a,ManasSkillInstance i){return 3.5D;}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double quote){return 0D;}
    static double auraQuote(){return AP;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static float ramp(int t){return net.minecraft.util.Mth.clamp((float)t/200F,0F,1F);}
    private static float radius(int t){return net.minecraft.util.Mth.lerp(ramp(t),4F,32F);}
    private static float damage(int t){return net.minecraft.util.Mth.lerp(ramp(t),75F,750F);}
    static boolean hold(Mob a,LivingEntity target,ManasSkillInstance i,SkillStorage book,TickingSkill h,int key){
        if(ACTIVE.get()!=null||!(target instanceof Mob t))return false;
        int n=h.getDuration();
        var f=HOLDS.get(a);
        if(f==null){
            if(n!=0||!candidate(a,i))return false;
            f=new Run(a,t,i,book,h,key);HOLDS.put(a,f);
        }
        if(f.revoked||f.i!=i||f.t!=t||f.h!=h||f.key!=key||n<0||n>LAST||n!=f.n+1||!f.storage()||!live(a,t,i,true)
            ||n>0&&!f.paid||cue(a)!=f.cue){
            if(f.storage()){ACTIVE.set(f);try{finishHold(f,n);}finally{ACTIVE.remove();}}else finish(a);
            return false;
        }
        f.n=n;f.entered=f.selected=f.struck=false;ACTIVE.set(f);
        boolean keep=false;
        try{
            boolean result=i.onHeld(a,n,0);
            keep=result&&f.paid&&!f.revoked&&n<LAST&&cue(a)==f.cue;
            if(!keep)finishHold(f,n);
            return keep;
        }finally{ACTIVE.remove();if(!keep)finish(a);}
    }
    private static void finishHold(Run f,int n){
        if(f.paid)NEXT.put(f.a,f.w.getGameTime()+60); // opportunity pacing; provider release has no cooldown
        if(f.storage()){
            f.releasing=true;try{f.book.handleSkillRelease(f.i,f.key,0,true);}finally{f.releasing=false;}
        }
        finish(f.a);
    }
    static void finish(Mob a){
        var f=HOLDS.get(a);
        if(f!=null&&f.cue!=null&&cue(a)==f.cue){
            var old=f.cue;
            retireExactly(a,old,()->a.removeEffect(old.getEffect()));
        }
        HOLDS.remove(a,f);
    }
    private static Run frame(LivingEntity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    private static boolean valid(Run f){return f!=null&&!f.revoked&&f.storage()&&live(f.a,f.t,f.i,true);}
    public static boolean held(LivingEntity a,ManasSkillInstance i,int n,int m,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(f.releasing||f.entered||f.i!=i||n!=f.n||m!=0||!valid(f))return false;
        f.entered=true;return stock.getAsBoolean();
    }
    public static void release(LivingEntity a,ManasSkillInstance i,int k,int m,Runnable stock){
        var f=frame(a);if(f==null){stock.run();return;}
        if(f.releasing&&f.i==i&&f.key==k&&m==0&&f.storage())stock.run();
    }
    public static boolean aura(LivingEntity a,double ap,double mp,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.entered||f.payAttempt||f.n!=0||ap!=AP||mp!=0D||!valid(f)||!budget(f.a))return true;
        f.payAttempt=true;var d=TensuraStorages.getExistenceFrom(a);double money=d.getMagicule(),aur=d.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==d&&d.getMagicule()==money&&Math.abs(aur-d.getAura()-AP)<1e-5D;
        return !f.paid||!valid(f);
    }
    public static boolean removeCue(LivingEntity a,Holder<MobEffect> type,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!type.is(CUE)||f.cue==null||cue(f.a)!=f.cue)return false;
        var old=f.cue;
        boolean b=retireExactly(a,old,stock);if(cue(f.a)!=old)f.cue=null;return b;
    }
    public static boolean addCue(LivingEntity a,MobEffectInstance e,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.paid||!valid(f)||!e.getEffect().is(CUE)||e.getDuration()!=6
            ||e.getAmplifier()!=net.minecraft.util.Mth.ceil(radius(f.n))||cue(f.a)!=f.cue||INSTALLING.get()!=null)return false;
        var old=f.cue;
        INSTALLING.set(new StatusWrite(a,e,old,null)); // native one-argument overload delegates with null source
        try{
            boolean b=stock.getAsBoolean();var live=cue(f.a);
            if(b&&(live==e||live==old))f.cue=live;
            return b&&live!=null&&(live==e||live==old);
        }finally{INSTALLING.remove();}
    }
    public static <T extends Entity> List<T> roster(LivingEntity a,Class<T> type,AABB box,Predicate<? super T> pred,
                                                    Function<Predicate<? super T>,List<T>> stock){
        var f=frame(a);if(f==null)return stock.apply(pred);
        double rad=radius(f.n);
        if(!f.paid||f.selected||f.n!=0&&f.n!=LAST||!valid(f)||!LivingEntity.class.equals(type)||!type.isInstance(f.t)
            ||!a.getBoundingBox().inflate(rad,Math.min(rad,12D),rad).equals(box)||!loaded(f.w,box))return List.of();
        var t=type.cast(f.t);var q=stock.apply(e->e==t&&pred.test(e));
        if(q.size()!=1||q.getFirst()!=t)return List.of();
        f.selected=true;return q;
    }
    public static boolean iframes(LivingEntity a,LivingEntity t){
        var f=frame(a);return f==null||f.paid&&f.selected&&f.t==t&&valid(f);
    }
    public static boolean hit(LivingEntity a,LivingEntity target,DamageSource s,float amount,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        if(!f.paid||!f.selected||f.struck||f.t!=target||!valid(f)||amount!=damage(f.n)||s.getEntity()!=a||!s.is(TensuraDamageTypes.ICE_ELEMENTAL)
            ||!(s instanceof TensuraDamageSource ts)||ts.tensura$getAbilityInstance()!=f.i||ts.tensura$getAbilityMode()!=0)return false;
        f.struck=stock.getAsBoolean();return f.struck;
    }
    private static TensuraMobEffectInstance metadata(MobEffectInstance e){return (TensuraMobEffectInstance)(Object)e;}
    private static UUID mark(MobEffectInstance e){
        if(e==null)return null;
        var n=metadata(e).tensura$getTag();return n!=null&&n.hasUUID(MARK)?n.getUUID(MARK):null;
    }
    public static boolean installChill(LivingEntity t,MobEffectInstance e,Entity owner,BooleanSupplier stock){
        var raw=ACTIVE.get();if(raw==null||owner!=raw.a)return stock.getAsBoolean();
        var f=raw;
        if(!f.paid||!f.struck||t!=f.t||!valid(f)||!e.is(chill())||e.getDuration()!=CHILL_TICKS||e.getAmplifier()!=AMP
            ||INSTALLING.get()!=null)return false;
        var old=t.getEffect(chill());var l=old==null?new Residue(f):EFFECTS.get(old);
        if(l==null||l.a.get()!=f.a||l.t.get()!=f.t||l.i.get()!=f.i||l.revoked)return false;
        for(var attr:CHILL_ATTRIBUTES){
            var x=t.getAttribute(attr);
            if(x!=null&&x.getModifier(MODIFIER)!=l.modifiers.get(x))return false;
        }
        var tag=metadata(e).tensura$getOrCreateTag();tag.putUUID(MARK,l.stamp);
        INSTALLING.set(new StatusWrite(t,e,old,owner));
        try{
            boolean b=stock.getAsBoolean();var cur=t.getEffect(chill());
            if(b&&(cur==e||cur==old)){
                metadata(cur).tensura$getOrCreateTag().putUUID(MARK,l.stamp);
                l.until=f.w.getGameTime()+CHILL_TICKS+1L;
                l.modifiers.clear();
                for(var attr:CHILL_ATTRIBUTES){
                    var x=t.getAttribute(attr);if(x!=null&&x.getModifier(MODIFIER)!=null)l.modifiers.put(x,x.getModifier(MODIFIER));
                }
                EFFECTS.put(cur,l);
                return true;
            }
            return false;
        }finally{INSTALLING.remove();}
    }
    private static StatusWrite write(LivingEntity t,Holder<MobEffect> kind){
        var s=INSTALLING.get();return s!=null&&s.same(t,kind)?s:null;
    }
    private static boolean own(LivingEntity t,MobEffectInstance current){
        if(current==null)return false;
        if(current.getEffect().is(CUE))return t instanceof Mob m&&HOLDS.get(m)!=null&&HOLDS.get(m).cue==current;
        if(!current.getEffect().is(CHILL))return false;
        var l=EFFECTS.get(current);return l!=null&&l.t.get()==t&&l.stamp.equals(mark(current));
    }
    public static boolean admitStatus(LivingEntity t,MobEffectInstance incoming,Entity owner){
        var s=write(t,incoming.getEffect());
        if(s==null)return true;
        if(s.committing)return false; // only block same-holder reentry during the exact native commit
        if(s.incoming!=incoming)return true; // let genuine foreign admission proceed during applicability/Added
        if(s.entered||s.source!=owner)return false;
        s.entered=true;return true; // same carrier cannot replay via applicability/Added
    }
    private static boolean interests(LivingEntity t,MobEffectInstance incoming){
        var k=incoming.getEffect();
        return (k.is(CUE)||k.is(CHILL))&&t.level() instanceof ServerLevel w&&w.getServer().isSameThread();
    }
    public static StatusAdmission observedStatus(LivingEntity t,MobEffectInstance incoming,Object observed){
        if(!interests(t,incoming))return null;
        var old=(MobEffectInstance)observed;
        var s=write(t,incoming.getEffect());
        boolean scoped=s!=null&&s.incoming==incoming;
        return scoped||own(t,old)?new StatusAdmission(old,!scoped):null;
    }
    public static boolean commitStatus(LivingEntity t,MobEffectInstance incoming,StatusAdmission plan,boolean put){
        if(!interests(t,incoming))return true;
        var kind=incoming.getEffect();var s=write(t,kind);
        if(s!=null&&s.incoming==incoming){
            var f=ACTIVE.get();
            if(plan==null||plan.retireOwned||!s.entered||s.committing||plan.observed!=s.expected
                ||t.getEffect(kind)!=s.expected||put!=(s.expected==null)||!valid(f))return false;
            s.committing=true;return true;
        }
        if(s!=null&&s.committing)return false;
        if(plan==null){
            // Added may have started an independent native operation; never overwrite a new ACI carrier.
            return !own(t,t.getEffect(kind));
        }
        if(!put||!plan.retireOwned||t.getEffect(kind)!=plan.observed||!own(t,plan.observed))return false;
        // The foreign operation already passed applicability and posted Added. Only here try removal.
        return retireExactly(t,plan.observed,()->t.removeEffect(kind))&&t.getEffect(kind)==null;
    }
    public static boolean forceStatus(LivingEntity t,MobEffectInstance incoming){
        if(!interests(t,incoming))return true;
        var kind=incoming.getEffect();var s=write(t,kind);
        if(s!=null&&(s.committing||s.incoming==incoming))return false; // Blizzard itself never uses forced admission
        var old=t.getEffect(kind);
        return !own(t,old)||retireExactly(t,old,()->t.removeEffect(kind))&&t.getEffect(kind)==null;
    }
    private static boolean retireExactly(LivingEntity t,MobEffectInstance e,BooleanSupplier stock){
        var kind=e.getEffect();var prior=RETIRING.get();
        if(t.getEffect(kind)!=e||prior!=null&&prior.target==t&&prior.expected.is(kind))return false;
        RETIRING.set(new StatusRemoval(t,e));
        try{return stock.getAsBoolean();}finally{if(prior==null)RETIRING.remove();else RETIRING.set(prior);}
    }
    public static boolean canRemoveCarrier(LivingEntity t,Holder<MobEffect> kind){
        var r=RETIRING.get();
        return r==null||r.target!=t||!r.expected.is(kind)||t.getEffect(kind)==r.expected;
    }
    public static void removeChillModifiers(MobEffectInstance e,Runnable vanilla){
        var l=EFFECTS.get(e);
        if(l==null||!l.stamp.equals(mark(e))){vanilla.run();return;}
        // The native status owns these exact objects, not the shared name on the attribute.
        for(var p:l.modifiers.entrySet())if(p.getKey().getModifier(MODIFIER)==p.getValue())p.getKey().removeModifier(MODIFIER);
    }
    public static boolean saveChill(MobEffectInstance e){
        var l=EFFECTS.get(e);return l==null||!l.stamp.equals(mark(e));
    }
    public static ListTag saveAttrs(LivingEntity t,ListTag list){
        var e=t.getEffect(chill());var l=EFFECTS.get(e);
        if(l==null||!l.stamp.equals(mark(e)))return list;
        for(var p:l.modifiers.entrySet()){
            if(p.getKey().getModifier(MODIFIER)!=p.getValue())continue; // a foreign replacement serializes normally
            var key=p.getKey().getAttribute().unwrapKey().orElse(null);if(key==null)continue;
            CompoundTag encoded=p.getValue().save();
            for(int n=0;n<list.size();n++){
                var a=list.getCompound(n);if(!a.getString("id").equals(key.location().toString()))continue;
                var mods=a.getList("modifiers",Tag.TAG_COMPOUND);
                for(int j=mods.size()-1;j>=0;j--)if(encoded.equals(mods.getCompound(j)))mods.remove(j);
            }
        }
        return list;
    }
    public static boolean tickChill(LivingEntity t,int amp,BooleanSupplier stock){
        var e=t.getEffect(chill());var token=mark(e);if(token==null)return stock.getAsBoolean();
        if(t.level().isClientSide())return stock.getAsBoolean();
        var l=EFFECTS.get(e);return l!=null&&!l.revoked&&l.stamp.equals(token)&&l.t.get()==t&&l.w==t.level()
            &&l.w.getGameTime()<l.until&&l.w.getServer().isSameThread()&&amp==AMP&&e.getAmplifier()==AMP
            &&e.getDuration()<=CHILL_TICKS&&live(l.a.get(),l.t.get(),l.i.get(),false)&&stock.getAsBoolean();
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||e.getEntity().level().isClientSide())return;
        for(var f:List.copyOf(HOLDS.values()))if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
        for(var x:List.copyOf(EFFECTS.values()))if(e.getEntity()==x.a.get()&&e.getNewAboutToBeSetTarget()!=x.t.get()
            ||e.getEntity()==x.t.get()&&e.getNewAboutToBeSetTarget()!=x.a.get())x.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel().isClientSide())return;
        for(var f:List.copyOf(HOLDS.values()))if(e.getEntity()==f.a||e.getEntity()==f.t)f.revoked=true;
        for(var x:List.copyOf(EFFECTS.values()))if(e.getEntity()==x.a.get()||e.getEntity()==x.t.get())x.revoked=true;
    }
    static void sweep(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        long tick=e.getServer().getTickCount();if(tick%10!=0)return;
        EFFECTS.forEach((i,l)->{if(l.w.getServer()!=e.getServer())return;var t=l.t.get();
            if(t!=null&&t.getEffect(chill())==i&&mark(i)!=null&&(l.revoked||l.w.getGameTime()>=l.until||!live(l.a.get(),t,l.i.get(),false))){
                // Remove outside the map traversal below.
                l.revoked=true;
            }});
        for(var pair:new IdentityHashMap<>(EFFECTS).entrySet()){
            var l=pair.getValue();var t=l.t.get();var i=pair.getKey();
            if(l.w.getServer()!=e.getServer())continue;
            if(t==null||t.getEffect(chill())!=i||mark(i)==null){EFFECTS.remove(i);continue;}
            if(l.revoked&&retireExactly(t,i,()->t.removeEffect(chill())))EFFECTS.remove(i);
        }
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        EFFECTS.entrySet().removeIf(p->p.getValue().w.getServer()==e.getServer());
        for(var f:List.copyOf(HOLDS.values()))if(f.w.getServer()==e.getServer())finish(f.a);
    }
}
