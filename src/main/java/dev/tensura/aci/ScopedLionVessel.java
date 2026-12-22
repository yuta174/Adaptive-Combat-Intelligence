package dev.tensura.aci;

import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Stock Lion Vessel, from a real activation, only against the original paid Aura Slash lane. */
public final class ScopedLionVessel {
    public static final String IMPL="com.github.hvnbael.trnightmare.ability.skill.unique.WitchsGreedSkill";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:witches_greed");
    private static final String KEY="witchs_greed_vessel_end";
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    public interface NativeClassifier {
        boolean aci$isTimeManipulationDamage(DamageSource source);
        boolean aci$hasOverwhelmingEP(LivingEntity defender,DamageSource source);
    }
    private static final Map<ManasSkillInstance,Lease> OWNED=Collections.synchronizedMap(new WeakHashMap<>());
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private record Lease(WeakReference<Zombie> defender,WeakReference<Mob> attacker,
                         CompoundTag carrier,LongTag marker,long end,boolean tagWasAbsent){}
    private static final class Frame {
        final Zombie who; final Mob foe; final ManasSkillInstance i; final DamageSource hit;
        final Changeable<Float> amount; final float before; final NativeSlot slot;
        final long start;
        boolean tagWasAbsent;
        AbilitySlot installed; Lease lease; CompoundTag castCarrier;
        boolean pressing,reading,cooldownWritten,zeroed;
        Frame(Zombie who,Mob foe,ManasSkillInstance i,DamageSource hit,Changeable<Float> amount,float before,NativeSlot slot){
            this.who=who;this.foe=foe;this.i=i;this.hit=hit;this.amount=amount;this.before=before;this.slot=slot;
            start=who.level().getGameTime();
        }
    }
    private static final class Declined extends RuntimeException {
        Declined(){super(null,null,false,false);}
    }

