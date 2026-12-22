package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareLuminMagicConfig;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareEarthMagicConfig;
import com.github.hvnbael.trnightmare.entity.lumin.PhotonBoltEntity;
import com.github.hvnbael.trnightmare.entity.beam.DrillBreakEntity;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Pinned native held cadence and one-paid-body insertion, shared by a held and a released variant. */
public enum ScopedNightmareBodies implements AciApi.Adapter {
    PHOTON("photon_barrage",ScopedNightmareBodies.PHOTON_TYPE,1,150D,28,18),
    DRILL("drill_break",ScopedNightmareBodies.DRILL_TYPE,20,50000D,42,55);
    public static final String PHOTON_TYPE="com.github.hvnbael.trnightmare.ability.magic.light.PhotonBarrageMagic";
    public static final String DRILL_TYPE="com.github.hvnbael.trnightmare.ability.magic.earth.DrillBreakMagic";
    public static final String PHOTON_BODY="com.github.hvnbael.trnightmare.entity.lumin.PhotonBoltEntity";
    public static final String DRILL_BODY="com.github.hvnbael.trnightmare.entity.beam.DrillBreakEntity";
    private static final String FIRING="LuminBarrageFiring", OWNED="aci_own_nightmare_held_body";
    private static final int LAST=10, INTERVAL=5;
    private static final class Pins {
        static final boolean FULL=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()&&
            OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private final ResourceLocation id;final String type;final int cast,reach,life;final double cost;
    ScopedNightmareBodies(String id,String type,int cast,double cost,int reach,int life){
        this.id=ResourceLocation.fromNamespaceAndPath("trnightmare",id);this.type=type;this.cast=cast;this.cost=cost;this.reach=reach;this.life=life;
    }
    public interface Hook {}
    private static final class Flow {
        final ScopedNightmareBodies route;final Mob a,t;final ManasSkillInstance i;final int key;final ServerLevel w; final long start;
        int previous=-1;boolean revoked,closed,accepted;CompoundTag tag;
        Flow(ScopedNightmareBodies r,Mob a,Mob t,ManasSkillInstance i,int key){
            route=r;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();start=w.getGameTime();
        }
    }
    private static final class Brief {
        final Flow f;final int tick;final boolean release;
        boolean entered,attempted,paid,inserted;
        Brief(Flow f,int tick,boolean release){this.f=f;this.tick=tick;this.release=release;}
    }
    private static final class Shot {
        final Flow f;final Vec3 start;final float hit;final long created;
        boolean inserted,hitAttempted,revoked;
        Shot(Flow f,Vec3 start,float hit){this.f=f;this.start=start;this.hit=hit;created=f.w.getGameTime();}
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final Map<Mob,Flow> HELD=new WeakHashMap<>();
    private static final Map<Mob,Long> BUSY=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Boolean> FAILED_FINISH=new WeakHashMap<>();
    private static final Map<Entity,Shot> SHOTS=new WeakHashMap<>();
    private static final ThreadLocal<Brief> INPUT=new ThreadLocal<>();
    private static final ThreadLocal<Shot> IMPACT=new ThreadLocal<>();

