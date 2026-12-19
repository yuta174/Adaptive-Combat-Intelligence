package dev.tensura.aci;

import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import java.util.function.Predicate;
import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Session-only provenance for first native Hybrid debuffs; no invented source or serialized lease. */
public final class ScopedNightmareHybridStatus {
    public interface EffectBridge {
        boolean aci$nativePromoteForeign(MobEffectInstance foreign);
        MobEffectInstance aci$foreignHidden();
    }
    public interface OwnerBridge {void aci$nativeEffectRemoved(MobEffectInstance effect);}
    private static final Map<MobEffectInstance,Mark> MARKS=new IdentityHashMap<>();
    private static final Map<LivingEntity,Set<Mark>> TARGETS=new IdentityHashMap<>();
    private static final ThreadLocal<Install> INSTALL=new ThreadLocal<>();
    private static final ThreadLocal<Tick> TICK=new ThreadLocal<>();
    private static final ThreadLocal<Refresh> REFRESH=new ThreadLocal<>();
    private record Refresh(Mark existing,MobEffectInstance incoming){}
    private record Tick(LivingEntity target,Tick outer){}
    private record NativeSource(LivingEntity caster,ManasSkill ability,int mode,MobEffectInstance expected){}
    private static final class Install {
        final Object owner;final LivingEntity t;final ServerLevel w;final Holder<MobEffect> kind;
        final int duration,amp;final BooleanSupplier authority;
        NativeSource attribution;
        Mark proposed;
        Install(Object owner,LivingEntity t,ServerLevel w,Holder<MobEffect> kind,int duration,int amp,BooleanSupplier authority){
            this.owner=owner;this.t=t;this.w=w;this.kind=kind;this.duration=duration;this.amp=amp;this.authority=authority;
        }
    }
    public static final class Mark {
        final Install origin;final MobEffectInstance nativeEffect;
        long until;
        boolean revoked,stripped,committed;
        Mark(Install i,MobEffectInstance nativeEffect){
            origin=i;this.nativeEffect=nativeEffect;until=i.w.getGameTime()+i.duration+1;
        }
    }
    private static final class Collided extends RuntimeException {Collided(){super(null,null,false,false);}}
    private static TensuraMobEffectInstance meta(MobEffectInstance instance){return (TensuraMobEffectInstance)(Object)instance;}
    private static boolean metadata(MobEffectInstance e){
        var m=meta(e);return m.tensura$getSource()==null&&m.tensura$getSourceAbility()==null&&!m.tensura$hasTag()&&!m.tensura$shouldOverride();
    }
    private static boolean provenance(Install i,MobEffectInstance e){
        if(i.attribution==null)return metadata(e);
        var a=i.attribution;var nativeData=meta(e);var slot=nativeData.tensura$getSourceAbility();
        return e==a.expected&&a.caster.getUUID().equals(nativeData.tensura$getSource())&&slot!=null
            &&slot.getSkill()==a.ability&&slot.getMode()==a.mode;
    }
    private static boolean pure(Mark mark){
        var i=mark.origin;var e=mark.nativeEffect;
        return e.is(i.kind)&&e.getAmplifier()==i.amp&&!e.isInfiniteDuration()&&e.getDuration()>=0&&e.getDuration()<=i.duration&&provenance(i,e);
    }
    private static boolean live(Mark mark,LivingEntity t){
        var i=mark.origin;
        return mark.committed&&!mark.revoked&&t==i.t&&t.level()==i.w&&i.w.getServer().isSameThread()
            &&i.w.getGameTime()<mark.until&&t.getEffect(i.kind)==mark.nativeEffect&&MARKS.get(mark.nativeEffect)==mark
            &&pure(mark)&&i.authority.getAsBoolean();
    }
    public static void run(Object owner,LivingEntity t,Holder<MobEffect> kind,float seconds,int amp,
            BooleanSupplier authority,Runnable nativeHelper){
        int duration=Math.round(seconds*20);
        if(INSTALL.get()!=null||!(t.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||duration<1||duration>80||amp<0||amp>1||t.hasEffect(kind)||!authority.getAsBoolean())return;
        var i=new Install(owner,t,w,kind,duration,amp,authority);
        INSTALL.set(i);try{nativeHelper.run();}catch(Collided ignored){}finally{INSTALL.remove();}
    }
    /** Exact plain native add/update. Only an already-owned identical visible carrier may refresh. */
    public static boolean plainRefresh(Object owner,LivingEntity t,MobEffectInstance incoming,int duration,int amp,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        return plainRefresh(owner,t,incoming,duration,amp,80,authority,nativeAdd);
    }
    static boolean acidRefresh(Object owner,LivingEntity t,MobEffectInstance incoming,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        if(!incoming.is(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(
                io.github.manasmods.tensura.registry.effect.TensuraMobEffects.CORROSION)))return false;
        return plainRefresh(owner,t,incoming,100,0,100,authority,nativeAdd);
    }
    private static boolean plainRefresh(Object owner,LivingEntity t,MobEffectInstance incoming,int duration,int amp,int max,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        if(INSTALL.get()!=null||REFRESH.get()!=null||!(t.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||incoming==null||duration<1||duration>max||amp<0||amp>1||!metadata(incoming)
            ||incoming.getDuration()!=duration||incoming.getAmplifier()!=amp||!authority.getAsBoolean())return false;
        var kind=incoming.getEffect();var current=t.getEffect(kind);
        if(current==null){
            var i=new Install(owner,t,w,kind,duration,amp,authority);
            INSTALL.set(i);try{return nativeAdd(t,incoming,nativeAdd);}
            catch(Collided ignored){return false;}finally{INSTALL.remove();}
        }
        var mark=MARKS.get(current);
        if(mark==null||mark.origin.owner!=owner||mark.origin.attribution!=null||mark.origin.duration!=duration||mark.origin.amp!=amp
            ||!live(mark,t)||!(incoming instanceof EffectBridge bridge)||bridge.aci$foreignHidden()!=null)return false;
        REFRESH.set(new Refresh(mark,incoming));
        try{
            boolean changed=nativeAdd.getAsBoolean();
            if(changed&&t.getEffect(kind)==current&&MARKS.get(current)==mark&&pure(mark)&&authority.getAsBoolean())
                mark.until=w.getGameTime()+duration+1;
            return changed&&live(mark,t);
        }catch(Collided ignored){return false;}finally{REFRESH.remove();}
    }
    public static boolean availablePlain(Object owner,LivingEntity t,Holder<MobEffect> kind){
        var effect=t.getEffect(kind);if(effect==null)return true;
        var mark=MARKS.get(effect);return mark!=null&&mark.origin.owner==owner&&mark.origin.attribution==null&&live(mark,t);
    }
    /** An exact source-bearing native Fear instance from the scoped Mortal body; no fabricated UUID or slot. */
    public static boolean runSourced(Object owner,LivingEntity caster,LivingEntity t,ManasSkill skill,int mode,
            MobEffectInstance effect,BooleanSupplier authority,BooleanSupplier nativeAdd){
        return runSourcedTyped(owner,caster,t,skill,mode,effect,200,64,authority,nativeAdd);
    }
    public static boolean runSourcedHaki(Object owner,LivingEntity caster,LivingEntity t,ManasSkill skill,int mode,
            MobEffectInstance effect,BooleanSupplier authority,BooleanSupplier nativeAdd){
        if(mode!=0&&mode!=2)return false;
        return runSourcedNative(owner,caster,t,skill,mode,effect,200,64,authority,nativeAdd);
    }
    public static boolean runSourcedTyped(Object owner,LivingEntity caster,LivingEntity t,ManasSkill skill,int mode,
            MobEffectInstance effect,int expectedDuration,int maxAmplifier,BooleanSupplier authority,BooleanSupplier nativeAdd){
        return mode==0&&runSourcedNative(owner,caster,t,skill,mode,effect,expectedDuration,maxAmplifier,authority,nativeAdd);
    }
    private static boolean runSourcedNative(Object owner,LivingEntity caster,LivingEntity t,ManasSkill skill,int mode,
            MobEffectInstance effect,int expectedDuration,int maxAmplifier,BooleanSupplier authority,BooleanSupplier nativeAdd){
        if(INSTALL.get()!=null||!(t.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||expectedDuration<1||expectedDuration>200||maxAmplifier<0||maxAmplifier>64
            ||effect.getDuration()!=expectedDuration||effect.getAmplifier()<0||effect.getAmplifier()>maxAmplifier
            ||t.hasEffect(effect.getEffect())||!authority.getAsBoolean())return false;
        var i=new Install(owner,t,w,effect.getEffect(),expectedDuration,effect.getAmplifier(),authority);
        i.attribution=new NativeSource(caster,skill,mode,effect);
        INSTALL.set(i);
        try{return nativeAdd.getAsBoolean()&&i.proposed!=null&&i.proposed.committed&&live(i.proposed,t);}
        catch(Collided declined){return false;}
        finally{INSTALL.remove();}
    }
    /** Called at the exact stock addEffect after provider source and ability have been attached. */
    public static boolean sourcedInstall(LivingEntity t,MobEffectInstance e,UUID source,ManasSkill skill,int mode,BooleanSupplier original){
        var i=INSTALL.get();if(i==null||i.attribution==null||i.attribution.expected!=e)return original.getAsBoolean();
        var a=i.attribution;
        return t==i.t&&a.caster.getUUID().equals(source)&&a.ability==skill&&a.mode==mode&&nativeAdd(t,e,original);
    }
    /** Wraps the unique call in HybridDragon.effect after native construction. */
    public static boolean nativeAdd(LivingEntity t,MobEffectInstance e,BooleanSupplier nativeAdd){
        var i=INSTALL.get();
        if(i==null||i.proposed!=null)return nativeAdd.getAsBoolean();
        if(t!=i.t||t.level()!=i.w||!e.is(i.kind)||e.getDuration()!=i.duration||e.getAmplifier()!=i.amp
            ||t.hasEffect(i.kind)||!provenance(i,e)||!i.authority.getAsBoolean()
            ||!(t instanceof OwnerBridge)||!(e instanceof EffectBridge))return false;
        var mark=new Mark(i,e);i.proposed=mark;
        MARKS.put(e,mark);TARGETS.computeIfAbsent(t,k->Collections.newSetFromMap(new IdentityHashMap<>())).add(mark);
        boolean placed=false;
        try{
            placed=nativeAdd.getAsBoolean();
            mark.committed=placed&&MARKS.get(e)==mark&&t.getEffect(i.kind)==e;
            if(mark.committed&&!live(mark,t))retireOne(mark);
            return mark.committed;
        }catch(Collided declined){return false;}
        finally{if(!mark.committed)detach(mark);}
    }
    /** NeoForge Added listeners may install a genuine status reentrantly before the native put. */
    public static Object beforeNativePut(LivingEntity victim,Map<?,?> map,Object key,Object value,Supplier<Object> nativePut){
        var refresh=REFRESH.get();
        if(refresh!=null&&refresh.incoming==value)throw new Collided(); // Never a fresh/unmarked insert during a refresh.
        var i=INSTALL.get();
        if(i==null||i.proposed==null||i.proposed.nativeEffect!=value)return nativePut.get();
        if(i.t!=victim||victim.level()!=i.w||!i.kind.equals(key)||map.get(key)!=null||victim.hasEffect(i.kind)
            ||i.proposed.revoked||MARKS.get(i.proposed.nativeEffect)!=i.proposed||!i.authority.getAsBoolean()
            ||!pure(i.proposed))throw new Collided();
        return nativePut.get();
    }
    /** Called by the one existing MobEffectInstance.update wrapper. Null preserves its native path. */
    public static Boolean merge(MobEffectInstance current,MobEffectInstance incoming){
        var refresh=REFRESH.get();
        if(refresh!=null&&refresh.incoming==incoming){
            // Keep native update semantics and keep this existing exact mark only.
            return current==refresh.existing.nativeEffect&&live(refresh.existing,refresh.existing.origin.t)?null:false;
        }
        if(MARKS.isEmpty())return null;
        // An owned incoming instance never combines with any existing effect.
        if(MARKS.containsKey(incoming)&&incoming!=current)return false;
        var old=MARKS.get(current);
        if(old==null||current==incoming)return null;
        var i=old.origin;
        if(i.t.getEffect(i.kind)!=current){detach(old);return null;}
        if(!incoming.is(i.kind)||!(current instanceof EffectBridge details))return false;
        // Reuse vanilla setDetailsFrom, including Tensura's existing native metadata copy.
        // This genuine incoming becomes the full visible record; never keep a hidden owned layer.
        if(!details.aci$nativePromoteForeign(incoming))return false;
        detach(old);return true;
    }
    private static void detach(Mark mark){
        var t=mark.origin.t;
        if(MARKS.remove(mark.nativeEffect,mark)){
            var set=TARGETS.get(t);
            if(set!=null){set.remove(mark);if(set.isEmpty())TARGETS.remove(t);}
        }
    }
    private static boolean ticking(LivingEntity t){
        for(var f=TICK.get();f!=null;f=f.outer)if(f.target==t)return true;
        return false;
    }
    private static void retireOne(Mark mark){
        mark.revoked=true;
        var i=mark.origin;
        if(i.t.getEffect(i.kind)!=mark.nativeEffect){detach(mark);return;}
        if(ticking(i.t)){
            // Do not structurally mutate activeEffects mid-iterator. Undo exactly owned native modifiers,
            // then finish exact native removal at the enclosing tick boundary.
            if(!mark.stripped){i.kind.value().removeAttributeModifiers(i.t.getAttributes());mark.stripped=true;}
            return;
        }
        if(!(i.t instanceof OwnerBridge own))return;
        if(i.t.removeEffectNoUpdate(i.kind)==mark.nativeEffect){
            detach(mark);own.aci$nativeEffectRemoved(mark.nativeEffect);
        }
    }
    private static void reap(LivingEntity t){
        var candidates=TARGETS.get(t);if(candidates==null)return;
        for(var mark:List.copyOf(candidates))if(!live(mark,t))retireOne(mark);
    }
    public static void tick(LivingEntity t,Runnable nativeTick){
        if(!Settings.scopedNightmareHybrids&&!Settings.scopedMortalFear&&!Settings.scopedAspectualJails&&!Settings.scopedGravitySingularity&&!Settings.scopedGravityGodOrbit&&!Settings.scopedHeroHaki&&!Settings.scopedGoldDevil&&!Settings.scopedBloodDeferred&&!Settings.scopedAcidRain&&!Settings.scopedChargedFlight&&!Settings.scopedSteelLogs&&!Settings.scopedLavaAssault&&MARKS.isEmpty()){nativeTick.run();return;}
        var outer=TICK.get();reap(t);TICK.set(new Tick(t,outer));
        try{nativeTick.run();}finally{if(outer==null)TICK.remove();else TICK.set(outer);reap(t);}
    }
    public static void revokeIf(Predicate<Object> selected){
        for(var mark:List.copyOf(MARKS.values()))if(selected.test(mark.origin.owner))retireOne(mark);
    }
    public static void dropIf(Predicate<Object> selected){
        for(var mark:List.copyOf(MARKS.values()))if(selected.test(mark.origin.owner))detach(mark);
    }
    public static void revoke(Object owner){
        for(var mark:List.copyOf(MARKS.values()))if(mark.origin.owner==owner)retireOne(mark);
    }
    public static void forget(Object owner){
        for(var mark:List.copyOf(MARKS.values()))if(mark.origin.owner==owner)detach(mark);
    }
    public static Collection<MobEffectInstance> forSave(LivingEntity t,Collection<MobEffectInstance> nativeEffects){
        if(!TARGETS.containsKey(t))return nativeEffects;
        var visible=new ArrayList<MobEffectInstance>();
        for(var e:nativeEffects)if(!MARKS.containsKey(e)||MARKS.get(e).origin.t!=t)visible.add(e);
        return visible;
    }
    public static Mark capture(LivingEntity t,MobEffectInstance effect){
        var mark=MARKS.get(effect);
        return mark!=null&&mark.origin.t==t?mark:null;
    }
    public static boolean ownsCarrier(MobEffectInstance e){return MARKS.containsKey(e);}
    public static boolean mayTick(Mark mark,LivingEntity t){return mark==null||live(mark,t);}
    public static boolean mayCorrosionDamage(Mark mark,LivingEntity t,DamageSource d,float amount){
        return mark==null||mayTick(mark,t)&&d!=null&&d.is(TensuraDamageTypes.CORROSION)
            &&d.getEntity()==null&&d.getDirectEntity()==null&&amount==2f*(mark.origin.amp+1);
    }
    public static boolean mayCorrosionWear(Mark mark,LivingEntity t,DamageSource d,int amount,EquipmentSlot slot,ItemStack item){
        return mark==null||mayCorrosionDamage(mark,t,d,2f*(mark.origin.amp+1))&&amount==15*(mark.origin.amp+1)
            &&t.getItemBySlot(slot)==item&&!item.isEmpty();
    }
    public static boolean mayFearDamage(Mark mark,LivingEntity t,DamageSource source,float amount){
        if(mark==null)return true;
        var a=mark.origin.attribution;
        return a!=null&&mayTick(mark,t)&&source!=null&&source.is(TensuraDamageTypes.FEAR)&&source.getEntity()==a.caster
            &&Float.isFinite(amount)&&amount>0&&amount<=3f*(mark.origin.amp-8);
    }
    public static boolean mayBleedDamage(Mark mark,LivingEntity t,DamageSource source,float amount){
        if(mark==null)return true;
        return live(mark,t)&&mark.origin.attribution==null&&mark.origin.amp==0&&source!=null&&source.is(TensuraDamageTypes.BLOOD_DRAIN)
            &&source.getEntity()==null&&source.getDirectEntity()==null&&amount==4F;
    }
    private ScopedNightmareHybridStatus(){}
}
