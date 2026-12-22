package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.blood.BloodRite;
import com.github.hvnbael.trnightmare.compat.tensura.SkillInstanceCompat;
import com.github.hvnbael.trnightmare.main.ultimates.AstralLightHelper;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.entity.monster.BladeTigerEntity;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.storage.effect.EffectStorage;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Radiant Restoration only: the true native NPC tick pays and installs the native self status. */
public final class ScopedChangingStar {
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.skill.unique.ChangingStarSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:changing_star");
    private static final ResourceLocation DAMAGE=ResourceLocation.parse("trnightmare:changing_star_damage");
    private static final ResourceLocation SPEED=ResourceLocation.parse("trnightmare:changing_star_speed");
    private static final ResourceLocation KNOCK=ResourceLocation.parse("trnightmare:changing_star_knockback");
    private static final String RADIANT="changing_star_radiant_restoration", AURA="changing_star_aura_inspiration",
        INCANDESCENT="changing_star_incandescent";
    private static final double COST=500D;
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final Map<BladeTigerEntity,Wound> WOUNDS=new WeakHashMap<>();
    private static final class Wound {
        final WeakReference<BladeTigerEntity> actor;final WeakReference<GoblinEntity> foe;
        final WeakReference<ManasSkillInstance> i;final ServerLevel world;int lastTick=Integer.MIN_VALUE;
        Wound(WeakReference<BladeTigerEntity> a,WeakReference<GoblinEntity> t,WeakReference<ManasSkillInstance> i,ServerLevel w){
            actor=a;foe=t;this.i=i;world=w;
        }
        WeakReference<BladeTigerEntity> actor(){return actor;}
        WeakReference<GoblinEntity> foe(){return foe;}
        WeakReference<ManasSkillInstance> i(){return i;}
        ServerLevel world(){return world;}
    }
    private static final ThreadLocal<Frame> RUN=new ThreadLocal<>();
    private static final class Frame {
        final Wound w;final BladeTigerEntity actor;final ManasSkillInstance i;final NativeSlot slot;
        AbilitySlot installed;CompoundTag carrier,priorTag;
        boolean claiming,release,assigningFlag,ownFlag,on,off,foreign,markerForeign,spent,status,healingBody;
        Frame(Wound w,BladeTigerEntity actor,ManasSkillInstance i,NativeSlot slot){this.w=w;this.actor=actor;this.i=i;this.slot=slot;}
    }
    private static final class Heal {
        final Wound w;final LivingEntity a;final ScopedNightmareHybridStatus.Mark mark;final float before,max,severance;
        float approved;boolean entry,event,write;
        Heal(Wound w,LivingEntity a,ScopedNightmareHybridStatus.Mark mark){
            this.w=w;this.a=a;this.mark=mark;before=a.getHealth();max=a.getMaxHealth();
            severance=EffectStorage.getSeveranceMaxHealth(a);
        }
    }
    private static final ThreadLocal<Heal> HEAL=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{
        Declined(){super(null,null,false,false);}
    }

    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedChangingStar&&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static boolean learned(BladeTigerEntity a,ManasSkillInstance i){
        if(i==null||!ID.equals(i.getSkillId())||i.getModes()!=3||!IMPL.equals(i.getSkill().getClass().getName())
            ||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a)||!i.canBeToggled(a))return false;
        var skills=SkillAPI.getSkillsFrom(a);
        return skills!=null&&skills.getSkill(ID).orElse(null)==i;
    }
    private static boolean scene(BladeTigerEntity a,GoblinEntity t,ManasSkillInstance i,ServerLevel w){
        return enabled()&&a!=null&&t!=null&&a.getClass()==BladeTigerEntity.class&&t.getClass()==GoblinEntity.class
            &&w.getServer().isSameThread()&&a.level()==w&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&a.isAlive()&&t.isAlive()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()
            &&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)&&t.canAttack(a)
            &&!a.isTame()&&!a.isSleeping()&&!a.isOnFire()&&!a.isInLava()&&!a.isInWaterOrRain()
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)&&learned(a,i)
            &&!BloodRite.pacted(a)&&!AstralLightHelper.hasDirectiveImprint(a)&&!AstralLightHelper.hasDeepStorage(a)
            &&AstralLightHelper.getDirectiveSlot(a)==null;
    }
    private static boolean live(Wound w){
        var a=w.actor().get();
        return a!=null&&WOUNDS.get(a)==w&&scene(a,w.foe().get(),w.i().get(),w.world());
    }
    private static boolean needsHeal(LivingEntity a){
        float h=a.getHealth(),m=a.getMaxHealth();return Float.isFinite(h)&&Float.isFinite(m)&&h>0F&&h<m;
    }
    private static boolean hasMod(BladeTigerEntity a,net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> kind,ResourceLocation id){
        var at=a.getAttribute(kind);return at!=null&&at.getModifier(id)!=null;
    }
    private static boolean noOuterState(BladeTigerEntity a,ManasSkillInstance i){
        var tag=i.getTag();var s=TensuraStorages.getAbilityFrom(a);var book=SkillAPI.getSkillsFrom(a);
        return !i.isToggled()&&(tag==null||!tag.contains(RADIANT)&&!tag.contains(AURA)&&!tag.contains(INCANDESCENT))
            &&s!=null&&book!=null&&book.getHeldSkills().isEmpty()&&!s.isAbilityInActivePreset(i.getSkill())
            &&!hasMod(a,Attributes.ATTACK_DAMAGE,DAMAGE)&&!hasMod(a,Attributes.ATTACK_SPEED,SPEED)
            &&!hasMod(a,Attributes.ATTACK_KNOCKBACK,KNOCK);
    }
    private static boolean installation(Frame f){
        var s=TensuraStorages.getAbilityFrom(f.actor);var book=SkillAPI.getSkillsFrom(f.actor);
        if(s==null||f.installed==null||s.getActivePreset()!=f.slot.preset()||book==null||!book.getHeldSkills().isEmpty())return false;
        var l=s.getAbilitySlots(f.slot.preset());
        return f.slot.index()<l.size()&&l.get(f.slot.index())==f.installed
            &&s.isAbilityInActivePreset(f.slot.index(),f.i.getSkill(),0)
            &&SkillInstanceCompat.getActiveMode(null,f.i)==0;
    }
    private static boolean owned(Frame f){
        var tag=f.i.getTag();
        return !f.foreign&&!f.markerForeign&&f.ownFlag&&f.i.isToggled()&&f.on&&tag==f.carrier&&tag.getBoolean(RADIANT)
            &&!tag.contains(AURA)&&!tag.contains(INCANDESCENT);
    }
    private static boolean committing(Frame f){
        return live(f.w)&&installation(f)&&needsHeal(f.actor)&&owned(f);
    }

    static void damage(LivingDamageEvent.Post e){
        if(!enabled()||!(e.getEntity() instanceof BladeTigerEntity a)||a.getClass()!=BladeTigerEntity.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!Float.isFinite(e.getNewDamage())||e.getNewDamage()<=0F||!needsHeal(a))return;
        var d=e.getSource();
        var eligible=d.is(DamageTypes.MOB_ATTACK)&&d.getEntity() instanceof GoblinEntity t&&d.getDirectEntity()==t;
        if(!eligible)return;
        var t=(GoblinEntity)d.getEntity();
        var skills=SkillAPI.getSkillsFrom(a);var i=skills==null?null:skills.getSkill(ID).orElse(null);
        if(!scene(a,t,i,w))return;
        var old=WOUNDS.get(a);if(old!=null&&old.foe().get()==t&&old.i().get()==i&&old.world()==w)return;
        if(old!=null)retire(a,old);
        WOUNDS.put(a,new Wound(new WeakReference<>(a),new WeakReference<>(t),new WeakReference<>(i),w));
    }
    private static void retire(BladeTigerEntity a,Wound w){
        if(WOUNDS.remove(a,w))ScopedNightmareHybridStatus.revoke(w);
    }
    public static void tick(ManasSkillInstance i,LivingEntity who,Runnable stock){
        if(RUN.get()!=null||!(who instanceof BladeTigerEntity a)||a.getClass()!=BladeTigerEntity.class){
            stock.run();return;
        }
        var w=WOUNDS.get(a);
        if(w==null||w.i().get()!=i){stock.run();return;}
        if(!live(w)){retire(a,w);stock.run();return;}
        int nativeTick=w.world().getServer().getTickCount();
        if(nativeTick%100!=0||w.lastTick==nativeTick){stock.run();return;}
        w.lastTick=nativeTick;
        if(!needsHeal(a)||!noOuterState(a,i)||!ScopedNightmareHybridStatus.availablePlain(w,a,MobEffects.REGENERATION)){
            stock.run();return;
        }
        var ep=TensuraStorages.getExistenceFrom(a);
        if(ep==null||!Double.isFinite(ep.getMagicule())||ep.getMagicule()<COST){stock.run();return;}
        var slot=NativeSlot.choose(a,i,0,true);
        if(slot==null||!slot.temporary()){stock.run();return;}
        var f=new Frame(w,a,i,slot);
        boolean[] called={false};
        RUN.set(f);
        try{
            slot.perform(a,i,0,()->{
                var slots=TensuraStorages.getAbilityFrom(a);
                f.installed=slots.getAbilitySlots(slot.preset()).get(slot.index());
                if(!live(w)||!installation(f)||i.isToggled())return false;
                var choice=Changeable.of(i);
                if(SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(choice,a).isFalse()||choice.get()!=i
                    ||!live(w)||!installation(f)||i.isToggled()||!needsHeal(a)
                    ||!ScopedNightmareHybridStatus.availablePlain(w,a,MobEffects.REGENERATION))return false;
                f.priorTag=i.getTag();
                if(f.priorTag!=null&&(f.priorTag.contains(RADIANT)||f.priorTag.contains(AURA)||f.priorTag.contains(INCANDESCENT)))
                    return false;
                try{
                    f.claiming=true;setFlag(f,true);i.onToggleOn(a);f.claiming=false;
                    if(!committing(f))return false;
                    called[0]=true;stock.run();
                    return f.spent&&f.status;
                }finally{
                    f.claiming=false;
                    try{
                        if(f.ownFlag&&!f.foreign&&i.isToggled()){
                            boolean allowed=false;
                            try{
                                var off=Changeable.of(i);
                                allowed=!SkillEvents.TOGGLE_SKILL.invoker().toggleSkill(off,a).isFalse()&&off.get()==i;
                            }finally{
                                if(!f.foreign&&i.isToggled()){
                                    f.release=true;setFlag(f,false); // exact private rollback even if OFF was vetoed
                                    if(allowed&&f.on&&!f.markerForeign&&f.i.getTag()==f.carrier)i.onToggleOff(a);
                                }
                            }
                        }
                    }finally{
                        if(f.on&&!f.markerForeign&&f.i.getTag()==f.carrier
                            &&(f.off&&!f.carrier.getBoolean(RADIANT)||!f.off&&f.carrier.getBoolean(RADIANT))){
                            f.carrier.remove(RADIANT);
                            if(f.priorTag==null&&f.carrier.isEmpty())f.i.setTag(null);else f.i.markDirty();
                        }
                    }
                }
            });
        }catch(Declined ignored){/* A different actual mode was selected; no fallback body. */}
        finally{RUN.remove();}
        if(!called[0])stock.run();
    }
    private static void setFlag(Frame f,boolean state){
        f.assigningFlag=true;try{f.i.setToggled(state);}finally{f.assigningFlag=false;}
    }
    public static void flagWrite(ManasSkillInstance i){
        var f=RUN.get();if(f==null||f.i!=i)return;
        if(f.assigningFlag)f.ownFlag=true;
        else f.foreign=true;
    }
    public static void restored(ManasSkillInstance i){
        var f=RUN.get();if(f!=null&&f.i==i){f.foreign=true;f.markerForeign=true;}
    }
    public static void marker(ManasSkillInstance i,LivingEntity a,CompoundTag carrier,String key,boolean value,Runnable stock){
        var f=RUN.get();
        if(f==null||f.i!=i||f.actor!=a){stock.run();return;}
        if(!f.claiming&&!f.release){
            stock.run();
            if(f.on&&f.carrier==carrier&&RADIANT.equals(key))f.markerForeign=true;
            return;
        }
        if(!RADIANT.equals(key))return;
        if(f.claiming&&value&&!f.on&&f.ownFlag&&!f.foreign&&live(f.w)&&installation(f)&&i.getTag()==carrier
            &&!carrier.contains(RADIANT)){
            f.carrier=carrier;stock.run();f.on=carrier.getBoolean(RADIANT);
        }else if(f.release&&!value&&f.on&&!f.off&&f.carrier==carrier&&i.getTag()==carrier&&!f.foreign){
            stock.run();f.off=!carrier.getBoolean(RADIANT);
        }
    }
    public static boolean preserveIncandescent(ManasSkillInstance i,LivingEntity a){
        var f=RUN.get();return f!=null&&f.i==i&&f.actor==a&&f.release;
    }
    public static int actualMode(ManasSkillInstance i,LivingEntity a,int nativeMode){
        var f=RUN.get();
        if(f!=null&&f.i==i&&f.actor==a&&!f.release&&(nativeMode!=0||!installation(f)))throw new Declined();
        return nativeMode;
    }
    public static boolean borrowed(ManasSkillInstance i,LivingEntity a){
        var f=RUN.get();return f!=null&&f.i==i&&f.actor==a&&f.installed!=null;
    }
    public static void failedToggle(ManasSkillInstance i,LivingEntity a,boolean state,Runnable stock){
        var f=RUN.get();
        if(f==null||f.i!=i||f.actor!=a||!f.healingBody||state){stock.run();return;}
        f.assigningFlag=true;try{stock.run();}finally{f.assigningFlag=false;}
    }
    public static boolean radiantEntry(ManasSkillInstance i,LivingEntity a,Runnable stock){
        var f=RUN.get();
        if(f==null||f.i!=i||f.actor!=a||f.claiming||f.release){stock.run();return true;}
        if(!committing(f)||f.healingBody)return false;
        f.healingBody=true;try{stock.run();return true;}finally{f.healingBody=false;}
    }
    public static boolean debit(LivingEntity a,double cost,BooleanSupplier stock){
        var f=RUN.get();
        if(f==null||f.actor!=a||!f.healingBody)return stock.getAsBoolean();
        return cost==COST&&!f.spent&&committing(f)&&stock.getAsBoolean()&&f.spent;
    }
    public static void payment(LivingEntity a,IExistence ep,double next,Runnable stock){
        var f=RUN.get();
        if(f==null||f.actor!=a||!f.healingBody){stock.run();return;}
        double before=ep.getMagicule();
        if(!f.spent&&committing(f)&&ep==TensuraStorages.getExistenceFrom(a)&&Double.isFinite(before)
            &&before>=COST&&next==before-COST){stock.run();f.spent=ep.getMagicule()==next;}
    }
    public static boolean effect(ManasSkillInstance i,LivingEntity a,MobEffectInstance incoming,BooleanSupplier stock){
        var f=RUN.get();
        if(f==null||f.i!=i||f.actor!=a||!f.healingBody)return stock.getAsBoolean();
        if(!f.spent||f.status||!committing(f)||incoming==null||!incoming.is(MobEffects.REGENERATION)
            ||incoming.getDuration()!=120||incoming.getAmplifier()!=2||incoming.isAmbient()||incoming.isVisible()
            ||!incoming.showIcon())return false;
        f.status=ScopedNightmareHybridStatus.changingStarRegen(f.w,a,incoming,
            ()->live(f.w)&&(RUN.get()!=f||f.spent&&committing(f)),stock);
        return f.status;
    }
    public static void projectSave(ManasSkillInstance i,CompoundTag output){
        var f=RUN.get();if(f==null||f.i!=i||!f.ownFlag)return;
        if(!f.foreign)output.putBoolean("Toggled",false);
        if(output.contains("tag",Tag.TAG_COMPOUND)&&f.on&&!f.markerForeign&&i.getTag()==f.carrier){
            var copy=output.getCompound("tag");copy.remove(RADIANT);
            if(f.priorTag==null&&copy.isEmpty())output.remove("tag");
        }
    }
    public static boolean nativeStatusTick(LivingEntity a,MobEffectInstance effect,int amp,BooleanSupplier stock){
        if(!(a instanceof BladeTigerEntity b)||!effect.is(MobEffects.REGENERATION))return stock.getAsBoolean();
        var w=WOUNDS.get(b);var mark=ScopedNightmareHybridStatus.capture(a,effect);
        if(w==null||!ScopedNightmareHybridStatus.changingStarOwns(mark,w))return stock.getAsBoolean();
        if(amp!=2||!live(w)||!needsHeal(a)||HEAL.get()!=null)return true;
        HEAL.set(new Heal(w,a,mark));
        try{return stock.getAsBoolean();}finally{HEAL.remove();}
    }
    public static void healEntry(LivingEntity a,float amount,Runnable stock){
        var f=HEAL.get();
        if(f==null||f.a!=a){stock.run();return;}
        if(f.entry){
            // Any nested foreign heal has its ordinary native behavior, never our write authority.
            HEAL.remove();try{stock.run();}finally{HEAL.set(f);}return;
        }
        if(amount!=1F||!live(f.w)||!ScopedNightmareHybridStatus.mayTick(f.mark,a))return;
        f.entry=true;try{stock.run();}finally{f.entry=false;}
    }
    private static boolean healLive(Heal f){
        return live(f.w)&&ScopedNightmareHybridStatus.mayTick(f.mark,f.a)&&needsHeal(f.a)
            &&f.a.getHealth()==f.before&&f.a.getMaxHealth()==f.max&&Float.isFinite(f.severance)
            &&EffectStorage.getSeveranceMaxHealth(f.a)==f.severance;
    }
    public static float healEvent(LivingEntity a,float amount,Supplier<Float> stock){
        var f=HEAL.get();
        if(f==null||f.a!=a)return stock.get();
        if(!f.entry||f.event||amount!=1F||!healLive(f))return 0F;
        f.event=true;float approved=stock.get();
        f.approved=Float.isFinite(approved)&&approved>0F&&approved<=1F&&healLive(f)?approved:0F;
        return f.approved;
    }
    public static boolean healWrite(LivingEntity a,float next){
        var f=HEAL.get();
        if(f==null||f.a!=a)return true;
        if(!f.entry||!f.event||f.write||f.approved<=0F||!Float.isFinite(next)||next!=f.before+f.approved||!healLive(f))return false;
        f.write=true;return true;
    }
    public static boolean mayShareNativeHeal(LivingEntity a){
        var f=HEAL.get();
        // Prevent secondary recipient effects even if a pact is created by an earlier event listener.
        return f==null||f.a!=a||!f.entry||!f.event;
    }
    private static void revoke(Entity e,LivingEntity next,boolean left){
        if(WOUNDS.isEmpty())return;
        for(var row:new ArrayList<>(WOUNDS.entrySet())){
            var a=row.getKey();var w=row.getValue();
            if(a!=null&&(e==a&&(left||next!=w.foe().get())||e==w.foe().get()&&(left||next!=a)))retire(a,w);
        }
    }
    static void target(LivingChangeTargetEvent e){
        if(!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel w&&w.getServer().isSameThread())
            revoke(e.getEntity(),e.getNewAboutToBeSetTarget(),false);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())revoke(e.getEntity(),null,true);
    }
    private ScopedChangingStar(){}
}
