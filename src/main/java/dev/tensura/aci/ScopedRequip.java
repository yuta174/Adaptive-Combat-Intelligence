package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareRequipMagicConfig;
import dev.tensura.aci.mixin.ScopedRequipState;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.*;

public enum ScopedRequip implements AciApi.Adapter {
    INPUT;
    public static final String MISC="com.github.hvnbael.trnightmare.ability.magic.misc.";
    public static final String ARMORY=MISC+"requip.RequipArmory";
    private static final class Install {static final boolean PIN=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private enum Lane{
        WHEEL("heavens_wheel","HeavensWheelMagic",20,16000,20,17,235),
        STORM("blumenblatt","BlumenblattMagic",50,52500,60,17,110);
        final ResourceLocation id;final String clazz;final int cast,mp,cd,range,life;
        Lane(String name,String clazz,int cast,int mp,int cd,int range,int life){
            id=ResourceLocation.fromNamespaceAndPath("trnightmare",name);this.clazz=MISC+"requip."+clazz;
            this.cast=cast;this.mp=mp;this.cd=cd;this.range=range;this.life=life;
        }
    }
    public interface Carrier{
        LivingEntity aci$actor();ServerLevel aci$world();DamageSource aci$source();
    }
    private static final Map<Object,Lease> RECORDS=new WeakHashMap<>();
    private static final Map<DamageSource,Lease> SOURCES=new WeakHashMap<>();
    private static final ThreadLocal<Lease> CAST=new ThreadLocal<>(), HOLD=new ThreadLocal<>(), IMPACT=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final class Lease{
        final Mob a,t;final ManasSkillInstance i;final Lane lane;final int slot;final ServerLevel w;final long born;
        boolean attempted,paid,entered,inserted,armed,revoked,observed;
        int hits;
        Lease(Mob a,Mob t,ManasSkillInstance i,Lane lane,int slot){
            this.a=a;this.t=t;this.i=i;this.lane=lane;this.slot=slot;this.w=(ServerLevel)a.level();born=w.getGameTime();
        }
        boolean live(){long age=w.getGameTime()-born;return !revoked&&age>=0&&age<=lane.life&&ScopedRequip.live(a,t,i,lane);}
        boolean input(){
            var slots=TensuraStorages.getAbilityFrom(a);
            return live()&&slots!=null&&slots.isAbilityInActivePreset(slot,i.getSkill(),0);
        }
    }
    private static boolean enabled(){return Settings.enabled&&Install.PIN&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedRequip
            &&!Settings.legacyNativeAdapters&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();}
    private static Lane lane(ManasSkillInstance i){
        if(!enabled()||i==null||!(i.getSkill() instanceof Magic)||i.getModes()!=1)return null;
        for(var r:Lane.values())if(r.id.equals(i.getSkillId())&&r.clazz.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private static boolean loaded(ServerLevel w,Vec3 q,double r){
        if(q==null||!Double.isFinite(q.x+q.y+q.z))return false;
        var box=new AABB(q,q).inflate(r);return w.getWorldBorder().isWithinBounds(box)
            &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean config(Mob a,ManasSkillInstance i,Lane r){
        try{
            if(!(i.getSkill() instanceof Magic s)||s.getCastingTime(i,a)!=r.cast||s.getMagiculeCost(a,i,0)!=r.mp
                ||s.getAuraCost(a,i,0)!=0D)return false;
            var cfg=NightmareRequipMagicConfig.get();
            if(cfg==null||cfg.WeaponScaling==null||cfg.WeaponScaling.perAttackPoint!=.02||cfg.WeaponScaling.maxBonus!=2D)return false;
            if(r==Lane.WHEEL){
                var c=cfg.HeavensWheel;
                return c!=null&&c.swords==10&&c.durationSeconds==10&&c.fireIntervalTicks==10&&c.swordSpeed==1.5&&c.wheelRadius==1.6
                    &&c.range==20&&c.damage==54.38f&&c.cooldown==20;
            }
            var c=cfg.Blumenblatt;
            return c!=null&&c.aimRange==40&&c.blades==40&&c.durationTicks==80&&c.fallTicks==12&&c.radius==10&&c.damage==40f
                &&c.maxHitsPerTarget==8&&c.bladeHitRadius==1.75&&c.seekChance==.6&&c.dropHeight==14&&c.cooldown==60;
        }catch(RuntimeException|LinkageError disabled){return false;}
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane r){
        if(r==null||lane(i)!=r||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||t.level()!=w||(a.getTarget()!=t||((Mob)t).getTarget()!=a)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)||!NativeOwnership.confirmedUnowned(a)
            ||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||(!(t instanceof net.minecraft.world.entity.Mob)||SerpentLance.summoned((net.minecraft.world.entity.Mob)t))
            ||a.isBaby()||t.isBaby()||a.isNoAi()||((Mob)t).isNoAi()||a.isSleeping()||a.isPassenger()||a.isVehicle()||a.isUsingItem()
            ||a.isShiftKeyDown()||a.isInWaterOrBubble()||t.isInvulnerable()||!t.isPickable()||!t.onGround()||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)>r.range*r.range||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||!loaded(w,a.getEyePosition(),r==Lane.STORM?42:22)||!loaded(w,t.position(),r==Lane.STORM?14:5)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.isMastered(a)||!Double.isFinite(i.getMastery())||i.getMastery()<0
            ||!i.canInteractSkill(a)||!config(a,i,r))return false;
        var s=SkillAPI.getSkillsFrom(a);return s!=null&&s.getSkill(r.id).orElse(null)==i;
    }
    private static boolean vacant(Mob a){
        if(ScopedRequipState.aci$wheels().containsKey(a.getUUID()))return false;
        for(var p:ScopedRequipState.aci$storms())if(!(p instanceof Carrier c)||c.aci$actor()==a)return false;
        for(var x:SOURCES.values())if(x.a==a&&x.armed&&x.live())return false;
        return true;
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane r){
        var x=TensuraStorages.getExistenceFrom(a);if(x==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double cap=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(cap)&&cap>0&&Double.isFinite(x.getAura())&&Double.isFinite(x.getMagicule())
            &&x.getMagicule()>=r.mp+Math.max(1D,cap*.1)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean ray(Mob a,LivingEntity t,Lane r){
        return ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,r==Lane.STORM?40D:20D,1D,true,true,true)==t;
    }
    static ScopedRequip adapter(ManasSkillInstance i){return lane(i)==null?null:INPUT;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=lane(i);var t=a.getTarget();return live(a,t,i,r)&&budget(a,i,r)&&vacant(a);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var r=lane(i);if(a.getTarget()!=t||!candidate(a,i)||r==null)return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return ray(a,t,r);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double priority(){return 64;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){var r=lane(i);return r==null?-1:r.cast;}
    public double range(Mob a,ManasSkillInstance i){var r=lane(i);return r==null?0:r.range;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int slot,int tick,BooleanSupplier nativeHold){
        var r=lane(i);if(r==null||tick<0||tick>=r.cast||HOLD.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var x=new Lease(a,foe,i,r,slot);if(!x.input())return false;
        HOLD.set(x);
        try{return nativeHold.getAsBoolean();}catch(Declined denied){return false;}finally{HOLD.remove();}
    }
    public static boolean intercept(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var x=HOLD.get();if(x==null||x.a!=a)return original.getAsBoolean();
        if(x.i!=i||mode!=0||!x.input()||!vacant(x.a))throw new Declined(); // Never consume a foreign wheel on hold tick zero.
        return original.getAsBoolean();
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int slot,Runnable nativeRelease){
        var r=lane(i);if(r==null||CAST.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var x=new Lease(a,foe,i,r,slot); if(!x.input())return false;
        CAST.set(x);
        try{nativeRelease.run();x.armed=x.paid&&x.entered&&x.inserted&&x.live()&&i.getCoolDown(0)==r.cd;return x.armed;}
        catch(Declined denied){return false;}finally{CAST.remove();if(!x.armed)x.revoked=true;}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var x=CAST.get();if(x==null||x.a!=a)return original.getAsBoolean();
        if(x.attempted||x.i!=i||mode!=0||!x.input()||!budget(x.a,i,x.lane)||!vacant(x.a)||!ray(x.a,x.t,x.lane))return true;
        x.attempted=true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        if(original.getAsBoolean())return true;
        x.paid=TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-x.lane.mp)<1e-6&&ap==ep.getAura();
        return !x.paid;
    }
    public static void enter(ServerLevel w,LivingEntity a,ManasSkillInstance i,int mode,Runnable original){
        var x=CAST.get();if(x==null||x.a!=a){original.run();return;}
        if(x.w!=w||x.i!=i||mode!=0||!x.paid||x.entered||!x.input()||!vacant(x.a)||!ray(x.a,x.t,x.lane))throw new Declined();
        x.entered=true;original.run();
        if(!x.inserted)throw new Declined();
    }
    private static boolean shape(Lease x,DamageSource d){
        return d!=null&&d.is(TensuraDamageTypes.MAGIC_GENERIC)&&d.getEntity()==x.a
            &&d instanceof TensuraDamageSource own&&own.tensura$getAbilityInstance()==x.i&&own.tensura$getAbilityMode()==0;
    }
    private static Lease admission(ServerLevel w,LivingEntity a,DamageSource d,Object record,Lane lane){
        var x=CAST.get();if(x==null||x.a!=a)return null;
        if(x.lane!=lane||x.w!=w||!x.paid||!x.entered||x.inserted||!x.input()||!vacant(x.a)||!shape(x,d)||SOURCES.containsKey(d)
          ||!(record instanceof Carrier c)||c.aci$actor()!=a||c.aci$world()!=w||c.aci$source()!=d)throw new Declined();
        return x;
    }
    public static Object wheel(ServerLevel w,LivingEntity a,DamageSource d,Map<?,?> map,Object key,Object value,Supplier<Object> original){
        var x=admission(w,a,d,value,Lane.WHEEL);if(x==null)return original.get();
        if(map!=(Object)ScopedRequipState.aci$wheels()||!a.getUUID().equals(key)||map.containsKey(key))throw new Declined();
        Object before=original.get();
        if(before!=null||map.get(key)!=value)throw new Declined();
        SOURCES.put(d,x);RECORDS.put(value,x);x.inserted=true;return before;
    }
    public static boolean storm(ServerLevel w,LivingEntity a,DamageSource d,Vec3 center,List<?> list,Object value,BooleanSupplier original){
        var x=admission(w,a,d,value,Lane.STORM);if(x==null)return original.getAsBoolean();
        if(list!=(Object)ScopedRequipState.aci$storms()||!loaded(w,center,13)||Math.abs(center.y-x.t.getY())>1
          ||Math.abs(center.x-x.t.getX())>.1||Math.abs(center.z-x.t.getZ())>.1)throw new Declined();
        if(!original.getAsBoolean()||!list.contains(value))throw new Declined();
        SOURCES.put(d,x);RECORDS.put(value,x);x.inserted=true;return true;
    }
    public static LivingEntity wheelTarget(ServerLevel w,LivingEntity a,LivingEntity nativeTarget){
        var x=RECORDS.get(ScopedRequipState.aci$wheels().get(a.getUUID()));
        return x==null?nativeTarget:x.w==w&&x.a==a&&x.armed&&x.live()&&nativeTarget==x.t?nativeTarget:null;
    }
    public static boolean wheelFire(Object owner,LivingEntity t){
        var x=RECORDS.get(owner);
        return x==null||x.armed&&x.live()&&t==x.t&&ScopedRequipState.aci$wheels().get(x.a.getUUID())==owner;
    }
    public static boolean stockVolley(LivingEntity a){return !RECORDS.containsKey(ScopedRequipState.aci$wheels().get(a.getUUID()));}
    public static void stormStep(Object owner,Runnable original){
        var x=RECORDS.get(owner);if(x==null){original.run();return;}
        if(!x.armed||!x.live()||!ScopedRequipState.aci$storms().contains(owner)||IMPACT.get()!=null)return;
        IMPACT.set(x);try{original.run();}finally{IMPACT.remove();}
    }
    public static <T extends Entity> Predicate<? super T> filter(ServerLevel w,AABB box,Predicate<? super T> original){
        var x=IMPACT.get();if(x==null)return original;
        return p->w==x.w&&x.live()&&p==x.t&&box.intersects(p.getBoundingBox())&&original.test(p);
    }
    public static boolean damage(LivingEntity t,DamageSource d,float amount,BooleanSupplier original){
        var x=SOURCES.get(d);if(x==null)return original.getAsBoolean();
        if(x.lane==Lane.STORM&&IMPACT.get()!=x||!x.armed||!x.live()||x.t!=t||!shape(x,d)
           ||!Float.isFinite(amount)||amount<=0||amount>170||x.hits>=(x.lane==Lane.WHEEL?10:8))return false;
        x.hits++;
        var before=t.getHealth();var absorption=t.getAbsorptionAmount();var ep=TensuraStorages.getExistenceFrom(t);
        double spirit=ep==null?0:ep.getSpiritualHealth();
        boolean accepted=original.getAsBoolean();

        if(!x.observed&&(t.getHealth()<before||t.getAbsorptionAmount()<absorption||ep!=null&&ep.getSpiritualHealth()<spirit||!t.isAlive())){
            x.observed=true;Combat.requipOutcome(x.a,t,x.i);
        }
        return accepted;
    }
    private static void revoke(Entity a,Predicate<Lease> test){
        if(!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var x:SOURCES.values())if(x.w==w&&test.test(x))x.revoked=true;
        var x=CAST.get();if(x!=null&&x.w==w&&test.test(x))x.revoked=true;
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var a=e.getEntity();var t=e.getNewAboutToBeSetTarget();revoke(a,x->a==x.a&&t!=x.t||a==x.t&&t!=x.a);
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var who=e.getEntity();revoke(who,x->who==x.a||who==x.t);
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        for(var x:SOURCES.values())if(x.w.getServer()==e.getServer())x.revoked=true;
    }
}
