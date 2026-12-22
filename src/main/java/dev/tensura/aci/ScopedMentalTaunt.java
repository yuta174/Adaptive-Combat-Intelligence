package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.mental.MentalTauntMagic;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** The original already-angered wolf may genuinely reacquire after its own naturally completed anger timer. */
public enum ScopedMentalTaunt implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.mental.MentalTauntMagic";
    static final ResourceLocation ID=ResourceLocation.parse("trnightmare:mental_taunt");
    private static final int CHANT=60,MAX=69,TIMER_MIN=54,TIMER_MAX=64,FRESH=9,CD=10;
    private static final double COST=12000D,RANGE=12D;
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Denied extends RuntimeException {Denied(){super(null,null,false,false);}}
    public interface SkillMarker {}
    public interface Goals {GoalSelector aci$mentalTargets();}
    private static final class Cast {
        final GoblinEntity a;final Wolf t;final ManasSkillInstance i;final ServerLevel w;final long born;final int key;
        TickingSkill held;int age=-1;long loss=Long.MIN_VALUE,committed=Long.MIN_VALUE;
        boolean revoked;
        Cast(GoblinEntity a,Wolf t,ManasSkillInstance i,int k){this.a=a;this.t=t;this.i=i;key=k;w=(ServerLevel)a.level();born=w.getGameTime();}
    }
    private static final class Input {
        final Cast f;final long now;
        boolean played,paid,scanned,requested,entered,stored;
        Input(Cast f){this.f=f;now=f.w.getGameTime();}
    }
    private static final Map<Mob,Cast> ACTIVE=new IdentityHashMap<>();
    private static final Map<Wolf,Cast> WOLVES=new IdentityHashMap<>(),REACQUIRED=new IdentityHashMap<>();
    private static final ThreadLocal<Input> RELEASE=new ThreadLocal<>(),WRITE=new ThreadLocal<>();
    private static final ThreadLocal<Cast> EXPIRING=new ThreadLocal<>();
    static ScopedMentalTaunt adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.experimentalMentalTaunt&&!Settings.legacyNativeAdapters
            &&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof MentalTauntMagic
            &&i.getSkill() instanceof SkillMarker&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean identity(ServerLevel w,LivingEntity e){
        return e.isAlive()&&!e.isRemoved()&&e.level()==w&&w.getEntity(e.getUUID())==e&&w.getEntity(e.getId())==e;
    }
    private static boolean clearGoals(Wolf t){
        return (Object)t instanceof Goals g&&g.aci$mentalTargets()!=null&&g.aci$mentalTargets().getAvailableGoals().stream().noneMatch(WrappedGoal::isRunning);
    }
    private static boolean pair(Cast f){
        var a=f.a;var t=f.t;var w=f.w;var book=SkillAPI.getSkillsFrom(a);
        return !f.revoked&&adapter(f.i)!=null&&w.getServer().isSameThread()&&a.getClass()==GoblinEntity.class
            &&t.getClass()==Wolf.class&&t.getType()==EntityType.WOLF&&!t.isTame()&&t.getOwnerUUID()==null&&!t.isOrderedToSit()
            &&identity(w,a)&&identity(w,t)&&a.getTarget()==t&&a.canAttack(t)&&t.canAttack(a)
            &&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&!a.isNoAi()&&!a.isBaby()&&!t.isNoAi()&&!t.isBaby()&&!a.isPassenger()&&!t.isPassenger()
            &&!a.isVehicle()&&!t.isVehicle()&&!a.isInLiquid()&&!t.isInLiquid()&&!a.isSleeping()
            &&!a.isUsingItem()&&!a.isShiftKeyDown()&&!t.isInvulnerable()&&t.isPickable()
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)&&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&w.players().stream().noneMatch(p->p.distanceToSqr(a)<4096D||p.distanceToSqr(t)<4096D)
            &&a.distanceToSqr(t)<=RANGE*RANGE&&book!=null&&book.getSkill(ID).orElse(null)==f.i
            &&!f.i.isTemporarySkill()&&!f.i.isSubInstance()&&!f.i.shouldRemove()&&!f.i.isToggled()&&f.i.canInteractSkill(a);
    }
    private static boolean clear(Cast f){
        var b=f.a.getBoundingBox().inflate(RANGE);var w=f.w;
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ))
            &&b.intersects(f.t.getBoundingBox())&&w.getEntitiesOfClass(Mob.class,b,x->x!=f.a&&x!=f.t&&x.isAlive()).isEmpty();
    }
    private static boolean funds(Cast f){
        if(!(f.i.getSkill() instanceof MentalTauntMagic s))return false;
        var x=TensuraStorages.getExistenceFrom(f.a);double max=EnergyHelper.getMaxMagicule(f.a);
        return x!=null&&!f.a.hasInfiniteMaterials()&&Double.isFinite(max)&&max>0D&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=COST+Math.max(1D,max*.1D)&&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0)
            &&!s.isCastingBlocked(f.i,f.a)&&s.getCastingTime(f.i,f.a)==CHANT&&s.getMagiculeCost(f.a,f.i,0)==COST&&s.getAuraCost(f.a,f.i,0)==0D;
    }
    private static boolean angry(Cast f){
        return f.t.getTarget()==f.a&&f.a.getUUID().equals(f.t.getPersistentAngerTarget())&&f.t.getRemainingPersistentAngerTime()>0
            &&f.t.getLastHurtByMob()==null&&clearGoals(f.t);
    }
    private static boolean calm(Cast f){
        return f.t.getTarget()==null&&f.t.getPersistentAngerTarget()==null&&f.t.getRemainingPersistentAngerTime()==0
            &&f.t.getLastHurtByMob()==null&&clearGoals(f.t);
    }
    private static boolean fresh(Cast f){
        return f.loss!=Long.MIN_VALUE&&f.w.getGameTime()-f.loss>=0L&&f.w.getGameTime()-f.loss<=FRESH&&calm(f);
    }
    private static boolean opportunity(Cast f){
        if(!pair(f)||!clear(f)||!funds(f))return false;
        if(ACTIVE.get(f.a)==f)return (f.loss==Long.MIN_VALUE?angry(f):fresh(f))&&WOLVES.get(f.t)==f;
        int left=f.t.getRemainingPersistentAngerTime();
        return !WOLVES.containsKey(f.t)&&!REACQUIRED.containsKey(f.t)&&angry(f)&&left>=TIMER_MIN&&left<=TIMER_MAX;
    }
    private static Cast draft(Mob a,LivingEntity t,ManasSkillInstance i,int k){
        if(!(a instanceof GoblinEntity g)||!(t instanceof Wolf w)||!(a.level() instanceof ServerLevel))return null;
        var f=ACTIVE.get(a);
        return f==null?new Cast(g,w,i,k):f.t==t&&f.i==i?f:null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=draft(a,a.getTarget(),i,-1);return f!=null&&opportunity(f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var f=draft(a,t,i,-1);return f!=null&&opportunity(f);
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public double priority(){return 74D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slot(Cast f){
        var x=TensuraStorages.getAbilityFrom(f.a);return x!=null&&x.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean held(Cast f,TickingSkill h,int t){
        var b=SkillAPI.getSkillsFrom(f.a);
        return h!=null&&f.held==h&&h.getDuration()==t&&b!=null&&b.getHeldSkills().size()==1
            &&b.getHeldSkills().getFirst()==h&&h.matches(f.i.getSkill(),0,f.key);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int k,BooleanSupplier stock){
        var f=draft(a,t,i,k);var b=SkillAPI.getSkillsFrom(a);
        if(f==null||b==null||ACTIVE.containsKey(a)||ACTIVE.size()>=16||!b.getHeldSkills().isEmpty()
            ||!opportunity(f)||!slot(f)||!stock.getAsBoolean()||b.getHeldSkills().size()!=1)return false;
        f.held=b.getHeldSkills().getFirst();
        if(!held(f,f.held,0)||WOLVES.putIfAbsent(f.t,f)!=null)return false;
        ACTIVE.put(a,f);return true;
    }
    static boolean drive(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill h,int k,BooleanSupplier stock,Runnable release){
        var f=ACTIVE.get(a);int age=h.getDuration();
        if(f==null||f.i!=i||f.t!=t||f.key!=k||age!=f.age+1||age>MAX||f.w.getGameTime()-f.born>MAX+3
            ||!held(f,h,age)||!opportunity(f))return false;
        f.age=age;
        if(age>CHANT&&fresh(f)){release.run();return false;}
        return age<MAX&&stock.getAsBoolean();
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int k,Runnable stock){
        var f=ACTIVE.get(a);
        if(f==null||f.i!=i||f.t!=t||f.key!=k||f.age<=CHANT||!held(f,f.held,f.age)
            ||!opportunity(f)||!fresh(f)||!slot(f)||RELEASE.get()!=null)return false;
        var n=new Input(f);RELEASE.set(n);
        try{
            stock.run();
            boolean success=n.played&&n.paid&&n.scanned&&n.requested&&n.entered&&n.stored&&f.t.getTarget()==f.a
                &&i.getCoolDown(0)==CD&&pair(f);
            if(success){f.committed=n.now;REACQUIRED.put(f.t,f);}
            return success;
        }catch(Denied refused){return false;}
        finally{RELEASE.remove();}
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=ACTIVE.get(a);
        if(f!=null&&i==f.i){ACTIVE.remove(a,f);WOLVES.remove(f.t,f);if(f.committed==Long.MIN_VALUE)f.revoked=true;}
    }
    public static void wolfClock(Wolf t,ServerLevel w,boolean onlyPlayersPause,Runnable stock){
        var f=WOLVES.get(t);
        boolean clock=f!=null&&w==f.w&&f.loss==Long.MIN_VALUE&&onlyPlayersPause&&EXPIRING.get()==null
            &&ACTIVE.get(f.a)==f&&pair(f)&&clear(f)&&angry(f)&&t.getRemainingPersistentAngerTime()==1;
        if(clock)EXPIRING.set(f);
        try{stock.run();}
        finally{if(clock)EXPIRING.remove();}
        if(clock&&ACTIVE.get(f.a)==f&&pair(f)&&calm(f))f.loss=w.getGameTime();
        var r=REACQUIRED.get(t);
        if(r!=null&&w==r.w&&w.getGameTime()-r.committed<=3&&pair(r)&&t.getTarget()==r.a
            &&r.a.getUUID().equals(t.getPersistentAngerTarget())&&t.getRemainingPersistentAngerTime()>0){
            REACQUIRED.remove(t,r);Combat.directControlOutcome(r.a,t,r.i,true);
        }
    }
    private static boolean authority(Input n){
        var f=n.f;
        return RELEASE.get()==n&&ACTIVE.get(f.a)==f&&WOLVES.get(f.t)==f&&f.w.getGameTime()==n.now
            &&pair(f)&&clear(f)&&fresh(f)&&slot(f);
    }
    public static void body(ManasSkillInstance i,LivingEntity a,int age,int k,int m,Runnable stock){
        var n=RELEASE.get();
        if(n==null||n.f.a!=a||n.f.i!=i){
            if(a instanceof Mob mob){var f=ACTIVE.get(mob);if(f!=null&&f.i==i)return;}
            stock.run();return;
        }
        if(n.played||n.f.key!=k||age!=n.f.age||m!=0||!authority(n))throw new Denied();
        n.played=true;stock.run();
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var n=RELEASE.get();if(n==null||n.f.a!=a||n.f.i!=i)return stock.getAsBoolean();
        if(!n.played||n.paid||m!=0||!authority(n)||!funds(n.f))return true;
        var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        if(stock.getAsBoolean())return true;
        n.paid=x==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-x.getMagicule()-COST)<1e-7&&x.getAura()==ap;
        return !n.paid||!authority(n);
    }
    public static <T extends Entity> List<T> scan(Level w,Class<T> type,AABB area,Supplier<List<T>> stock){
        var n=RELEASE.get();if(n==null)return stock.get();var f=n.f;
        if(!n.paid||n.scanned||!authority(n)||w!=f.w||(Class<?>)type!=Mob.class||!area.equals(f.a.getBoundingBox().inflate(RANGE)))throw new Denied();
        var result=stock.get();if(result.size()!=1||result.getFirst()!=f.t)throw new Denied();
        n.scanned=true;return result;
    }
    public static void offer(Mob mob,LivingEntity target,Runnable stock){
        var n=RELEASE.get();if(n==null){stock.run();return;}
        if(WRITE.get()!=null||n.requested||!n.scanned||!authority(n)||mob!=n.f.t||target!=n.f.a)throw new Denied();
        n.requested=true;WRITE.set(n);try{stock.run();}finally{WRITE.remove();}
    }
    public static boolean beforeWrite(Mob mob,LivingEntity requested,LivingEntity prior){
        var n=WRITE.get();if(n==null||mob!=n.f.t)return true;
        if(n.entered||n.stored||!n.requested||requested!=n.f.a||prior!=null||!authority(n))return false;
        n.entered=true;return true;
    }
    public static boolean commit(Mob mob,LivingEntity candidate,LivingEntity requested,LivingEntity prior,Runnable stock){
        var n=WRITE.get();if(n==null||mob!=n.f.t){stock.run();return true;}
        if(!n.entered||n.stored||requested!=n.f.a||candidate!=n.f.a||prior!=null||!authority(n))return false;
        stock.run();n.stored=mob.getTarget()==n.f.a;return n.stored;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var n=WRITE.get();
        for(var f:ACTIVE.values()){
            if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t)f.revoked=true;
            if(e.getEntity()==f.t&&!(n!=null&&n.f==f&&e.getNewAboutToBeSetTarget()==f.a)
                &&!(EXPIRING.get()==f&&e.getNewAboutToBeSetTarget()==null)&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:ACTIVE.values())if(e.getEntity()==f.a||e.getEntity()==f.t)f.revoked=true;
        for(var f:REACQUIRED.values())if(e.getEntity()==f.a||e.getEntity()==f.t)f.revoked=true;
    }
    static void tick(ServerTickEvent.Post e){
        for(var f:List.copyOf(ACTIVE.values()))if(f.w.getServer()==e.getServer()&&(f.revoked||f.w.getGameTime()-f.born>MAX+4))finish(f.a,f.i);
        REACQUIRED.values().removeIf(f->f.w.getServer()==e.getServer()&&(f.revoked||f.w.getGameTime()-f.committed>3));
    }
    static void stop(ServerStoppedEvent e){
        ACTIVE.values().removeIf(f->f.w.getServer()==e.getServer());WOLVES.values().removeIf(f->f.w.getServer()==e.getServer());
        REACQUIRED.values().removeIf(f->f.w.getServer()==e.getServer());
    }
}
