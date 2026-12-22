package dev.tensura.aci;

import dev.tensura.aci.mixin.ScopedNightmareStancesUnlock;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.api.SkillEvents;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Native Battle Mode on a mob that can actually cast a supported native target reader. */
public final class ScopedNightmareStances {
    public static final String BATTLE="com.github.hvnbael.trnightmare.ability.battlewill.BattleModeSkill";
    private static final String LOCK="BattleModeTarget";
    private static final int MODE=0;
    private static final ResourceLocation LOCK_ID=ResourceLocation.parse("trnightmare:battle_mode");
    private static final ResourceLocation READER_ID=ResourceLocation.parse("trnightmare:rising_dragon");
    public interface LockRay {}
    private static final class Pins {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&
            OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private record Lease(WeakReference<Mob> actor,WeakReference<Mob> foe,WeakReference<ManasSkillInstance> skill,
                         WeakReference<ManasSkillInstance> reader,Tag carrier,ServerLevel level){}
    private record Opening(Mob a,Mob t,ManasSkillInstance i){}
    private static final ThreadLocal<Opening> OPEN=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Lease> OWNED=new WeakHashMap<>();
    private static final Map<ManasSkillInstance,Tag> SAVE=Collections.synchronizedMap(new WeakHashMap<>());
    private static boolean enabled(){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedNightmareStances&&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Pins.EXACT;
    }
    private static boolean pair(Mob a,Mob t,ServerLevel w){
        return a!=t&&a.level()==w&&t.level()==w&&w.getServer().isSameThread()&&w.getEntity(a.getUUID())==a&&
            w.getEntity(t.getUUID())==t&&a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()&&
            a.getTarget()==t&&t.getTarget()==a&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&a.canAttack(t)&&t.canAttack(a)&&
            !a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!a.isVehicle()&&!NativeOrigins.changing(a)&&
            !NativeOrigins.changing(t)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&
            NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null);
    }
    private static ManasSkillInstance learned(Mob a,ResourceLocation id){
        var b=SkillAPI.getSkillsFrom(a);
        return b==null?null:b.getSkill(id).orElse(null);
    }
    private static Tag carrier(ManasSkillInstance i){var tag=i.getTag();return tag==null?null:tag.get(LOCK);}
    private static boolean ownsReader(Mob a,ManasSkillInstance reader){
        return reader!=null&&READER_ID.equals(reader.getSkillId())&&learned(a,READER_ID)==reader&&
            !reader.isTemporarySkill()&&!reader.isSubInstance()&&!reader.shouldRemove()&&ScopedRisingDragon.adapter(reader)!=null;
    }
    private static boolean lockReady(Mob a,ManasSkillInstance i){
        return i!=null&&LOCK_ID.equals(i.getSkillId())&&learned(a,LOCK_ID)==i&&
            i.getSkill().getClass().getName().equals(BATTLE)&&i.getSkill() instanceof LockRay&&
            !i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&!i.isToggled()&&
            Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&i.getModes()>MODE&&
            !i.onCoolDown(MODE)&&i.canInteractSkill(a)&&i.canActivateSkill(a,MODE);
    }
    private static boolean resources(Mob a,ManasSkillInstance i){
        if(!(i.getSkill() instanceof TensuraSkill nativeSkill))return false;
        double mp=nativeSkill.getMagiculeCost(a,i,MODE),ap=nativeSkill.getAuraCost(a,i,MODE);
        var ex=TensuraStorages.getExistenceFrom(a);
        // Actual NPC onTick runs every 100 server ticks and buys five seconds of aura.
        // The one-second Nightmare EveryTickSkill listener is player-only.
        double max=io.github.manasmods.tensura.util.EnergyHelper.getMaxAura(a);
        return mp==0D&&ap==500D&&Double.isFinite(max)&&max>0
            &&ex!=null&&Double.isFinite(ex.getAura())&&ex.getAura()>=5D*ap+5000D+Math.max(1D,max*.1D);
    }
    private static boolean canOpen(Mob a,Mob t,ServerLevel w,ManasSkillInstance i,ManasSkillInstance reader){
        return enabled()&&pair(a,t,w)&&a.distanceToSqr(t)<=64D&&a.hasLineOfSight(t)&&
            !StockCastOwnership.blocksAci(a)&&!SpellcraftPriority.blocks(a)&&Combat.eligibleBaseDelayedAttack(a,t)
            &&!OWNED.containsKey(a)&&lockReady(a,i)&&carrier(i)==null&&
            resources(a,i)&&ownsReader(a,reader)&&ScopedRisingDragon.INPUT.eligible(a,t,reader);
    }
    private static boolean open(Mob a,Mob t,ServerLevel w){
        var i=learned(a,LOCK_ID);var reader=learned(a,READER_ID);
        if(!canOpen(a,t,w,i,reader))return false;
        var book=TensuraStorages.getAbilityFrom(a);
        if(book==null||!ScopedManasHeldInput.idle(a))return false;
        var slot=NativeSlot.choose(a,i,MODE,true);
        if(slot==null||!slot.temporary())return false;
        return slot.perform(a,i,MODE,()->{
            var chosen=Changeable.of(i);
            if(SkillEvents.ACTIVATE_SKILL.invoker().activateSkill(chosen,a,slot.index(),MODE).isFalse()||chosen.get()!=i||
               !canOpen(a,t,w,i,reader)||!ScopedManasHeldInput.idle(a)||
                !book.isAbilityInActivePreset(slot.index(),i.getSkill(),MODE))return false;
            OPEN.set(new Opening(a,t,i));
            try{i.onPressed(a,slot.index(),MODE);}finally{OPEN.remove();}
            var token=carrier(i);
            if(token==null||SAVE.get(i)!=token||!i.getTag().hasUUID(LOCK)||!t.getUUID().equals(i.getTag().getUUID(LOCK)))return false;
            var owned=new Lease(new WeakReference<>(a),new WeakReference<>(t),new WeakReference<>(i),
                new WeakReference<>(reader),token,w);
            OWNED.put(a,owned);
            if(!valid(a,owned,w))close(a,owned);
            return true;
        });
    }
    public static LivingEntity nativeRay(LivingEntity actor,LivingEntity found,double range){
        var start=OPEN.get();
        if(start==null||start.a!=actor)return found;
        return found==start.t&&Double.isFinite(range)&&range>0D&&start.a.distanceToSqr(start.t)<=range*range&&
            start.a.level() instanceof ServerLevel w&&pair(start.a,start.t,w)&&start.a.hasLineOfSight(start.t)?found:null;
    }
    /** Observe only the newly written stock tag, before the provider calls markDirty. Never write the live tag. */
    public static void committedNativeLock(CompoundTag tag,String key,UUID target,Tag before){
        var start=OPEN.get();
        if(start==null||before!=null||!LOCK.equals(key)||tag!=start.i.getTag()||!start.t.getUUID().equals(target))return;
        var token=tag.get(LOCK);
        if(token!=null&&tag.hasUUID(LOCK)&&target.equals(tag.getUUID(LOCK)))SAVE.put(start.i,token);
    }
    public static CompoundTag omitSavedOwnedLock(ManasSkillInstance i,CompoundTag live,CompoundTag saved){
        Tag owned=SAVE.get(i);
        if(live!=null&&saved!=null&&saved!=live&&live==i.getTag()&&owned!=null&&live.get(LOCK)==owned)
            saved.remove(LOCK);
        return saved;
    }
    private static boolean valid(Mob a,Lease l,ServerLevel w){
        var t=l.foe.get();var i=l.skill.get();
        return i!=null&&t!=null&&enabled()&&w==l.level&&pair(a,t,w)&&learned(a,LOCK_ID)==i&&
               ownsReader(a,l.reader.get())&&!StockCastOwnership.blocksAci(a)&&!Combat.operatorDisabled(a)&&!SpellcraftPriority.blocks(a);
    }
    /** Permit unowned or foreign lock state unchanged, including a same-UUID replacement. */
    public static boolean beforeOwnedBattleRead(LivingEntity actor,ManasSkillInstance reader){
        if(!(actor instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return true;
        var lease=OWNED.get(a);
        if(lease==null)return true;
        var i=lease.skill.get();
        if(i==null||carrier(i)!=lease.carrier){OWNED.remove(a,lease);return true;}
        if(reader!=null&&reader!=i)return true;
        if(learned(a,LOCK_ID)!=i){OWNED.remove(a,lease);return reader==null;}
        if(!valid(a,lease,w)){close(a,lease);return false;}
        return true;
    }
    public static LivingEntity afterOwnedBattleRead(LivingEntity actor,LivingEntity picked){
        if(picked==null||!(actor instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return picked;
        var lease=OWNED.get(a);
        if(lease==null)return picked;
        return beforeOwnedBattleRead(a,null)&&lease.foe.get()==picked?picked:null;
    }
    private static void close(Mob a,Lease lease){
        if(!OWNED.remove(a,lease))return;
        var i=lease.skill.get();
        if(i!=null&&learned(a,LOCK_ID)==i&&carrier(i)==lease.carrier)
            ScopedNightmareStancesUnlock.aci$unlock(i,a,MODE,true);
    }
    static void tick(EntityTickEvent.Post e){
        if(!(e.getEntity() instanceof Mob a)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var lease=OWNED.get(a);
        if(lease!=null){
            var i=lease.skill.get();
            if(i==null||carrier(i)!=lease.carrier){OWNED.remove(a,lease);return;}
            if(!valid(a,lease,w))close(a,lease);
            return;
        }
        if(OPEN.get()==null&&a.tickCount%20==0&&enabled()&&a.getTarget() instanceof Mob t)open(a,t,w);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var lease:new ArrayList<>(OWNED.values())){
            var a=lease.actor.get();var t=lease.foe.get();var newTarget=e.getNewAboutToBeSetTarget();
            if(a!=null&&(e.getEntity()==a&&newTarget!=t||e.getEntity()==t&&newTarget!=a))close(a,lease);
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var lease:new ArrayList<>(OWNED.values())){
            var a=lease.actor.get();
            if(a!=null&&(e.getEntity()==a||e.getEntity()==lease.foe.get()))close(a,lease);
        }
    }
    static void stopped(ServerStoppedEvent e){OWNED.entrySet().removeIf(x->x.getValue().level.getServer()==e.getServer());}
}
