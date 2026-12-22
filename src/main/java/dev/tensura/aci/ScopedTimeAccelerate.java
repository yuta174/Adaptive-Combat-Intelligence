package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareTimeMagicConfig;
import com.github.hvnbael.trnightmare.ability.magic.time.TimeMagic;
import dev.tensura.aci.mixin.ScopedTimeAccelerateAccess;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Scoped native self-Accelerate record, attributes and native learned spell cooldown decrements. */
public enum ScopedTimeAccelerate implements AciApi.Adapter {
    INPUT;
    public static final String CLASS=ScopedTime.PKG+"AccelerateMagic",TIME=ScopedTime.TIME,ACCEL=TIME+"$Accel";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:accelerate");
    private static final ResourceLocation SPEED=ResourceLocation.parse("trnightmare:time_accelerate_speed"),
        ATTACK=ResourceLocation.parse("trnightmare:time_accelerate_attack");
    private static final double MP=1000D,BONUS=.4D;
    private static final int LIFE=200,CD=25;
    private static final class Exact {static final boolean P=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)
        &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();}
    public interface NativeAccel {
        LivingEntity aci$subject();
        int aci$left();
        void aci$left(int n);
    }
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final ThreadLocal<Start> IN=new ThreadLocal<>();
    private static final ThreadLocal<Lease> TICK=new ThreadLocal<>();
    private static final Map<Object,Lease> LEASES=new IdentityHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final class Start {
        final Mob actor,foe;
        final ManasSkillInstance skill;
        final ServerLevel world;
        final int key;
        boolean attempted,paid,entered,admitted,revoked;
        Lease lease;
        Start(Mob a,Mob t,ManasSkillInstance i,int key){actor=a;foe=t;skill=i;this.key=key;world=(ServerLevel)a.level();}
    }
    private static final class Lease {
        final WeakReference<Mob> actor,foe;
        final WeakReference<ManasSkillInstance> skill;
        final ServerLevel world;
        final long expiry;
        final Object record;
        AttributeModifier speed,attack;
        boolean armed,revoked,foreign;
        Lease(Start f,Object record){
            actor=new WeakReference<>(f.actor);foe=new WeakReference<>(f.foe);skill=new WeakReference<>(f.skill);
            world=f.world;expiry=world.getGameTime()+LIFE+1;this.record=record;
        }
    }
    static ScopedTimeAccelerate adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.timeAccelerate
            &&!Settings.legacyNativeAdapters&&Exact.P&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Magic&&CLASS.equals(i.getSkill().getClass().getName())?INPUT:null;
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        var c=ConfigRegistry.getConfig(NightmareTimeMagicConfig.class).Accelerate;
        var spell=(Magic)i.getSkill();
        return c!=null&&c.castTicks==0&&c.magiculeCost==MP&&c.cooldown==CD&&c.durationTicks==LIFE
            &&c.movementSpeedBonus==BONUS&&c.attackSpeedBonus==BONUS&&c.spellCooldownRateBonus==.5D
            &&spell.getCastingTime(i,a)==1&&spell.getMagiculeCost(a,i,0)==MP&&spell.getAuraCost(a,i,0)==0;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(a==null||t==null||adapter(i)!=INPUT||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||!a.canAttack(t)||!t.canAttack(a)||!a.onGround()||a.isPassenger()||a.isVehicle()||a.isInLiquid()
            ||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.distanceToSqr(t)>144||!a.hasLineOfSight(t)
            ||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||DragonForceModes.carrying(a)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||!config(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private static AttributeInstance attr(Mob a,boolean move){return a.getAttribute(move?Attributes.MOVEMENT_SPEED:Attributes.ATTACK_SPEED);}
    private static AttributeModifier mod(Mob a,boolean move){
        var x=attr(a,move);return x==null?null:x.getModifier(move?SPEED:ATTACK);
    }
    private static boolean shape(AttributeModifier m){return m!=null&&m.amount()==BONUS&&m.operation()==AttributeModifier.Operation.ADD_MULTIPLIED_BASE;}
    private static boolean vacant(Mob a){
        try{return attr(a,true)!=null&&attr(a,false)!=null&&mod(a,true)==null&&mod(a,false)==null
            &&!TimeMagic.isAccelerated(a)&&!ScopedTimeAccelerateAccess.aci$records().containsKey(a.getUUID());}
        catch(RuntimeException|LinkageError unavailable){return false;}
    }
    private static boolean funds(Mob a){
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&a.getAttribute(TensuraAttributes.MAGIC_COST_MULTIPLIER)!=null&&a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)==1D
            &&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=MP+Math.max(1D,max*.1D);
    }
    private static boolean helpful(Mob a,Mob t,ManasSkillInstance i){
        var b=SkillAPI.getSkillsFrom(a);
        return b!=null&&b.getLearnedSkills().size()<=128&&(a.distanceToSqr(t)>=25
            ||b.getLearnedSkills().stream().anyMatch(s->s!=i&&!s.isTemporarySkill()&&!s.isSubInstance()
                &&s.getSkill() instanceof Magic&&s.getCooldownList().stream().anyMatch(c->c>=10)));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&live(a,t,i)&&vacant(a)&&helpful(a,t,i)
            &&funds(a)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L);
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public double priority(){return 62;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return 1;}
    public double range(Mob a,ManasSkillInstance i){return 12;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    private static Start at(LivingEntity a){var f=IN.get();return f!=null&&f.actor==a?f:null;}
    private static boolean current(Start f){
        var slots=TensuraStorages.getAbilityFrom(f.actor);
        return !f.revoked&&f.actor.level()==f.world&&live(f.actor,f.foe,f.skill)
            &&slots!=null&&slots.isAbilityInActivePreset(f.key,f.skill.getSkill(),0);
    }
    static boolean release(Mob a,LivingEntity target,ManasSkillInstance i,int key,Runnable nativeRelease){
        if(IN.get()!=null||!(target instanceof Mob t)||!INPUT.eligible(a,t,i))return false;
        var f=new Start(a,t,i,key);if(!current(f))return false;IN.set(f);
        try{
            nativeRelease.run();
            if(f.lease==null||!f.paid||!f.admitted||f.lease.foreign||!current(f)||!i.onCoolDown(0)
                ||ScopedTimeAccelerateAccess.aci$records().get(a.getUUID())!=f.lease.record)return false;
            f.lease.armed=shape(f.lease.speed)&&shape(f.lease.attack)&&f.lease.speed==mod(a,true)&&f.lease.attack==mod(a,false);
            return f.lease.armed;
        }catch(Declined ignore){return false;}
        finally{
            try{if(f.lease!=null&&!f.lease.armed){revoke(f.lease);expire(f.lease);}}
            finally{IN.remove();}
        }
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=at(a);if(f==null)return stock.getAsBoolean();
        if(f.attempted||f.skill!=i||mode!=0||!current(f)||!vacant(f.actor)||!funds(f.actor)||i.onCoolDown(mode)||!i.canActivateSkill(a,mode))return true;
        var x=TensuraStorages.getExistenceFrom(a);double m=x.getMagicule(),p=x.getAura();
        f.attempted=true;NEXT.put(f.actor,f.world.getGameTime()+20L*CD);
        f.paid=!stock.getAsBoolean()&&x==TensuraStorages.getExistenceFrom(a)&&Math.abs(m-x.getMagicule()-MP)<1e-6&&p==x.getAura();
        return !f.paid;
    }
    public static void begin(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var f=at(a);if(f==null){stock.run();return;}
        if(!f.paid||f.entered||f.skill!=i||mode!=0||!current(f)||!vacant(f.actor))throw new Declined();
        f.entered=true;stock.run();
    }
    public static Object admit(Map<?,?> map,Object key,Object value,LivingEntity owner,Supplier<Object> stock){
        var f=at(owner);
        if(f==null){
            var l=LEASES.get(map.get(key));
            if(l!=null){l.foreign=true;revoke(l);LEASES.remove(l.record);}
            return stock.get();
        }
        if(!f.entered||!f.paid||f.admitted||!f.actor.getUUID().equals(key)||!current(f)||!vacant(f.actor)
            ||!(value instanceof NativeAccel r)||r.aci$subject()!=owner||r.aci$left()!=LIFE||!ACCEL.equals(value.getClass().getName()))
            throw new Declined();
        var prior=stock.get();
        if(prior!=null||map.get(key)!=value)throw new Declined();
        f.admitted=true;f.lease=new Lease(f,value);LEASES.put(value,f.lease);return null;
    }
    public static void modifier(LivingEntity a,net.minecraft.core.Holder<Attribute> attr,ResourceLocation id,double amount,Runnable stock){
        var f=at(a);if(f==null){stock.run();return;}
        var l=f.lease;
        boolean speed=attr==Attributes.MOVEMENT_SPEED&&SPEED.equals(id),attack=attr==Attributes.ATTACK_SPEED&&ATTACK.equals(id);
        if(l==null||l.foreign||!f.admitted||!current(f)||amount!=BONUS||!(speed||attack)||mod(f.actor,speed)!=null)
            throw new Declined();
        stock.run();if(speed)l.speed=mod(f.actor,true);else l.attack=mod(f.actor,false);
    }
    private static boolean authorized(Lease l){
        var a=l.actor.get();var t=l.foe.get();var i=l.skill.get();
        return l.armed&&!l.revoked&&!l.foreign&&a!=null&&a.level()==l.world&&l.world.getGameTime()<l.expiry
            &&live(a,t,i)&&l.speed==mod(a,true)&&l.attack==mod(a,false)
            &&ScopedTimeAccelerateAccess.aci$records().get(a.getUUID())==l.record;
    }
    private static void drop(Mob a,boolean move,AttributeModifier own){
        if(own!=null&&mod(a,move)==own)attr(a,move).removeModifier(own.id());
    }
    private static void expire(Lease l){
        if(l.record instanceof NativeAccel m)m.aci$left(0); // native tick does the exact record removal and expiry cue
    }
    private static void revoke(Lease l){
        l.revoked=true;
        var a=l.actor.get();
        if(a!=null){drop(a,true,l.speed);drop(a,false,l.attack);}
    }
    public static void nativeTick(Runnable stock){
        var prior=TICK.get();TICK.remove();
        try{stock.run();}finally{if(prior==null)TICK.remove();else TICK.set(prior);}
    }
    public static Object poll(Object rec,MinecraftServer server){
        TICK.remove();
        var l=LEASES.get(rec);
        if(l!=null&&l.world.getServer()==server){
            TICK.set(l);
            if(!authorized(l)){revoke(l);expire(l);}
        }
        return rec;
    }
    public static void nativeClear(LivingEntity actor,Runnable stock){
        var l=TICK.get();if(l==null||l.actor.get()!=actor){stock.run();return;}
        if(l.speed==mod((Mob)actor,true)&&l.attack==mod((Mob)actor,false))stock.run();
        revoke(l);LEASES.remove(l.record);
    }
    public static void hurry(LivingEntity a,int ticks,Runnable stock){
        var l=TICK.get();if(l==null||l.actor.get()!=a){stock.run();return;}
        if(!authorized(l)||ticks<1||ticks>1){revoke(l);expire(l);return;}
        stock.run();
    }
    public static void decrease(LivingEntity a,ManasSkillInstance i,int ticks,int index,Runnable stock){
        var l=TICK.get();if(l==null||l.actor.get()!=a){stock.run();return;}
        var book=SkillAPI.getSkillsFrom(a);
        if(authorized(l)&&book!=null&&i.getSkillId()!=null&&book.getSkill(i.getSkillId()).orElse(null)==i
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&ticks==1&&index>=0&&index<i.getModes())stock.run();
    }
    static void pre(EntityTickEvent.Pre e){
        if(!(e.getEntity() instanceof Mob a)||a.getClass()!=GoblinEntity.class||LEASES.isEmpty()||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread())return;
        for(var l:List.copyOf(LEASES.values()))if(l.actor.get()==a&&!authorized(l)){revoke(l);expire(l);}
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var f=IN.get();if(f!=null&&(e.getEntity()==f.actor&&e.getNewAboutToBeSetTarget()!=f.foe
            ||e.getEntity()==f.foe&&e.getNewAboutToBeSetTarget()!=f.actor))f.revoked=true;
        for(var l:List.copyOf(LEASES.values())){
            var a=l.actor.get();var t=l.foe.get();
            if(e.getEntity()==a&&e.getNewAboutToBeSetTarget()!=t||e.getEntity()==t&&e.getNewAboutToBeSetTarget()!=a){revoke(l);expire(l);}
        }
    }
    static void leave(EntityLeaveLevelEvent e){
        Entity actor=e.getEntity();var f=IN.get();if(f!=null&&(actor==f.actor||actor==f.foe))f.revoked=true;
        for(var l:List.copyOf(LEASES.values()))if(actor==l.actor.get()||actor==l.foe.get()){revoke(l);expire(l);}
    }
    static void stop(ServerStoppedEvent e){
        LEASES.entrySet().removeIf(q->{var l=q.getValue();if(l.world.getServer()!=e.getServer())return false;
            revoke(l);expire(l);return true;});
    }
}
