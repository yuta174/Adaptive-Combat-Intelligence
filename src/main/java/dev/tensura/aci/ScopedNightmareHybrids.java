package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.dualdragon.HybridDragon;
import com.github.hvnbael.trnightmare.ability.magic.dualdragon.HybridModeMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareDualDragonMagicConfig;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import dev.tensura.aci.mixin.ScopedNightmareHybridAccess;
import dev.tensura.aci.mixin.ScopedDualDragonState;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Leases only exact NPC-started native Hybrid Active and Meteor records. */
public enum ScopedNightmareHybrids implements AciApi.Adapter {
    ABYSS("abyss",8), METEOR_IRON("meteor_iron",12), MIASMA("miasma",5), NATURE_RUIN("nature_ruin",5);
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.dualdragon.HybridModeMagic";
    private static final double COST=40000D;
    private static final int LIFE=600, METEOR_DELAY=14;
    private static final double METEOR_RADIUS=3D;
    private static final ResourceLocation[] METEOR_INPUTS={
        ResourceLocation.parse("trnightmare:gravity_dragon_roar"),
        ResourceLocation.parse("trnightmare:gravity_god_bellow"),
        ResourceLocation.parse("trnightmare:iron_dragon_roar")
    };
    private final ResourceLocation id;
    private final double radius;
    ScopedNightmareHybrids(String id,double radius){this.id=ResourceLocation.parse("trnightmare:"+id+"_dragon_mode");this.radius=radius;}
    public interface ActiveRecord {
        LivingEntity aci$owner();
        HybridDragon.Hybrid aci$hybrid();
        long aci$until();
        HybridModeMagic aci$magic();
        ManasSkillInstance aci$instance();
    }
    public interface MeteorRecord {
        Vec3 aci$at();
        long aci$when();
    }
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)&&VerifiedLanes.pinnedCore();
    }
    private static final Map<Mob,Lease> OWNED=new IdentityHashMap<>();
    private static final Map<Object,Lease> QUEUED=new IdentityHashMap<>();
    private static final Set<Object> METEOR_IMPACTS=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<Mob> BAD_PAYMENT=Collections.newSetFromMap(new WeakHashMap<>());
    private static final ThreadLocal<Lease> START=new ThreadLocal<>(), OUTGOING=new ThreadLocal<>(), METEOR_BUILD=new ThreadLocal<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final class Lease {
        final ScopedNightmareHybrids row; final Mob actor,foe; final ServerLevel world;
        final ManasSkillInstance skill; final int key; final long born;
        Object state; boolean entered,paying,tried,paid,committed,revoked;
        Lease(ScopedNightmareHybrids r,Mob a,Mob t,ManasSkillInstance i,int k){
            row=r;actor=a;foe=t;world=(ServerLevel)a.level();skill=i;key=k;born=world.getGameTime();
        }
    }
    public static Set<String> ids(){return Set.of("abyss_dragon_mode","meteor_iron_dragon_mode","miasma_dragon_mode","nature_ruin_dragon_mode");}
    static ScopedNightmareHybrids adapter(ManasSkillInstance i){
        if(i==null||i.getModes()!=1||!TYPE.equals(i.getSkill().getClass().getName())
            ||!Settings.scopedNightmareHybrids||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic
            ||Settings.legacyNativeAdapters||!Profile.MATCH||!StockCastOwnership.pinnedPair())return null;
        for(var r:values())if(r.id.equals(i.getSkillId()))return r;
        return null;
    }
    private static boolean tuning(ScopedNightmareHybrids r){
        var c=NightmareDualDragonMagicConfig.get().Hybrids;
        if(c.magiculeCost!=COST||c.durationSeconds!=30||c.cooldown!=120||c.damageMultiplier!=1.15f||c.effectSeconds!=3f)return false;
        return switch(r){
            case ABYSS -> c.abyssRadius==8D&&c.abyssPull==.05D;
            case METEOR_IRON -> c.meteorChance==.25f&&c.meteorDamage==140f&&c.meteorRadius==METEOR_RADIUS;
            case MIASMA -> c.auraRadius==5D;
            case NATURE_RUIN -> c.auraRadius==5D&&c.decayDamage==20f&&c.ruinDrainShare==.05D;
        };
    }
    private static boolean learned(LivingEntity a,ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.getMastery()<0)return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean area(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(
            BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean pair(ScopedNightmareHybrids r,Mob a,Mob t,ManasSkillInstance i){
        if(r==null||a==null||t==null||adapter(i)!=r||!(i.getSkill() instanceof HybridModeMagic m)
            ||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||a.isPassenger()||t.isPassenger()||a.isVehicle()||t.isVehicle()||a.isUsingItem()||a.isSleeping()
            ||a.isShiftKeyDown()||a.isInLiquid()||t.isInLiquid()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)||a.distanceToSqr(t)>144
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||DragonForceModes.carrying(a)||SlayerModes.pending(a)
            ||w.getNearestPlayer(a,40)!=null||w.getNearestPlayer(t,40)!=null||!learned(a,i)||i.isToggled()
            ||!i.canInteractSkill(a)||!m.hybrid().name().equals(r.name())||!tuning(r)||!HybridDragon.knowsPartner(a,m.hybrid()))return false;
        return area(w,a.getBoundingBox().minmax(t.getBoundingBox()).inflate(r.radius+1));
    }
    private static boolean useful(ScopedNightmareHybrids r,Mob a,Mob t){
        if(a.distanceToSqr(t)>r.radius*r.radius)return false;
        if(r==ABYSS)return a.distanceToSqr(t)>4&&DragonSlayerKit.carriable(t);
        if(r!=METEOR_IRON)return true;
        var book=SkillAPI.getSkillsFrom(a);if(book==null)return false;
        for(var id:METEOR_INPUTS){
            var spell=book.getSkill(id).orElse(null);
            if(learned(a,spell)&&!spell.onCoolDown(0)&&spell.canActivateSkill(a,0)&&VerifiedLanes.couldMatch(a,spell))return true;
        }
        return false;
    }
    private static boolean ready(ScopedNightmareHybrids r,Mob a,Mob t,ManasSkillInstance i){
        if(!pair(r,a,t,i)||!useful(r,a,t)||i.isMastered(a)||i.onCoolDown(0)||!i.canActivateSkill(a,0)
            ||OWNED.containsKey(a)||BAD_PAYMENT.contains(a)||ScopedDualDragonState.aci$records().containsKey(a.getUUID())
            ||ScopedNightmareHybridAccess.aci$active().containsKey(a.getUUID())
            ||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        var m=(HybridModeMagic)i.getSkill();
        if(HybridDragon.onCooldown(a,m.hybrid())||m.getDefaultCastTime()!=0
            ||m.getMagiculeCost(a,i,0)!=COST||m.getAuraCost(a,i,0)!=0)return false;
        var e=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return e!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=COST+(r==METEOR_IRON?16000D:0D)+max*.10;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        return r!=null&&a.getTarget() instanceof Mob t&&ready(r,a,t,i);
    }
    public AciApi.Role role(){return AciApi.Role.BUFF;}
    public int mode(){return 0;}
    public boolean selfOnly(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 1;}
    public double priority(){return 91;}
    public double range(Mob a,ManasSkillInstance i){return 1;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a&&adapter(i)==this&&candidate(a,i);}

    private static boolean exactSlot(Lease x,ManasSkillInstance i){
        var storage=TensuraStorages.getAbilityFrom(x.actor);
        return x.skill==i&&storage!=null&&storage.isAbilityInActivePreset(x.key,i.getSkill(),0);
    }
    private static boolean owns(Lease x){
        return x.state!=null&&ScopedNightmareHybridAccess.aci$active().get(x.actor.getUUID())==x.state;
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable nativeRelease){
        if(START.get()!=null||!(t instanceof Mob foe)||!ready(adapter(i),a,foe,i))return false;
        var x=new Lease(adapter(i),a,foe,i,key);
        if(!exactSlot(x,i))return false;
        START.set(x);try{
            nativeRelease.run();
            x.committed=x.paid&&!x.revoked&&owns(x)&&pair(x.row,a,foe,i);
            return x.committed;
        }catch(Declined declined){return false;}
        finally{START.remove();if(!x.committed&&x.state!=null)retire(x);}
    }
    private static Lease actorLease(LivingEntity a){
        if(!(a instanceof Mob m)||OWNED.isEmpty())return null;
        var x=OWNED.get(m);return x!=null&&owns(x)?x:null;
    }
    private static Lease bodyLease(Object body){
        if(!(body instanceof ActiveRecord b)||!(b.aci$owner() instanceof Mob m)||OWNED.isEmpty())return null;
        var x=OWNED.get(m);return x!=null&&x.state==body?x:null;
    }
    public static boolean entry(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode){
        var x=START.get();if(x==null||x.actor!=a)return actorLease(a)==null;
        if(x.entered||x.revoked||ticks<0||ticks>2||key!=x.key||mode!=0||!exactSlot(x,i)||!ready(x.row,x.actor,x.foe,i))return false;
        x.entered=true;return true;
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativePay){
        var x=START.get();if(x==null||x.actor!=a)return nativePay.getAsBoolean();
        if(!x.entered||x.paying||x.tried||x.revoked||mode!=0||!exactSlot(x,i)||!ready(x.row,x.actor,x.foe,i))return true;
        x.tried=true;x.paying=true;
        try{
            var e=TensuraStorages.getExistenceFrom(x.actor);double mp=e.getMagicule(), ap=e.getAura();
            boolean failed=nativePay.getAsBoolean();
            x.paid=!failed&&e==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-e.getMagicule()-COST)<1e-5&&ap==e.getAura();
            if(!x.paid&&(!failed||mp!=e.getMagicule()||ap!=e.getAura()))BAD_PAYMENT.add(x.actor);
            return !x.paid||!pair(x.row,x.actor,x.foe,i);
        }finally{x.paying=false;}
    }
    public static void start(LivingEntity a,HybridDragon.Hybrid h,int life,ManasSkillInstance i,Runnable nativeStart){
        var x=START.get();if(x==null||x.actor!=a){nativeStart.run();return;}
        if(!x.paid||x.revoked||x.state!=null||life!=LIFE||h!=((HybridModeMagic)x.skill.getSkill()).hybrid()
            ||!exactSlot(x,i)||!pair(x.row,x.actor,x.foe,i)||ScopedNightmareHybridAccess.aci$active().containsKey(a.getUUID())
            ||ScopedDualDragonState.aci$records().containsKey(a.getUUID()))throw new Declined();
        nativeStart.run();if(!owns(x))throw new Declined();
    }
    public static Object put(Map<?,?> map,Object key,Object obj,LivingEntity a,Supplier<Object> nativePut){
        var x=START.get();if(x==null||x.actor!=a)return nativePut.get();
        if(map!=ScopedNightmareHybridAccess.aci$active()||!x.actor.getUUID().equals(key)||map.containsKey(key)
            ||!(obj instanceof ActiveRecord b)||b.aci$owner()!=a||b.aci$instance()!=x.skill||b.aci$magic()!=x.skill.getSkill()
            ||b.aci$hybrid()!=((HybridModeMagic)x.skill.getSkill()).hybrid()||b.aci$until()!=x.born+LIFE
            ||!x.paid||x.revoked||x.state!=null||!exactSlot(x,x.skill)||!pair(x.row,x.actor,x.foe,x.skill))throw new Declined();
        x.state=obj;OWNED.put(x.actor,x);
        var previous=nativePut.get();if(previous!=null||map.get(key)!=obj)throw new Declined();
        return previous;
    }
    private static boolean valid(Lease x,LivingEntity recipient){
        long age=x.world.getGameTime()-x.born;
        return x.committed&&!x.revoked&&recipient==x.foe&&x.actor.level()==x.world&&age>=0&&age<LIFE
            &&owns(x)&&pair(x.row,x.actor,x.foe,x.skill);
    }
    public static boolean roar(LivingEntity a){return actorLease(a)==null;}
    public static void outgoing(LivingIncomingDamageEvent event,Runnable nativeListener){
        var source=event.getSource();var cause=source.getEntity();
        var x=cause instanceof LivingEntity a?actorLease(a):null;
        if(x==null){
            var outer=OUTGOING.get();OUTGOING.remove();
            try{nativeListener.run();}finally{if(outer!=null)OUTGOING.set(outer);}
            return;
        }
        if(event.isCanceled()||!Float.isFinite(event.getAmount())||event.getAmount()<=0||!valid(x,event.getEntity())
            ||!(source instanceof TensuraDamageSource tensura)||!learned(x.actor,tensura.tensura$getAbilityInstance())||OUTGOING.get()!=null)return;
        OUTGOING.set(x);try{nativeListener.run();}finally{OUTGOING.remove();}
    }
    public static List<LivingEntity> splash(List<LivingEntity> found){
        var x=OUTGOING.get();return x==null?found:original(x,found);
    }
    private static List<LivingEntity> original(Lease x,List<LivingEntity> found){
        return valid(x,x.foe)&&found.stream().anyMatch(t->t==x.foe)?List.of(x.foe):List.of();
    }
    public static List<LivingEntity> aura(Object key,List<LivingEntity> found){
        var x=bodyLease(key);return x==null?found:original(x,found);
    }
    private static boolean refresh(Lease x,LivingEntity t,Holder<MobEffect> kind,float seconds,int amp){
        if(!valid(x,t)||(amp!=0&&(x.row!=METEOR_IRON||seconds!=2f||amp!=1))||seconds<=0||seconds>4
            ||!Float.isFinite(seconds)||t.hasEffect(kind))return false;
        var corrosion=TensuraMobEffects.getReference(TensuraMobEffects.CORROSION);
        return switch(x.row){
            case ABYSS -> kind.equals(TensuraMobEffects.getReference(TensuraMobEffects.TRUE_BLINDNESS))
                ||kind.equals(NightmareMobEffects.HEAVY_GRAVITY);
            case METEOR_IRON -> kind.equals(NightmareMobEffects.HEAVY_GRAVITY);
            case MIASMA,NATURE_RUIN -> kind.equals(corrosion);
        };
    }
    public static void hitEffect(LivingEntity t,Holder<MobEffect> kind,float seconds,int amp,Runnable stock){
        var x=OUTGOING.get();
        if(x==null)stock.run();
        else if(refresh(x,t,kind,seconds,amp))ScopedNightmareHybridStatus.run(x,t,kind,seconds,amp,()->valid(x,t),stock);
    }
    public static void auraEffect(Object body,LivingEntity t,Holder<MobEffect> kind,float seconds,int amp,Runnable stock){
        var x=bodyLease(body);
        if(x==null)stock.run();
        else if(seconds==2f&&refresh(x,t,kind,seconds,amp))ScopedNightmareHybridStatus.run(x,t,kind,seconds,amp,()->valid(x,t),stock);
    }
    public static boolean drainHeal(LivingEntity a,float amount){
        var x=OUTGOING.get();return x==null||x.row==NATURE_RUIN&&x.actor==a&&Float.isFinite(amount)&&amount>=0&&valid(x,x.foe);
    }
    public static boolean pull(Object body,LivingEntity t,double dx,double dy,double dz){
        var x=bodyLease(body);
        return x==null||x.row==ABYSS&&valid(x,t)&&Double.isFinite(dx)&&Double.isFinite(dz)
            &&dy==0D&&dx*dx+dz*dz<=.0025000001D;
    }
    public static boolean hurt(Object body,LivingEntity t,float amount,BooleanSupplier nativeHurt){
        var x=bodyLease(body);
        if(x==null)return nativeHurt.getAsBoolean();
        return (x.row==NATURE_RUIN&&amount==20f||x.row==METEOR_IRON&&amount==140f)&&valid(x,t)&&nativeHurt.getAsBoolean();
    }
    public static void meteor(ServerLevel w,Object active,LivingEntity t,Runnable nativeMeteor){
        var x=OUTGOING.get();
        if(x==null){
            var outer=METEOR_BUILD.get();METEOR_BUILD.remove();
            try{if(bodyLease(active)==null)nativeMeteor.run();}finally{if(outer!=null)METEOR_BUILD.set(outer);}
            return;
        }
        if(METEOR_BUILD.get()!=null||w!=x.world||active!=x.state||x.row!=METEOR_IRON||!valid(x,t))return;
        METEOR_BUILD.set(x);try{nativeMeteor.run();}finally{METEOR_BUILD.remove();}
    }
    public static boolean enqueueMeteor(List<?> list,Object o,BooleanSupplier nativeAdd){
        var x=METEOR_BUILD.get();if(x==null)return nativeAdd.getAsBoolean();
        if(x.row!=METEOR_IRON||!valid(x,x.foe)||list!=ScopedNightmareHybridAccess.aci$meteors()
            ||!(o instanceof MeteorRecord m)||m.aci$when()!=x.world.getGameTime()+METEOR_DELAY
            ||!DragonDashes.same(m.aci$at(),x.foe.position())||!area(x.world,new AABB(m.aci$at(),m.aci$at()).inflate(METEOR_RADIUS+2))
            ||QUEUED.containsValue(x))return false;
        // The exact sole provider add is inside meteor() called by onHit for this marked Active.
        // Reject instead of installing an unowned record if any construction check differs.
        if(!nativeAdd.getAsBoolean())return false;
        QUEUED.put(o,x);return true;
    }
    private static boolean validMeteor(Object o,Lease x){
        if(!(o instanceof MeteorRecord m)||!valid(x,x.foe))return false;
        long clock=x.world.getGameTime();
        return clock<=m.aci$when()&&clock>=m.aci$when()-METEOR_DELAY
            &&area(x.world,new AABB(m.aci$at(),m.aci$at()).inflate(METEOR_RADIUS+2));
    }
    private static Lease pendingMeteor(Object o){return QUEUED.get(o);}
    public static List<LivingEntity> meteorTargets(Object o,List<LivingEntity> found){
        var x=pendingMeteor(o);return x==null?found:QUEUED.get(o)==x&&validMeteor(o,x)?original(x,found):List.of();
    }
    public static boolean meteorHurt(Object o,Object active,LivingEntity t,float amount,BooleanSupplier nativeHurt){
        var x=pendingMeteor(o);
        if(x==null)return bodyLease(active)==null&&nativeHurt.getAsBoolean();
        if(active!=x.state||x.row!=METEOR_IRON||amount!=140f||!validMeteor(o,x)||!valid(x,t)||!METEOR_IMPACTS.add(o))return false;
        return nativeHurt.getAsBoolean();
    }
    public static void meteorEffect(Object o,LivingEntity t,Holder<MobEffect> kind,float seconds,int amp,Runnable stock){
        var x=pendingMeteor(o);
        if(x==null)stock.run();
        else if(METEOR_IMPACTS.contains(o)&&validMeteor(o,x)&&seconds==2f&&amp==1&&refresh(x,t,kind,seconds,amp))
            ScopedNightmareHybridStatus.run(x,t,kind,seconds,amp,()->valid(x,t),stock);
    }
    private static void removeMeteors(Lease x){
        for(var it=QUEUED.entrySet().iterator();it.hasNext();){
            var entry=it.next();if(entry.getValue()!=x)continue;
            Object key=entry.getKey();ScopedNightmareHybridAccess.aci$meteors().removeIf(o->o==key);METEOR_IMPACTS.remove(key);it.remove();
        }
    }
    private static void revoke(Lease x){x.revoked=true;ScopedNightmareHybridStatus.revoke(x);}
    private static void retire(Lease x){
        revoke(x);removeMeteors(x);
        if(owns(x))HybridDragon.end(x.actor,true);
        OWNED.remove(x.actor,x);
    }
    public static void prune(MinecraftServer server){
        if(!server.isSameThread())return;
        for(var x:List.copyOf(OWNED.values()))if(x.world.getServer()==server&&!valid(x,x.foe))retire(x);
        if(QUEUED.isEmpty())return;
        var list=ScopedNightmareHybridAccess.aci$meteors();
        for(var it=QUEUED.entrySet().iterator();it.hasNext();){
            var e=it.next();var x=e.getValue();if(x.world.getServer()!=server)continue;
            Object key=e.getKey();
            if(!validMeteor(key,x)||list.stream().noneMatch(o->o==key)){list.removeIf(o->o==key);METEOR_IMPACTS.remove(key);it.remove();}
        }
    }
    private static boolean changed(Lease x,LivingChangeTargetEvent e){
        var actor=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        return actor==x.actor&&next!=x.foe||actor==x.foe&&next!=x.actor;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var x=START.get();if(x!=null&&changed(x,e))revoke(x);
        for(var f:List.copyOf(OWNED.values()))if(f.world==w&&changed(f,e))revoke(f);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var x=START.get();if(x!=null&&(e.getEntity()==x.actor||e.getEntity()==x.foe))revoke(x);
        for(var f:List.copyOf(OWNED.values()))if(f.world==w&&(e.getEntity()==f.actor||e.getEntity()==f.foe))revoke(f);
    }
    static void stopped(ServerStoppedEvent e){
        for(var x:List.copyOf(OWNED.values()))if(x.world.getServer()==e.getServer()){
            x.revoked=true;ScopedNightmareHybridStatus.forget(x);removeMeteors(x);OWNED.remove(x.actor,x);
        }
    }
}
