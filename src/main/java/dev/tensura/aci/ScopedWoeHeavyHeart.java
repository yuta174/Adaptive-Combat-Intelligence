package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.storage.ep.IExistence;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Exact mode-2 Woe paid curse and its provider-owned, original-pair duration. */
public final class ScopedWoeHeavyHeart implements AciApi.Adapter {
    public static final ScopedWoeHeavyHeart INPUT=new ScopedWoeHeavyHeart();
    public static final String POWERS="com.github.hvnbael.trnightmare.ability.skill.unique.woe.WoePowers";
    public interface EntryHook {}
    public interface RecordHook {
        UUID aci$owner();
        WeakReference<LivingEntity> aci$target();
        long aci$until();
        long aci$lockUntil();
        long aci$nextToggle();
        boolean aci$switchUltimates();
        double aci$mpCap();
    }
    private static final String MEL="com.github.hvnbael.trnightmare.ability.skill.unique.MelancholySkill";
    private static final String QET="com.github.hvnbael.trnightmare.ability.skill.ultimate.QetebSkill";
    private static final ResourceLocation MEL_ID=ResourceLocation.parse("trnightmare:melancholy"),QET_ID=ResourceLocation.parse("trnightmare:qeteb");
    private static final int MODE=2,DURATION=200,CD=30;
    private static final double COST=2000D,RAY=24D;
    private static final class Pin {
        static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final class Decline extends RuntimeException{Decline(){super(null,null,false,false);}}
    private record Sample(long tick,double mp,long replenished){}
    private static final Map<Mob,Sample> SAMPLE=new WeakHashMap<>();
    private static final Map<Mob,Frame> BY_SOURCE=new IdentityHashMap<>();
    private static final Map<Object,Frame> OWNED=new IdentityHashMap<>();
    private static final ThreadLocal<Frame> PRESS=new ThreadLocal<>();
    private static final ThreadLocal<Pulse> TICK=new ThreadLocal<>();
    private static final class Frame {
        final Mob a,t;final ServerLevel w;final ManasSkillInstance i;final int key;final long born;
        Map<UUID,Object> ledger;Object record;
        boolean selected,attempted,paid,revoked,live;
        Frame(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;w=(ServerLevel)a.level();this.i=i;this.key=key;born=w.getGameTime();}
    }
    private static final class Pulse {
        final LivingEntity owner;Frame current;
        Pulse(LivingEntity owner){this.owner=owner;}
    }
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic
        &&Settings.scopedWoeHeavyHeart&&!Settings.legacyNativeAdapters&&Pin.EXACT;}
    static boolean matches(ManasSkillInstance i){
        if(i==null||!enabled()||!(i.getSkill() instanceof EntryHook))return false;
        var k=i.getSkill().getClass().getName();
        return MEL_ID.equals(i.getSkillId())&&MEL.equals(k)&&i.getModes()==3||QET_ID.equals(i.getSkillId())&&QET.equals(k)&&i.getModes()==4;
    }
    private static boolean config(ManasSkillInstance i){
        try{
            var cl=Class.forName("com.github.hvnbael.trnightmare.config.ability.skill.WoeConfig",false,i.getSkill().getClass().getClassLoader());
            var root=cl.getMethod("get").invoke(null);var m=cl.getField("melancholy").get(root);if(m==null)return false;
            var type=m.getClass();return !cl.getField("affectAllies").getBoolean(root)
                &&type.getField("heavyHeartCost").getDouble(m)==COST&&type.getField("heavyHeartRange").getDouble(m)==RAY
                &&type.getField("heavyHeartSeconds").getInt(m)*20==DURATION&&type.getField("heavyHeartCooldownSeconds").getInt(m)==CD
                &&type.getField("heavyHeartToggleIntervalSeconds").getInt(m)==3&&type.getField("heavyHeartUniqueLockSeconds").getInt(m)==5;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError no){return false;}
    }
    private static boolean loaded(ServerLevel w,AABB box){return w.getWorldBorder().isWithinBounds(box)&&w.hasChunksAt(
        BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));}
    private static boolean noToggleCascade(Mob t){
        var b=SkillAPI.getSkillsFrom(t);return b!=null&&b.getLearnedSkills().stream().noneMatch(ManasSkillInstance::isToggled);
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(t==null||!matches(i)||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class&&t.getClass()!=Skeleton.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.getTarget()!=t||t.getTarget()!=a||t.isInvulnerable()||!t.isPickable()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||!a.hasLineOfSight(t)||a.distanceToSqr(t)>RAY*RAY
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()||i.isMastered(a)
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)||!noToggleCascade(t)||!config(i))return false;
        var b=SkillAPI.getSkillsFrom(a);var tag=i.getTag();return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i
            &&(tag==null||!tag.getBoolean("woe.titan"))&&loaded(w,new AABB(a.getEyePosition(),t.getEyePosition()).inflate(1));
    }
    private static boolean afforded(Mob a){var ex=TensuraStorages.getExistenceFrom(a);
        return ex!=null&&Double.isFinite(ex.getAura())&&Double.isFinite(ex.getMagicule())&&ex.getMagicule()>=COST+1;
    }
    private static boolean actualRecovery(Mob t){
        var ex=TensuraStorages.getExistenceFrom(t);if(ex==null)return false;
        double mp=ex.getMagicule(),max=EnergyHelper.getMaxMagicule(t);
        if(!Double.isFinite(mp)||!Double.isFinite(max)||max<1||mp<0||max-mp<.01)return false;
        long now=t.level().getGameTime();var old=SAMPLE.get(t);long recent=Long.MIN_VALUE;
        if(old!=null&&now>=old.tick&&now-old.tick<=60L){
            if(mp>old.mp+.0001)recent=now;
            else if(old.replenished!=Long.MIN_VALUE&&now-old.replenished<=60L)recent=old.replenished;
        }
        SAMPLE.put(t,new Sample(now,mp,recent));
        return recent!=Long.MIN_VALUE;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!(a.getTarget() instanceof Mob t)||!pair(a,t,i)||BY_SOURCE.containsKey(a)||!afforded(a)||i.onCoolDown(MODE)
            ||!i.canActivateSkill(a,MODE)||!(i.getSkill() instanceof TensuraSkill s)||s.getAuraCost(a,i,MODE)!=0D)return false;
        var f=PRESS.get();return f!=null&&f.a==a&&f.t==t&&f.i==i||actualRecovery(t);
    }
    @Override public AciApi.Role role(){return AciApi.Role.CONTROL;}
    @Override public boolean pressed(){return true;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public int mode(){return MODE;}
    @Override public double range(Mob a,ManasSkillInstance i){return RAY;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public double priority(){return 81;}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double quote){return COST;}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slot(Frame f){
        var b=TensuraStorages.getAbilityFrom(f.a);return b!=null&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),MODE);
    }
    static boolean start(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(PRESS.get()!=null||!(t instanceof Mob foe)||!INPUT.eligible(a,t,i))return false;
        var f=new Frame(a,foe,i,key);
        if(!slot(f))return false;
        PRESS.set(f);
        try{
            if(!stock.getAsBoolean()||!f.paid||f.record==null||f.ledger.get(foe.getUUID())!=f.record
                ||OWNED.get(f.record)!=f||!pair(a,foe,i)||i.getCoolDown(MODE)!=CD)return false;
            f.live=true;BY_SOURCE.put(a,f);return true;
        }catch(Decline invalid){return false;}
        finally{PRESS.remove();if(!f.live&&f.record!=null)drop(f);}
    }
    public static LivingEntity select(Map<UUID,?> curses,LivingEntity a,double range,boolean ignoreAllies,Supplier<LivingEntity> stock){
        var f=PRESS.get();if(f==null||f.a!=a)return stock.get();
        if(f.selected||range!=RAY||!ignoreAllies||!slot(f)||!pair(f.a,f.t,f.i)||curses.containsKey(f.t.getUUID()))return null;
        var p=f.a.getEyePosition();
        if(!loaded(f.w,new AABB(p,p.add(f.a.getViewVector(1F).scale(range))).inflate(2)))return null;
        var selected=stock.get();
        if(selected!=f.t||!pair(f.a,f.t,f.i)||curses.containsKey(f.t.getUUID()))return null;
        f.selected=true;return selected;
    }
    public static void pay(IExistence e,double value,LivingEntity a,ManasSkillInstance i,int mode,Runnable debit,Map<UUID,?> curses){
        var f=PRESS.get();if(f==null||f.a!=a){debit.run();return;}
        if(f.i!=i||mode!=MODE||!f.selected||f.attempted||!slot(f)||!pair(f.a,f.t,i)||!afforded(f.a)
            ||TensuraStorages.getExistenceFrom(a)!=e||curses.containsKey(f.t.getUUID()))throw new Decline();
        double ap=e.getAura(),mp=e.getMagicule();
        if(value!=mp-COST)throw new Decline();f.attempted=true;debit.run();
        f.paid=TensuraStorages.getExistenceFrom(a)==e&&e.getAura()==ap&&e.getMagicule()==value;
        if(!f.paid)throw new Decline();
    }
    @SuppressWarnings("unchecked")
    public static Object bind(Map<Object,Object> map,Object victim,Object nativeCurse,LivingEntity a,ManasSkillInstance i,int mode,Supplier<Object> stock){
        var f=PRESS.get();if(f==null||f.a!=a)return stock.get();
        if(f.i!=i||mode!=MODE||!f.paid||f.record!=null||!slot(f)||!pair(f.a,f.t,i)||!f.t.getUUID().equals(victim)
            ||map.containsKey(victim)||!(nativeCurse instanceof RecordHook c)||!f.a.getUUID().equals(c.aci$owner())||c.aci$target().get()!=f.t
            ||c.aci$until()!=f.born+DURATION||c.aci$nextToggle()!=f.born||c.aci$mpCap()>=0)return fail();
        boolean qet=QET_ID.equals(i.getSkillId());
        if(c.aci$lockUntil()!=(qet?c.aci$until():f.born)||c.aci$switchUltimates()!=(qet&&EnergyHelper.getMaxEP(f.t)<EnergyHelper.getMaxEP(f.a)))return fail();
        Object prior=stock.get();
        if(prior!=null||map.get(victim)!=nativeCurse)return fail();
        f.ledger=(Map<UUID,Object>)(Map<?,?>)map;f.record=nativeCurse;OWNED.put(nativeCurse,f);
        return prior;
    }
    private static Object fail(){throw new Decline();}
    private static boolean valid(Frame f){
        return f!=null&&f.live&&!f.revoked&&BY_SOURCE.get(f.a)==f&&OWNED.get(f.record)==f&&f.ledger.get(f.t.getUUID())==f.record
            &&f.record instanceof RecordHook c&&c.aci$target().get()==f.t&&f.w.getGameTime()<c.aci$until()&&pair(f.a,f.t,f.i);
    }
    private static void drop(Frame f){
        f.revoked=true;BY_SOURCE.remove(f.a,f);OWNED.remove(f.record,f);
        if(f.ledger!=null)f.ledger.remove(f.t.getUUID(),f.record);
    }
    public static Object nativeRead(Object value,LivingEntity t){
        var f=OWNED.get(value);
        return f==null||f.t==t&&valid(f)?value:null;
    }
    public static void tickCurses(LivingEntity a,Runnable stock){
        var old=TICK.get();TICK.set(new Pulse(a));
        try{stock.run();}finally{if(old==null)TICK.remove();else TICK.set(old);}
    }
    public static Object inTick(Object record){
        var p=TICK.get();if(p!=null)p.current=OWNED.get(record);
        return record;
    }
    public static Object target(Object original){
        var p=TICK.get();var f=p==null?null:p.current;
        return f!=null&&(p.owner!=f.a||original!=f.t||!valid(f))?null:original; // native iterator removes its expired/invalid row
    }
    public static boolean mayClamp(IExistence e,double value){
        var p=TICK.get();var f=p==null?null:p.current;
        return f==null||p.owner==f.a&&valid(f)&&TensuraStorages.getExistenceFrom(f.t)==e&&Double.isFinite(value)
            &&value>=0D&&value<=e.getMagicule()&&value==((RecordHook)f.record).aci$mpCap();
    }
    public static boolean maySwitch(LivingEntity t){
        var p=TICK.get();var f=p==null?null:p.current;
        // Initial exact branch only admits no-toggle subjects, avoiding any unrelated onToggleOff callbacks.
        return f==null||p.owner==f.a&&t==f.t&&valid(f)&&noToggleCascade(f.t);
    }
    static void targetEvent(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(BY_SOURCE.values()))if(f.w==w&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t
            ||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:List.copyOf(BY_SOURCE.values()))if(f.w==w&&(e.getEntity()==f.a||e.getEntity()==f.t))f.revoked=true;
    }
    static void sweep(ServerTickEvent.Post e){
        for(var f:List.copyOf(BY_SOURCE.values()))if(f.w.getServer()==e.getServer()&&!valid(f))drop(f);
    }
    static void stop(ServerStoppedEvent e){
        for(var f:List.copyOf(BY_SOURCE.values()))if(f.w.getServer()==e.getServer())drop(f);
        SAMPLE.clear();
    }
    private ScopedWoeHeavyHeart(){}
}
