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
        int duration,amp;final BooleanSupplier authority;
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
        var a=i.attribution;return e==a.expected&&matchesNativeSource(a,e);
    }
    private static boolean matchesNativeSource(NativeSource a,MobEffectInstance e){
        var data=meta(e);var slot=data.tensura$getSourceAbility();
        return a.caster.getUUID().equals(data.tensura$getSource())&&slot!=null&&slot.getSkill()==a.ability&&slot.getMode()==a.mode;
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
    static boolean arkSeal(Object owner,LivingEntity t,MobEffectInstance incoming,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        var paralysis=io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(
            io.github.manasmods.tensura.registry.effect.TensuraMobEffects.PARALYSIS);
        var silence=io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(
            io.github.manasmods.tensura.registry.effect.TensuraMobEffects.SILENCE);
        return (incoming.is(paralysis)||incoming.is(silence))&&plainRefresh(owner,t,incoming,82,0,82,authority,nativeAdd);
    }
    /** Witches Wrath only: one fresh stock Curse, consumed in the same provider frame. */
    static boolean witchesCurseInstall(Object owner,LivingEntity t,MobEffectInstance fresh,
            BooleanSupplier authority,BooleanSupplier add){
        if(fresh==null||!fresh.is(com.github.hvnbael.trnightmare.registry.NightmareMobEffects.WITCHES_CURSE)
            ||t.hasEffect(fresh.getEffect())||fresh.getDuration()!=360000||fresh.getAmplifier()!=0)return false;
        return plainRefresh(owner,t,fresh,360000,0,360000,authority,add);
    }
    static boolean acidRefresh(Object owner,LivingEntity t,MobEffectInstance incoming,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        if(!incoming.is(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(
                io.github.manasmods.tensura.registry.effect.TensuraMobEffects.CORROSION)))return false;
        return plainRefresh(owner,t,incoming,100,0,100,authority,nativeAdd);
    }
    static boolean collapseSlow(Object owner,LivingEntity t,MobEffectInstance incoming,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        if(incoming==null||!incoming.is(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN))return false;
        return plainRefreshExact(owner,t,incoming,5,6,5,6,authority,nativeAdd);
    }
    static boolean changingStarRegen(Object owner,LivingEntity t,MobEffectInstance fresh,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        if(fresh==null||!fresh.is(net.minecraft.world.effect.MobEffects.REGENERATION)
            ||fresh.isAmbient()||fresh.isVisible()||!fresh.showIcon())return false;
        return plainRefreshExact(owner,t,fresh,120,2,120,2,authority,nativeAdd);
    }
    static boolean changingStarOwns(Mark m,Object owner){
        return m!=null&&m.origin.owner==owner;
    }
    private static boolean plainRefresh(Object owner,LivingEntity t,MobEffectInstance incoming,int duration,int amp,int max,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        return plainRefreshExact(owner,t,incoming,duration,amp,max,1,authority,nativeAdd);
    }
    private static boolean plainRefreshExact(Object owner,LivingEntity t,MobEffectInstance incoming,int duration,int amp,int max,int ampLimit,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        if(INSTALL.get()!=null||REFRESH.get()!=null||!(t.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||incoming==null||duration<1||duration>max||amp<0||amp>ampLimit||!metadata(incoming)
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
    public static boolean hazardRefresh(Object owner,LivingEntity t,MobEffectInstance incoming,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        return hazardRefresh(owner,t,incoming,3,authority,nativeAdd);
    }
    static boolean fireChantCue(Object owner,LivingEntity t,MobEffectInstance incoming,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        if(incoming==null||incoming.getEffect().unwrapKey().filter(k->k.location().equals(net.minecraft.resources.ResourceLocation.parse("trnightmare:nuclear_cannon_chant"))).isEmpty()
            ||incoming.getDuration()!=6||incoming.getAmplifier()!=5&&incoming.getAmplifier()!=255)return false;
        return hazardRefresh(owner,t,incoming,255,authority,nativeAdd);
    }
    private static boolean hazardRefresh(Object owner,LivingEntity t,MobEffectInstance incoming,int maxAmplifier,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        if(INSTALL.get()!=null||REFRESH.get()!=null||!(t.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||incoming==null||!metadata(incoming)||incoming.getDuration()<1||incoming.getDuration()>240
            ||incoming.getAmplifier()<0||incoming.getAmplifier()>maxAmplifier||!authority.getAsBoolean())return false;
        var kind=incoming.getEffect();var current=t.getEffect(kind);
        if(current==null){
            var i=new Install(owner,t,w,kind,incoming.getDuration(),incoming.getAmplifier(),authority);
            INSTALL.set(i);try{return nativeAdd(t,incoming,nativeAdd);}
            catch(Collided ignored){return false;}finally{INSTALL.remove();}
        }
        var mark=MARKS.get(current);
        if(mark==null||mark.origin.owner!=owner||mark.origin.attribution!=null||!live(mark,t)
            ||incoming.getDuration()<current.getDuration()||incoming.getAmplifier()<current.getAmplifier()
            ||!(incoming instanceof EffectBridge bridge)||bridge.aci$foreignHidden()!=null)return false;
        REFRESH.set(new Refresh(mark,incoming));
        try{
            boolean changed=nativeAdd.getAsBoolean();
            if(MARKS.get(current)!=mark||t.getEffect(kind)!=current)return false;
            if(changed&&current.getDuration()==incoming.getDuration()&&current.getAmplifier()==incoming.getAmplifier()){
                mark.origin.amp=current.getAmplifier();mark.origin.duration=current.getDuration();
                mark.until=w.getGameTime()+current.getDuration()+1;
            }
            if(!live(mark,t))retireOne(mark);
            return changed;
        }catch(Collided ignored){return false;}finally{REFRESH.remove();}
    }
    static boolean mudSlow(Object owner,LivingEntity t,MobEffectInstance incoming,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        return incoming.is(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)&&t.getEffect(incoming.getEffect())==null
            &&plainRefresh(owner,t,incoming,100,1,100,authority,nativeAdd);
    }
    static boolean mudBind(Object owner,LivingEntity caster,LivingEntity t,ManasSkill skill,MobEffectInstance incoming,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        return interference(owner,caster,t,skill,incoming,60,9,authority,nativeAdd);
    }
    static boolean marionetteSlow(Object owner,LivingEntity caster,LivingEntity t,ManasSkill skill,MobEffectInstance incoming,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        return interference(owner,caster,t,skill,incoming,15,4,authority,nativeAdd);
    }
    private static boolean interference(Object owner,LivingEntity caster,LivingEntity t,ManasSkill skill,MobEffectInstance incoming,
            int duration,int amp,BooleanSupplier authority,BooleanSupplier nativeAdd){
        if(INSTALL.get()!=null||REFRESH.get()!=null||!(t.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!incoming.is(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(
                io.github.manasmods.tensura.registry.effect.TensuraMobEffects.MOVEMENT_INTERFERENCE))
            ||incoming.getDuration()!=duration||incoming.getAmplifier()!=amp||!metadata(incoming)||!authority.getAsBoolean()
            ||!(incoming instanceof EffectBridge bridge)||bridge.aci$foreignHidden()!=null)return false;
        var kind=incoming.getEffect();var current=t.getEffect(kind);
        if(current==null)return runSourcedNative(owner,caster,t,skill,0,incoming,duration,amp,authority,nativeAdd);
        var mark=MARKS.get(current);var a=mark==null?null:mark.origin.attribution;
        if(a==null||mark.origin.owner!=owner||a.caster!=caster||a.ability!=skill||a.mode!=0||!live(mark,t)
            ||mark.origin.duration!=duration||mark.origin.amp!=amp||!(current instanceof EffectBridge old)||old.aci$foreignHidden()!=null)return false;
        REFRESH.set(new Refresh(mark,incoming));
        try{
            boolean changed=nativeAdd.getAsBoolean();
            if(t.getEffect(kind)!=current||MARKS.get(current)!=mark)return false;
            if(changed&&current.getDuration()==duration&&pure(mark)&&old.aci$foreignHidden()==null&&authority.getAsBoolean())
                mark.until=w.getGameTime()+duration+1;
            if(!live(mark,t)||old.aci$foreignHidden()!=null){retireOne(mark);return false;}
            return changed;
        }catch(Collided declined){return false;}finally{REFRESH.remove();}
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
        return sourceTransaction(owner,caster,t,skill,mode,effect,expectedDuration,maxAmplifier,authority,nativeAdd,false);
    }
    static boolean marionetteControl(Object owner,LivingEntity caster,LivingEntity t,ManasSkill skill,MobEffectInstance effect,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        if(!effect.is(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(
            io.github.manasmods.tensura.registry.effect.TensuraMobEffects.MIND_CONTROL)))return false;
        // Protect the synchronous native insert only. Provider owns the installed finite effect and custody.
        return sourceTransaction(owner,caster,t,skill,0,effect,12000,0,authority,nativeAdd,true);
    }
    static boolean corroder(Object owner,LivingEntity caster,LivingEntity target,MobEffectInstance effect,
            BooleanSupplier authority,BooleanSupplier stock){
        var m=meta(effect);var blank=m.tensura$getSourceAbility();
        if(!ScopedMysticCorroder.governs(owner)||!effect.is(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(
            io.github.manasmods.tensura.registry.effect.TensuraMobEffects.CORROSION))||blank==null||!blank.isEmpty()
            ||blank.getMode()!=0||!caster.getUUID().equals(m.tensura$getSource())||m.tensura$hasTag()||m.tensura$shouldOverride())return false;
        // Already produced by Tensura's UUID/AbilitySlot overload. Keep native empty attribution.
        return sourceTransaction(owner,caster,target,null,0,effect,200,1,authority,
            ()->sourcedInstall(target,effect,caster.getUUID(),null,0,stock),false);
    }
    static boolean harden(Object owner,LivingEntity actor,MobEffectInstance e,ManasSkill skill,
            BooleanSupplier authority,BooleanSupplier stock){
        boolean regen=e.is(net.minecraft.world.effect.MobEffects.REGENERATION);
        boolean resist=e.is(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
        if(!ScopedMysticHarden.owner(owner)||!regen&&!resist||e.getAmplifier()!=(regen?4:1)||!metadata(e))return false;
        return sourceTransaction(owner,actor,actor,skill,1,e,200,4,authority,stock,false);
    }
    static boolean hardenOwned(Object owner,MobEffectInstance e){
        var mark=MARKS.get(e);
        return mark!=null&&mark.origin.owner==owner&&mark.committed&&pure(mark);
    }
    private static boolean sourceTransaction(Object owner,LivingEntity caster,LivingEntity t,ManasSkill skill,int mode,
            MobEffectInstance effect,int expectedDuration,int maxAmplifier,BooleanSupplier authority,BooleanSupplier nativeAdd,
            boolean nativeCustody){
        if(INSTALL.get()!=null||REFRESH.get()!=null||!(t.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||expectedDuration<1||expectedDuration>(nativeCustody?12000:ScopedAzraelRetribution.salvationOwner(owner)&&mode==1
                &&effect.is(com.github.hvnbael.trnightmare.registry.NightmareMobEffects.SALVATION)?600:200)||maxAmplifier<0||maxAmplifier>64
            ||effect.getDuration()!=expectedDuration||effect.getAmplifier()<0||effect.getAmplifier()>maxAmplifier
            ||t.hasEffect(effect.getEffect())||!authority.getAsBoolean())return false;
        var i=new Install(owner,t,w,effect.getEffect(),expectedDuration,effect.getAmplifier(),authority);
        i.attribution=new NativeSource(caster,skill,mode,effect);
        INSTALL.set(i);
        try{
            boolean ok=nativeAdd.getAsBoolean()&&i.proposed!=null&&i.proposed.committed&&live(i.proposed,t);
            if(ok&&nativeCustody)detach(i.proposed);
            return ok;
        }catch(Collided declined){return false;}
        finally{INSTALL.remove();}
    }
    /** Called at the exact stock addEffect after provider source and ability have been attached. */
    public static boolean sourcedInstall(LivingEntity t,MobEffectInstance e,UUID source,ManasSkill skill,int mode,BooleanSupplier original){
        var refresh=REFRESH.get();
        if(refresh!=null&&refresh.incoming==e){
            var mark=refresh.existing;var n=mark.origin.attribution;
            return n!=null&&t==mark.origin.t&&n.caster.getUUID().equals(source)&&n.ability==skill&&n.mode==mode
                &&e.is(mark.origin.kind)&&e.getAmplifier()==mark.origin.amp&&e.getDuration()==mark.origin.duration
                &&matchesNativeSource(n,e)&&live(mark,t)&&original.getAsBoolean();
        }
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
            var marked=refresh.existing;var a=marked.origin.attribution;
            return current==marked.nativeEffect&&live(marked,marked.origin.t)
                &&(a==null||matchesNativeSource(a,incoming))?null:false;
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
        if(!Settings.scopedNightmareHybrids&&!Settings.scopedMortalFear&&!Settings.scopedAspectualJails&&!Settings.scopedGravitySingularity&&!Settings.scopedHazardLances&&!Settings.scopedGravityGodOrbit&&!Settings.scopedHeroHaki&&!Settings.scopedGoldDevil&&!Settings.scopedBloodDeferred&&!Settings.scopedAcidRain&&!Settings.scopedChargedFlight&&!Settings.scopedSteelLogs&&!Settings.scopedLavaAssault&&!Settings.scopedSlayerHazards&&!Settings.scopedSlayerStrikeMarks&&!Settings.poisonFangLanes&&!Settings.scopedCrushingDomain&&!Settings.scopedNuclearFission&&!Settings.scopedArcaneBeams&&!Settings.scopedHazardRushes&&!Settings.scopedHazardCoatings&&!Settings.scopedStarRageCone&&!Settings.scopedMushroomCloud&&!Settings.scopedSkyCyclones&&!Settings.scopedMudHands&&!Settings.scopedTempoField&&MARKS.isEmpty()){nativeTick.run();return;}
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
    static boolean ownedDissolve(Mark mark){return mark!=null&&ScopedMysticCorroder.governs(mark.origin.owner);}
    static boolean claimDissolvePulse(Mark mark,LivingEntity t){
        return ownedDissolve(mark)&&mayTick(mark,t)&&ScopedMysticCorroder.claim(mark.origin.owner,t,mark.nativeEffect);
    }

    public static boolean mayTick(Mark mark,LivingEntity t){return mark==null||live(mark,t);}
    public static boolean mayCorrosionDamage(Mark mark,LivingEntity t,DamageSource d,float amount){
        if(ownedDissolve(mark))return mayTick(mark,t)&&ScopedMysticCorroder.dot(mark.origin.owner,t,d,amount);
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
        return live(mark,t)&&mark.origin.attribution==null&&source!=null&&source.is(TensuraDamageTypes.BLOOD_DRAIN)
            &&source.getEntity()==null&&source.getDirectEntity()==null
            &&(mark.origin.amp==0&&amount==4F||mark.origin.amp==1&&amount==8F&&ScopedPiercingBlood.ownsBleed(mark.origin.owner));
    }
    private ScopedNightmareHybridStatus(){}
    static boolean azraelSalvation(Object owner,LivingEntity caster,LivingEntity target,ManasSkill skill,
            MobEffectInstance effect,BooleanSupplier authority,BooleanSupplier nativeAdd){
        return ScopedAzraelRetribution.salvationOwner(owner)&&effect!=null
            &&effect.is(com.github.hvnbael.trnightmare.registry.NightmareMobEffects.SALVATION)
            &&effect.getDuration()==600&&effect.getAmplifier()==0
            &&sourceTransaction(owner,caster,target,skill,1,effect,600,0,authority,nativeAdd,false);
    }
    static boolean azraelMarked(LivingEntity t,MobEffectInstance e){
        var m=e==null?null:MARKS.get(e);
        return m!=null&&m.origin.t==t&&ScopedAzraelRetribution.salvationOwner(m.origin.owner);
    }
    static boolean azraelOwns(Object owner,LivingEntity t,MobEffectInstance e){
        var m=e==null?null:MARKS.get(e);
        return m!=null&&m.origin.owner==owner&&live(m,t);
    }
    static boolean ascensionToxicPoison(Object owner,LivingEntity t,MobEffectInstance fresh,int duration,int amp,
            BooleanSupplier authority,BooleanSupplier nativeAdd){
        return ScopedAscensionVenom.owns(owner)&&fresh!=null&&fresh.is(net.minecraft.world.effect.MobEffects.POISON)
            &&!t.hasEffect(net.minecraft.world.effect.MobEffects.POISON)
            &&(duration==100&&amp==0||duration==200&&amp==1)
            &&plainRefreshExact(owner,t,fresh,duration,amp,200,1,authority,nativeAdd);
    }
    static boolean isAscensionToxicPoison(Mark mark){
        return mark!=null&&ScopedAscensionVenom.owns(mark.origin.owner);
    }
    static boolean ascensionPricklyBleed(Object owner,LivingEntity t,MobEffectInstance fresh,int duration,int amp,
                                      BooleanSupplier authority,BooleanSupplier nativeAdd){
        return ScopedAscensionPrickly.owns(owner)&&fresh!=null&&fresh.getEffect().unwrapKey()
            .filter(k->k.location().equals(net.minecraft.resources.ResourceLocation.parse("ascension:bleeding"))).isPresent()
            &&!t.hasEffect(fresh.getEffect())&&(duration==100&&amp==0||duration==200&&amp==1)
            &&plainRefreshExact(owner,t,fresh,duration,amp,200,1,authority,nativeAdd);
    }
    static Object ascensionPricklyOwner(Mark mark){
        return mark!=null&&ScopedAscensionPrickly.owns(mark.origin.owner)?mark.origin.owner:null;
    }
    static boolean astarothDrowsiness(Object owner,LivingEntity caster,LivingEntity target,ManasSkill skill,
            MobEffectInstance effect,BooleanSupplier authority,BooleanSupplier stock){
        return ScopedAstarothPhantasmal.drowsinessOwner(owner)&&effect!=null
            &&effect.is(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.getReference(io.github.manasmods.tensura.registry.effect.TensuraMobEffects.DROWSINESS))
            &&effect.getDuration()==200&&effect.getAmplifier()==0
            &&sourceTransaction(owner,caster,target,skill,1,effect,200,0,authority,stock,false);
    }
    static boolean astarothDrowsinessMarked(LivingEntity t,MobEffectInstance e){
        var m=e==null?null:MARKS.get(e);
        return m!=null&&m.origin.t==t&&ScopedAstarothPhantasmal.drowsinessOwner(m.origin.owner);
    }
    static boolean astarothDrowsinessOwns(Object owner,LivingEntity t,MobEffectInstance e){
        var m=e==null?null:MARKS.get(e);
        return m!=null&&m.origin.owner==owner&&live(m,t);
    }
    static boolean astarothDrowsinessLive(LivingEntity t,MobEffectInstance e){
        var m=e==null?null:MARKS.get(e);
        return m!=null&&m.origin.t==t&&ScopedAstarothPhantasmal.drowsinessOwner(m.origin.owner)&&live(m,t);
    }
}
