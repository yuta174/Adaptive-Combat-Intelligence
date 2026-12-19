package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Mastered Thunder Rain mode 1, native charge writes in an original-pair private sleeve. */
public enum ScopedThunderCoat implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="io.github.manasmods.tensura.ability.magic.aspectual.lightning.ThunderRainMagic";
    static final ResourceLocation ID=ResourceLocation.parse("tensura:thunder_rain");
    public interface Woven {}
    private static final String NATIVE_COUNT="CoatTime";
    private static final int MODE=1, TICKS=100, COUNT=5, LIFETIME=160;
    private static final double MP=70000D;
    private static final float RAW=100F;
    private static final Map<Mob,Lease> LIVE=new IdentityHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Lease> RELEASE=new ThreadLocal<>();
    private static final ThreadLocal<Hit> OUTPUT=new ThreadLocal<>();
    private static final class Denied extends RuntimeException {Denied(){super(null,null,false,false);}}
    private static final class Lease {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;
        final long born;
        final CompoundTag state=new CompoundTag();
        final Set<DamageSource> consumed=Collections.newSetFromMap(new IdentityHashMap<>());
        boolean entering,tag,attempted,paid,armed,revoked;
        Lease(Mob a,Mob t,ManasSkillInstance i,int key){
            this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();born=w.getGameTime();
        }
        int left(){return state.getInt(NATIVE_COUNT);}
        boolean casting(){
            var slot=TensuraStorages.getAbilityFrom(a);
            return active(this,false)&&slot!=null&&slot.isAbilityInActivePreset(key,i.getSkill(),MODE);
        }
    }
    private static final class Hit {
        final Lease q;final DamageSource physical;final int pre;
        boolean read,committed,hit;
        Hit(Lease q,DamageSource incoming){this.q=q;physical=incoming;pre=q.left();}
    }
    static ScopedThunderCoat adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters&&Settings.scopedThunderCoat
            &&i!=null&&i.getSkill() instanceof Woven&&i.getModes()==2&&ID.equals(i.getSkillId())
            &&TYPE.equals(i.getSkill().getClass().getName())&&OfflinePackProjectileProfile.matches()
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()?INPUT:null;
    }
    private static boolean noStockCoat(ManasSkillInstance i){
        var tag=i.getTag();return tag==null||tag.getInt(NATIVE_COUNT)==0;
    }
    private static boolean tune(Mob a,ManasSkillInstance i){
        var cfg=ConfigRegistry.getConfig(AspectualMagicConfig.class).ThunderRain;
        return i.getSkill() instanceof Magic m&&cfg!=null&&cfg.castTimeMastered==TICKS
            &&cfg.magiculeCost==MP&&cfg.coatNumber==COUNT&&cfg.coatDamage==RAW
            &&m.getCastingTime(i,a)==TICKS&&m.getMagiculeCost(a,i,MODE)==MP&&m.getAuraCost(a,i,MODE)==0D
            &&m.nextMode(a,i,0,false)==MODE;
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)!=INPUT||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()
            ||a.isNoAi()||t.isNoAi()||t.isInvulnerable()||!t.isPickable()||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.isAlliedTo(t)||t.isAlliedTo(a)||a.getTarget()!=t||t.getTarget()!=a||a.distanceToSqr(t)>64D||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()
            ||i.isToggled()||!Double.isFinite(i.getMastery())||!i.isMastered(a)||!i.canInteractSkill(a)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!Combat.ordinaryMovementMob(a)||!tune(a,i)||!noStockCoat(i))return false;
        var skills=SkillAPI.getSkillsFrom(a);return skills!=null&&skills.getSkill(ID).orElse(null)==i;
    }
    private static boolean active(Lease q,boolean armed){
        long age=q.w.getGameTime()-q.born;
        return !q.revoked&&LIVE.get(q.a)==q&&age>=0&&age<=LIFETIME&&(!armed||q.armed)
            &&pair(q.a,q.t,q.i);
    }
    private static boolean reserve(Mob a){
        if(!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        var x=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=MP+Math.max(1D,max*.1D);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&pair(a,t,i)&&!LIVE.containsKey(a)&&LIVE.size()<32
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&!i.onCoolDown(MODE)&&i.canActivateSkill(a,MODE)
            &&i.getSkill() instanceof Magic m&&!m.isCastingBlocked(i,a)&&reserve(a);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return MODE;}
    public int castTicks(Mob a,ManasSkillInstance i){return TICKS;}
    public double range(Mob a,ManasSkillInstance i){return 8D;}
    public double priority(){return 67D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(RELEASE.get()!=null||!(t instanceof Mob foe)||a.getTarget()!=t||!candidate(a,i))return false;
        var q=new Lease(a,foe,i,key);LIVE.put(a,q);NEXT.put(a,q.born+180);
        if(!q.casting()){retire(q);return false;}
        double master=i.getMastery();int cd=i.getCoolDown(MODE);
        RELEASE.set(q);
        try{
            stock.run();
            q.armed=q.entering&&q.tag&&q.paid&&q.left()==COUNT&&q.casting()
                &&i.getCoolDown(MODE)==cd&&i.getMastery()==master;
            return q.armed;
        }catch(Denied|Combat.InputDeclined ignored){return false;}
        finally{RELEASE.remove();if(!q.armed)retire(q);}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode,Runnable stock){
        var q=RELEASE.get();
        if(q==null||q.a!=a){
            var old=LIVE.get(a);if(old!=null&&old.i==i)retire(old);
            stock.run();return;
        }
        if(q.entering||q.i!=i||ticks!=TICKS||key!=q.key||mode!=MODE||!q.casting())throw new Denied();
        q.entering=true;stock.run();
    }
    public static CompoundTag releaseTag(ManasSkillInstance i,LivingEntity a,int key,int mode,Supplier<CompoundTag> stock){
        var q=RELEASE.get();if(q==null||q.a!=a)return stock.get();
        if(!q.entering||q.i!=i||q.key!=key||mode!=MODE||q.tag||!q.casting())throw new Denied();
        q.tag=true;return q.state;
    }
    public static boolean bill(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var q=RELEASE.get();if(q==null||q.a!=a)return stock.getAsBoolean();
        if(!q.entering||!q.tag||q.i!=i||mode!=MODE||q.attempted||q.left()!=0||!q.casting()||!reserve(q.a))return true;
        q.attempted=true;var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        q.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==x&&Math.abs((mp-x.getMagicule())-MP)<1.e-5&&ap==x.getAura();
        return !q.paid||!q.casting();
    }
    private static boolean physical(Lease q,LivingEntity t,DamageSource d){
        return t==q.t&&d!=null&&d.is(DamageTypes.MOB_ATTACK)&&d.getDirectEntity()==q.a&&d.getEntity()==q.a
            &&q.a.distanceToSqr(q.t)<=16D&&active(q,true);
    }
    public static boolean damage(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,BooleanSupplier stock){
        var q=LIVE.get(a);
        if(q==null||q.i!=i)return stock.getAsBoolean();
        if(!noStockCoat(i)){retire(q);return stock.getAsBoolean();}
        if(!physical(q,t,d)||q.left()<=0||q.left()>COUNT||q.consumed.contains(d)||OUTPUT.get()!=null)return true;
        var h=new Hit(q,d);OUTPUT.set(h);
        try{return stock.getAsBoolean();}
        finally{OUTPUT.remove();if(q.left()<=0||!active(q,true))retire(q);}
    }
    public static CompoundTag hitTag(ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d,Supplier<CompoundTag> stock){
        var h=OUTPUT.get();if(h==null||h.q.a!=a||h.q.i!=i)return stock.get();
        if(h.physical!=d||!physical(h.q,t,d)||h.read)return new CompoundTag();
        h.read=true;return h.q.state;
    }
    public static boolean counterWrite(CompoundTag tag,String key,int value,ManasSkillInstance i,LivingEntity a,LivingEntity t,DamageSource d){
        var h=OUTPUT.get();if(h==null||tag!=h.q.state)return true;
        if(!h.read||h.committed||h.q.i!=i||h.q.a!=a||!physical(h.q,t,d)||d!=h.physical||!NATIVE_COUNT.equals(key)
            ||h.q.left()!=h.pre||value!=h.pre-1||!h.q.consumed.add(d))return false;
        h.committed=true;return true;
    }
    public static boolean frameWrite(LivingEntity t,LivingEntity a,ManasSkillInstance i,DamageSource d,boolean after){
        var h=OUTPUT.get();
        return h==null||h.q.a!=a||h.q.i!=i||h.physical!=d
            ||h.committed&&(!after||h.hit)&&physical(h.q,t,d);
    }
    public static boolean proc(LivingEntity t,LivingEntity a,ManasSkillInstance i,DamageSource incoming,DamageSource own,float raw,BooleanSupplier stock){
        var h=OUTPUT.get();
        if(h==null||h.q.a!=a||h.q.i!=i||h.physical!=incoming)return stock.getAsBoolean();
        if(h.hit||!frameWrite(t,a,i,incoming,false)||t!=h.q.t||own==null||raw!=RAW||own.getEntity()!=a
            ||own.getDirectEntity()!=a||!own.is(TensuraDamageTypes.LIGHTNING_ELEMENTAL)
            ||!(own instanceof TensuraDamageSource s)||s.tensura$getAbilityInstance()!=i||s.tensura$getAbilityMode()!=MODE)return false;
        h.hit=true;return stock.getAsBoolean();
    }
    private static void retire(Lease q){q.revoked=true;LIVE.remove(q.a,q);}
    static void post(ServerTickEvent.Post e){for(var q:new ArrayList<>(LIVE.values()))if(q.w.getServer()==e.getServer()&&!active(q,true))retire(q);}
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var q:new ArrayList<>(LIVE.values()))if(e.getEntity()==q.a&&e.getNewAboutToBeSetTarget()!=q.t
            ||e.getEntity()==q.t&&e.getNewAboutToBeSetTarget()!=q.a)retire(q);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var q:new ArrayList<>(LIVE.values()))if(e.getEntity()==q.a||e.getEntity()==q.t)retire(q);
    }
    static void stopped(ServerStoppedEvent e){for(var q:new ArrayList<>(LIVE.values()))if(q.w.getServer()==e.getServer())retire(q);}
}