    static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedLionVessel
            &&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static Tag marker(CompoundTag tag){return tag==null?null:tag.get(KEY);}
    private static boolean learned(Zombie z,ManasSkillInstance i){
        if(i==null||!ID.equals(i.getSkillId())||i.getModes()!=2||!IMPL.equals(i.getSkill().getClass().getName())
            ||!(i.getSkill() instanceof NativeClassifier)||i.shouldRemove()||i.isSubInstance()||i.isTemporarySkill()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(z))return false;
        var storage=SkillAPI.getSkillsFrom(z);
        return storage!=null&&storage.getSkill(ID).orElse(null)==i;
    }
    private static boolean pair(Zombie z,Mob a,ManasSkillInstance i){
        if(z==null||a==null||!enabled()||!(z.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||a.level()!=w||w.getEntity(z.getUUID())!=z||w.getEntity(a.getUUID())!=a
            ||!z.isAlive()||!a.isAlive()||z.getTarget()!=a||a.getTarget()!=z||!z.canAttack(a)||!a.canAttack(z)
            ||z.isBaby()||z.isNoAi()||a.isNoAi()||z.isPassenger()||z.isVehicle()||a.isPassenger()||a.isVehicle()
            ||!NativeOwnership.confirmedUnowned(z)||!NativeOwnership.confirmedUnowned(a)
            ||NativeOrigins.changing(z)||NativeOrigins.changing(a)||StockCastOwnership.blocksAci(z)
            ||StockCastOwnership.blocksAci(a)||!learned(z,i))return false;
        return true;
    }
    private static boolean owns(ManasSkillInstance i,Lease l){
        return i!=null&&l!=null&&marker(i.getTag())==l.marker();
    }
    private static boolean live(ManasSkillInstance i,Lease l){
        var z=l.defender().get();var a=l.attacker().get();
        return owns(i,l)&&i.getTag()==l.carrier()&&pair(z,a,i)&&z.level().getGameTime()<l.end();
    }
    private static boolean original(Frame f){
        Float now=f.amount.get();
        return now!=null&&now.floatValue()==f.before&&f.hit.getEntity()==f.foe
            &&pair(f.who,f.foe,f.i)&&ScopedCutShots.exactAuraSlashContact(f.who,f.hit)
            &&nativeAccepts(f.who,f.i,f.hit);
    }
    private static boolean nativeAccepts(Zombie who,ManasSkillInstance i,DamageSource source){
        if(!(i.getSkill() instanceof NativeClassifier nativeBody))return false;
        double attackerEP=source.getEntity() instanceof LivingEntity attacker?EnergyHelper.getMaxEP(attacker):Double.NaN;
        double defenderEP=EnergyHelper.getMaxEP(who);
        return Double.isFinite(attackerEP)&&attackerEP>0&&Double.isFinite(defenderEP)&&defenderEP>0
            &&!nativeBody.aci$isTimeManipulationDamage(source)&&!nativeBody.aci$hasOverwhelmingEP(who,source);
    }
    private static boolean slotStill(Frame f){
        var s=TensuraStorages.getAbilityFrom(f.who);
        if(s==null||!ScopedManasHeldInput.idle(f.who)||s.getActivePreset()!=f.slot.preset()||f.installed==null)return false;
        var list=s.getAbilitySlots(f.slot.preset());
        return f.slot.index()<list.size()&&list.get(f.slot.index())==f.installed
            &&s.isAbilityInActivePreset(f.slot.index(),f.i.getSkill(),0);
    }
    private static void retire(ManasSkillInstance i,Lease l){
        if(!OWNED.remove(i,l))return;
        if(!owns(i,l))return; // a foreign generation now owns the native key.
        var tag=i.getTag();
        tag.remove(KEY);
        if(l.tagWasAbsent()&&tag==l.carrier()&&tag.isEmpty())i.setTag(null);else i.markDirty();
    }
    public static boolean incoming(ManasSkillInstance i,LivingEntity defender,DamageSource source,Changeable<Float> amount,
                                   BooleanSupplier stock){
        var lease=OWNED.get(i);
        if(lease!=null&&!owns(i,lease)){OWNED.remove(i,lease);lease=null;}
        var nested=ACTIVE.get();
        if(nested!=null){
            // The temporary equipped slot is not usable by a reentrant receive-damage callback.
            if(lease!=null||nested.i==i&&nested.who==defender&&nested.slot.temporary()&&nested.installed!=null)return true;
            return stock.getAsBoolean();
        }
        if(lease!=null&&!live(i,lease)){retire(i,lease);return true;}
        Float before=amount==null?null:amount.get();
        if(defender.getClass()!=Zombie.class||source==null||!(source.getEntity() instanceof Mob foe)
            ||before==null||!Float.isFinite(before)||before<=0F||!ScopedCutShots.exactAuraSlashContact(defender,source))
            return lease==null?stock.getAsBoolean():true;
        var who=(Zombie)defender;
        if(!pair(who,foe,i)||!nativeAccepts(who,i,source)
            ||lease!=null&&(lease.defender().get()!=who||lease.attacker().get()!=foe))
            return lease==null?stock.getAsBoolean():true;
        if(lease==null&&(marker(i.getTag())!=null||i.onCoolDown(0)))return stock.getAsBoolean();
        var storage=TensuraStorages.getAbilityFrom(who);
        if(storage==null||!ScopedManasHeldInput.idle(who))return lease==null?stock.getAsBoolean():true;
        var slot=NativeSlot.choose(who,i,0,true);
        if(slot==null||slot.temporary()&&slot.original().getSkill()!=null)return lease==null?stock.getAsBoolean():true;
        var f=new Frame(who,foe,i,source,amount,before,slot);
        f.lease=lease;
        // The Manas activation veto sees the real selected index before the actual press.
        ACTIVE.set(f);
        try{
            boolean result=slot.perform(who,i,0,()->{
                var abilities=TensuraStorages.getAbilityFrom(who);
                f.installed=abilities.getAbilitySlots(slot.preset()).get(slot.index());
                if(!slotStill(f)||!original(f))return true;
                if(f.lease==null){
                    var choice=Changeable.of(i);
                    if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(choice,who,slot.index(),0).isFalse()
                        ||choice.get()!=i||!slotStill(f)||!original(f)||marker(i.getTag())!=null||i.onCoolDown(0))return true;
                    f.tagWasAbsent=i.getTag()==null;
                    f.pressing=true;
                    try{i.onPressed(who,slot.index(),0);}
                    catch(Declined decline){
                        if(f.lease!=null)retire(i,f.lease);
                        else if(f.tagWasAbsent&&f.castCarrier!=null&&f.castCarrier==i.getTag()&&f.castCarrier.isEmpty())i.setTag(null);
                        return true;
                    }
                    finally{f.pressing=false;}
                    if(f.lease==null)return true;
                    if(!f.cooldownWritten||i.getCoolDown(0)!=240||!live(i,f.lease)){retire(i,f.lease);return true;}
                }
                if(!original(f)||!slotStill(f)||!live(i,f.lease))return true;
                f.reading=true;
                try{boolean allowed=stock.getAsBoolean();return !f.zeroed||allowed;}
                finally{f.reading=false;}
            });
            return !f.zeroed||result;
        }finally{ACTIVE.remove();}
    }
    public static void nativeMarker(ManasSkillInstance i,LivingEntity who,CompoundTag tag,String key,long end,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||!f.pressing||f.i!=i||f.who!=who||!KEY.equals(key)){stock.run();return;}
        f.castCarrier=tag;
        if(f.lease!=null||OWNED.get(i)!=null||i.getTag()!=tag||marker(tag)!=null||i.onCoolDown(0)
            ||end!=f.start+2400L||!slotStill(f)||!original(f))throw new Declined();
        stock.run();
        if(!(marker(tag) instanceof LongTag written)||tag.getLong(KEY)!=end)throw new Declined();
        f.lease=new Lease(new WeakReference<>(f.who),new WeakReference<>(f.foe),tag,written,end,f.tagWasAbsent);
        OWNED.put(i,f.lease);
    }
    public static void nativeCooldown(ManasSkillInstance i,LivingEntity who,int seconds,int mode,Runnable stock){
        var f=ACTIVE.get();
        if(f==null||!f.pressing||f.i!=i||f.who!=who){stock.run();return;}
        if(seconds!=240||mode!=0||f.cooldownWritten||i.onCoolDown(0)||f.lease==null
            ||OWNED.get(i)!=f.lease||!live(i,f.lease)||!slotStill(f)||!original(f))throw new Declined();
        stock.run();
        f.cooldownWritten=i.onCoolDown(0);
        if(!f.cooldownWritten)throw new Declined();
    }
    public static void nativeZero(ManasSkillInstance i,LivingEntity who,DamageSource source,Changeable<?> amount,
                                  Object next,Consumer<Object> stock){
        var f=ACTIVE.get();
        if(f==null||!f.reading||f.i!=i||f.who!=who){stock.accept(next);return;}
        if(f.hit!=source||f.amount!=amount||!(next instanceof Float value)||value!=0F||f.zeroed||f.lease==null
            ||OWNED.get(i)!=f.lease||!live(i,f.lease)||!slotStill(f)||!original(f))return;
        stock.accept(next);
        f.zeroed=Float.valueOf(0F).equals(amount.get());
    }
    public static void nativeTick(ManasSkillInstance i,LivingEntity who){
        var l=OWNED.get(i);
        if(l!=null&&(l.defender().get()!=who||!live(i,l)))retire(i,l);
    }
    public static void projectSave(ManasSkillInstance i,CompoundTag output){
        var l=OWNED.get(i);
        if(!owns(i,l)||!output.contains("tag",Tag.TAG_COMPOUND))return;
        var copy=output.getCompound("tag");
        // LongTag.copy() is identity. Never suppress a foreign refresh or any other native tag.
        if(marker(copy)!=l.marker())return;
        copy.remove(KEY);
        if(l.tagWasAbsent()&&copy.isEmpty())output.remove("tag");
    }
    private static void revoke(Entity e,LivingEntity target,boolean left){
        if(OWNED.isEmpty())return;
        synchronized(OWNED){
            for(var entry:new java.util.ArrayList<>(OWNED.entrySet())){
                var i=entry.getKey();var l=entry.getValue();
                var defender=l.defender().get();var attacker=l.attacker().get();
                if(i!=null&&(e==defender&&(left||target!=attacker)||e==attacker&&(left||target!=defender)))retire(i,l);
            }
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())revoke(e.getEntity(),null,true);
    }
    static void target(LivingChangeTargetEvent e){
        if(!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel w&&w.getServer().isSameThread())
            revoke(e.getEntity(),e.getNewAboutToBeSetTarget(),false);
    }
    private ScopedLionVessel(){}
}