    static ScopedNightmareBodies adapter(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!"trnightmare".equals(i.getSkillId().getNamespace())
            ||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic||!Settings.scopedNightmareBodies||Settings.legacyNativeAdapters
            ||!(i.getSkill() instanceof Hook)||i.getModes()!=1||!Pins.FULL)return null;
        for(var r:values())if(i.getSkillId().equals(r.id)&&r.type.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private boolean config(Mob a,ManasSkillInstance i){
        if(adapter(i)!=this||!(i.getSkill() instanceof Magic k)||k.getMagiculeCost(a,i,0)!=cost
            ||k.getAuraCost(a,i,0)!=0D||k.getCastingTime(i,a)!=cast)return false;
        if(this==PHOTON){var c=ConfigRegistry.getConfig(NightmareLuminMagicConfig.class).PhotonBarrage;
            return c!=null&&c.magiculePerBolt==150D&&c.cooldown==3&&c.fireInterval==5&&c.damage==16.88F
                &&c.speed==3D&&c.range==32D&&c.spread==3D;}
        var c=ConfigRegistry.getConfig(NightmareEarthMagicConfig.class).DrillBreak;
        return c!=null&&c.castTime==1&&c.magiculeCost==50000D&&c.damage==450F&&c.barrierBypass==3F
            &&c.range==48D&&c.speed==1.5D&&c.radius==1.6F&&c.grindTicks==20;
    }
    private static boolean record(Mob a,ManasSkillInstance i){
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&i!=null&&!i.isTemporarySkill()&&!i.isSubInstance()&&
            !i.shouldRemove()&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private boolean live(Mob a,Mob t,ManasSkillInstance i){
        return a.getClass()==GoblinEntity.class&&t.getClass()==Zombie.class&&a.level() instanceof ServerLevel w
            &&w.getServer().isSameThread()&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()
            &&!t.isInvulnerable()&&t.isPickable()&&!a.isUsingItem()&&!a.isShiftKeyDown()&&!a.isInLiquid()&&!t.isInLiquid()
            &&a.getTarget()==t&&t.getTarget()==a&&Combat.eligibleBaseDelayedAttack(a,t)&&!StockCastOwnership.blocksAci(a)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&w.getNearestPlayer(a,48)==null&&w.getNearestPlayer(t,48)==null&&a.distanceToSqr(t)<=reach*reach
            &&record(a,i)&&i.getMastery()>=0&&!i.isMastered(a)&&config(a,i)&&(this!=DRILL||!TensuraGameRules.canSkillGrief(w));
    }
    private static boolean budget(Mob a,double due){
        var ep=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return ep!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(ep.getAura())&&Double.isFinite(ep.getMagicule())
            &&ep.getMagicule()>=due+Math.max(1D,max*.10);
    }
    private static boolean loaded(ServerLevel w,Vec3 start,Vec3 stop,double pad){
        if(start==null||stop==null||!Double.isFinite(start.lengthSqr())||!Double.isFinite(stop.lengthSqr()))return false;
        var b=new AABB(start,stop).inflate(pad);
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);if(r==null||!(a.getTarget() instanceof Mob t)||!r.live(a,t,i)||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)<9||!i.canActivateSkill(a,0)||!i.canInteractSkill(a)||i.onCoolDown(0)
            ||!loaded((ServerLevel)a.level(),a.getEyePosition(),t.getEyePosition(),r==PHOTON?2D:3D))return false;
        if(r==PHOTON){
            if(FAILED_FINISH.containsKey(a))return false;
            var f=HELD.get(a);
            if(f!=null)return f.i==i&&f.t==t&&!f.revoked&&!f.closed&&(f.tag==null||ownsTag(f));
            return (i.getTag()==null||!i.getTag().contains(FIRING))&&a.level().getGameTime()>=BUSY.getOrDefault(a,0L)&&budget(a,3*r.cost);
        }
        return budget(a,r.cost);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!candidate(a,i)||a.getTarget()!=t)return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return true;
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return cast;}
    public double range(Mob a,ManasSkillInstance i){return reach;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public double priority(){return 60;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}

    private static boolean slotted(Flow f){
        var slots=TensuraStorages.getAbilityFrom(f.a);return slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean ready(Flow f){
        return !f.revoked&&!f.closed&&f.route.live(f.a,f.t,f.i)&&f.a.hasLineOfSight(f.t)&&slotted(f)
            &&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0)&&f.i.canInteractSkill(f.a)&&
            (f.route==DRILL||HELD.get(f.a)==f&&!((f.tag!=null)&&!ownsTag(f)));
    }
    private static boolean ownsTag(Flow f){return f.tag!=null&&f.i.getTag()==f.tag&&f.tag.getBoolean(FIRING);}
    static boolean hold(Mob a,LivingEntity target,ManasSkillInstance i,int key,int tick,BooleanSupplier stock){
        var r=adapter(i);if(r==null||INPUT.get()!=null||!(target instanceof Mob t)||!aim(a,t,i))return false;
        Flow f;
        if(r==PHOTON){
            f=HELD.get(a);if(f==null){if(tick!=0)return false;f=new Flow(r,a,t,i,key);HELD.put(a,f);}
            if(f.i!=i||f.t!=t||f.key!=key||tick>LAST||tick!=f.previous+1||f.w.getGameTime()-f.start>LAST+2)return false;
            f.previous=tick;
        }else{
            if(tick<0||tick>=r.cast)return false;f=new Flow(r,a,t,i,key);
        }
        if(!ready(f))return false;
        var b=new Brief(f,tick,false);INPUT.set(b);
        try{
            boolean go=stock.getAsBoolean();
            if(r==PHOTON&&tick%INTERVAL==0&&(!b.inserted||!b.paid||!ownsTag(f)))return false;
            return go&&!f.revoked&&(r==DRILL||tick<LAST);
        }catch(Declined no){return false;}finally{INPUT.remove();}
    }
    static boolean drillRelease(Mob a,LivingEntity target,ManasSkillInstance i,int key,int tick,Runnable stock){
        if(!(target instanceof Mob t)||INPUT.get()!=null||tick!=DRILL.cast||adapter(i)!=DRILL||!aim(a,t,i))return false;
        var f=new Flow(DRILL,a,t,i,key);var b=new Brief(f,tick,true);
        if(!ready(f))return false;
        INPUT.set(b);try{stock.run();return b.inserted&&b.paid&&i.getCoolDown(0)==6;}
        catch(Declined no){return false;}finally{INPUT.remove();}
    }
    static boolean hasPhoton(Mob a,ManasSkillInstance i){var f=HELD.get(a);return f!=null&&f.i==i;}
    static boolean finishPhoton(Mob a,ManasSkillInstance i,int key,int tick,Runnable stock){
        var f=HELD.get(a);
        if(f==null||f.i!=i||f.key!=key||f.closed||f.route!=PHOTON||INPUT.get()!=null)return false;
        f.closed=true;
        try{
            if(ownsTag(f)&&f.w==a.level()&&a.isAlive()&&record(a,i)&&slotted(f)&&!StockCastOwnership.blocksAci(a)
                &&NativeOwnership.confirmedUnowned(a)&&f.route.config(a,i)){
                var b=new Brief(f,tick,true);INPUT.set(b);
                try{stock.run();return b.entered&&!ownsTag(f)&&i.getCoolDown(0)==3;}
                finally{INPUT.remove();}
            }
            return !f.accepted;
        }finally{HELD.remove(a,f);}
    }
    static void abandon(Mob a){var f=HELD.remove(a);if(f!=null){f.closed=true;f.revoked=true;}}
    static void failedFinish(Mob a){FAILED_FINISH.put(a,true);abandon(a);}

    private static Brief active(LivingEntity a){var b=INPUT.get();return b!=null&&b.f.a==a?b:null;}
    public static boolean heldHook(LivingEntity a,ManasSkillInstance i,int tick,int mode,BooleanSupplier stock){
        var b=active(a);
        if(b==null){foreign(a,i);return stock.getAsBoolean();}
        if(b.release||b.entered||b.f.i!=i||b.tick!=tick||mode!=0||!ready(b.f))throw new Declined();
        b.entered=true;return stock.getAsBoolean();
    }
    public static void releaseHook(LivingEntity a,ManasSkillInstance i,int tick,int key,int mode,Runnable stock){
        var b=active(a);
        if(b==null){foreign(a,i);stock.run();return;}
        if(!b.release||b.entered||b.f.i!=i||b.tick!=tick||b.f.key!=key||mode!=0||
            (b.f.route==PHOTON?!ownsTag(b.f)||!slotted(b.f):!ready(b.f)))throw new Declined();
        b.entered=true;stock.run();
    }
    private static void foreign(LivingEntity a,ManasSkillInstance i){
        if(a instanceof Mob m){var f=HELD.get(m);if(f!=null&&f.i==i){f.revoked=true;f.tag=null;}}
    }
    public static boolean circle(LivingEntity a,ManasSkillInstance i){
        var b=active(a);return b==null||b.f.route!=DRILL||b.f.i!=i||!b.entered||b.release;
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,double ap,double mp,BooleanSupplier stock){
        var b=active(a);if(b==null)return stock.getAsBoolean();
        var f=b.f;
        if(!b.entered||b.attempted||!ready(f)||(f.route==DRILL?!b.release||f.i!=i||mode!=0:b.release||b.tick%INTERVAL!=0||ap!=0D||mp!=f.route.cost)
            ||!budget(f.a,f.route.cost))throw new Declined();
        b.attempted=true;
        var ep=TensuraStorages.getExistenceFrom(a);double before=ep.getMagicule(),aura=ep.getAura();
        if(stock.getAsBoolean())throw new Declined();
        b.paid=TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(before-ep.getMagicule()-f.route.cost)<=.000001&&ep.getAura()==aura;
        if(!b.paid)throw new Declined();return false;
    }
    public static void setFiring(CompoundTag tag,String key,boolean v,LivingEntity a,ManasSkillInstance i,Runnable stock){
        var b=active(a);if(b==null){stock.run();return;}
        var f=b.f;
        if(f.route!=PHOTON||f.i!=i||b.release||!b.paid||!ready(f)||!FIRING.equals(key)||!v||tag!=i.getTag()
            ||(tag.contains(FIRING)&&!ownsTag(f)))throw new Declined();
        stock.run();if(!tag.getBoolean(FIRING))throw new Declined();f.tag=tag;
    }
    public static boolean insert(Level w,Entity e,LivingEntity a,ManasSkillInstance i,Object implementation,int mode,
                                 Vec3 pos,Vec3 direction,float hit,double speed,double reach,BooleanSupplier stock){
        var b=active(a);if(b==null)return stock.getAsBoolean();
        var f=b.f;var r=f.route;
        if(b.inserted||!b.entered||!b.paid||!ready(f)||f.i!=i||mode!=0||w!=f.w||e.level()!=w||e.shouldBeSaved())throw new Declined();
        if(r==PHOTON){
            if(b.release||!ownsTag(f)||!(e instanceof PhotonBoltEntity p)||e.getClass()!=PhotonBoltEntity.class||p.getOwner()!=a
                ||implementation!=i.getSkill()||speed!=3D||reach!=32D||!Float.isFinite(hit)||hit<=0F||hit>48F
                ||p.getDamage()!=hit||p.getMode()!=0||pos.distanceToSqr(a.getEyePosition())>2D||!p.position().equals(pos)
                ||p.getDeltaMovement().distanceToSqr(direction.scale(speed))>1e-7||!loaded(f.w,pos,pos.add(direction.scale(35)),1.5))throw new Declined();
        }else{
            if(!b.release||!(e instanceof DrillBreakEntity p)||e.getClass()!=DrillBreakEntity.class
                ||TensuraGameRules.canSkillGrief(w)||!p.getStart().equals(p.position())||p.getStart().distanceToSqr(a.getEyePosition())>4D
                ||Math.abs(p.getDir().lengthSqr()-1D)>1e-6||p.getRadius()!=1.6F||
                !loaded(f.w,p.getStart(),p.getStart().add(p.getDir().scale(50D)),2.5))throw new Declined();
            pos=p.getStart();hit=450F;
        }
        var shot=new Shot(f,pos,hit);e.getPersistentData().putBoolean(OWNED,true);SHOTS.put(e,shot);
        if(!stock.getAsBoolean()||f.w.getEntity(e.getUUID())!=e){shot.revoked=true;e.discard();throw new Declined();}
        shot.inserted=true;b.inserted=true;f.accepted=true;
        if(r==PHOTON)BUSY.put(f.a,f.w.getGameTime()+80);
        return true;
    }
    private static boolean marked(Entity e){return e!=null&&e.level() instanceof ServerLevel&&e.getPersistentData().getBoolean(OWNED);}
    private static boolean current(Entity e,Shot s){
        if(s==null||!s.inserted||s.revoked||s.f.revoked||e.isRemoved()||s.f.w!=e.level()||s.f.w.getEntity(e.getUUID())!=e)return false;
        var f=s.f;long age=f.w.getGameTime()-s.created;
        return age>=0&&age<=f.route.life&&f.route.live(f.a,f.t,f.i)&&
            (!(e instanceof PhotonBoltEntity p)||p.getOwner()==f.a)&&
            loaded(f.w,e.position(),e.position().add(e instanceof DrillBreakEntity b?b.getDir().scale(1.5):e.getDeltaMovement()),3);
    }
    public static void tick(Entity e,Runnable stock){
        if(!marked(e)){stock.run();return;}
        if(!current(e,SHOTS.get(e))){e.discard();return;}stock.run();
    }
    public static boolean allowTerrain(Entity e){return !marked(e);}
    public static boolean recipient(Entity e,LivingEntity t){
        if(!marked(e))return true;
        var s=SHOTS.get(e);return current(e,s)&&s.f.t==t;
    }
    private static boolean attributed(Shot s,DamageSource d){
        return d!=null&&d.getEntity()==s.f.a&&d instanceof TensuraDamageSource td
            &&td.tensura$getAbilityInstance()==s.f.i&&td.tensura$getAbilityMode()==0;
    }
    public static boolean damage(Entity e,LivingEntity t,DamageSource s,float raw,BooleanSupplier stock){
        if(!marked(e))return stock.getAsBoolean();
        var x=SHOTS.get(e);
        if(!recipient(e,t)||x.hitAttempted||raw!=x.hit||!attributed(x,s)||
            !s.is(x.f.route==DRILL?TensuraDamageTypes.SPEAR:TensuraDamageTypes.LIGHT_ELEMENTAL))return false;
        x.hitAttempted=true;
        var prior=IMPACT.get();IMPACT.set(x);
        try{return stock.getAsBoolean();}finally{if(prior==null)IMPACT.remove();else IMPACT.set(prior);}
    }
    public static boolean late(Entity t,DamageSource d){
        var x=IMPACT.get();
        return x==null||!attributed(x,d)||x.f.t==t&&!x.revoked&&!x.f.revoked&&x.f.route.live(x.f.a,x.f.t,x.f.i);
    }
    private static void revoke(Entity e,Predicate<Flow> veto){
        for(var f:HELD.values())if(f.w==e.level()&&veto.test(f))f.revoked=true;
        for(var s:SHOTS.values())if(s.f.w==e.level()&&veto.test(s.f)){s.revoked=true;s.f.revoked=true;}
    }
    static void target(LivingChangeTargetEvent e){
        if(!e.isCanceled())revoke(e.getEntity(),f->f.a==e.getEntity()&&e.getNewAboutToBeSetTarget()!=f.t||f.t==e.getEntity()&&e.getNewAboutToBeSetTarget()!=f.a);
    }
    static void leave(EntityLeaveLevelEvent e){
        var a=e.getEntity();revoke(a,f->f.a==a||f.t==a);if(a instanceof Mob m){abandon(m);BUSY.remove(m);}
    }
    static void stopped(ServerStoppedEvent e){
        HELD.values().removeIf(f->f.w.getServer()==e.getServer()); SHOTS.values().removeIf(s->s.f.w.getServer()==e.getServer());
        BUSY.keySet().removeIf(a->a.level() instanceof ServerLevel w&&w.getServer()==e.getServer());
        FAILED_FINISH.keySet().removeIf(a->a.level() instanceof ServerLevel w&&w.getServer()==e.getServer());
    }
}

