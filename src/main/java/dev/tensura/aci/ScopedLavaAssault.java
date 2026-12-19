package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.fire.lava.LavaMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareLavaMagicConfig;
import dev.tensura.aci.mixin.ScopedLavaAssaultQueues;
import dev.tensura.aci.mixin.GrimoireLavaState;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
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
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.*;

public enum ScopedLavaAssault implements AciApi.Adapter {
    FIST("magma_fist","MagmaFistMagic",10,1000D,4,22,23,1.3F),
    VOLCANO("meteor_volcano","MeteorVolcanoMagic",50,52500D,60,18,94,3.6F),
    ERUPTION("great_eruption","GreatEruptionMagic",60,77000D,90,16,174,4F);
    public static final String L="com.github.hvnbael.trnightmare.ability.magic.fire.lava.";
    final ResourceLocation id; final String cls; final int ticks,cd,life; final double fee,reach; final float size;
    ScopedLavaAssault(String path,String cls,int ticks,double fee,int cd,double reach,int life,float size){
        this.id=ResourceLocation.parse("trnightmare:"+path);this.cls=L+cls;this.ticks=ticks;this.fee=fee;this.cd=cd;this.reach=reach;this.life=life;this.size=size;
    }
    private static final class Exact{
        static final boolean PACK=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)
            &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    public interface Body {
        Frame aci$hazard();
        void aci$hazard(Frame owner);
        ServerLevel aci$world();
        LavaMagic.Striker aci$striker();
        Vec3 aci$point();
    }
    public interface FistBody extends Body {
        Vec3 aci$direction();
        double aci$speed();
        double aci$range();
        double aci$traveled();
    }
    public interface VolcanoBody extends Body {
        Vec3 aci$vent();
        int aci$fall();
        double aci$radius();
        long[] aci$times();
        Vec3[] aci$impacts();
    }
    public interface EruptionBody extends Body {long aci$at();}
    public interface PoolBody extends Body {long aci$start();long aci$until();double aci$radius();}
    private static final ThreadLocal<Frame> ERUPTING=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final ThreadLocal<Frame> RELEASE=new ThreadLocal<>(),WRITE=new ThreadLocal<>(),IMPACT=new ThreadLocal<>();
    private static final ThreadLocal<Mark> SPLIT=new ThreadLocal<>();
    private record Mark(Frame frame,DamageSource first,DamageSource second){}
    private static final Map<Mob,Frame> PENDING=new IdentityHashMap<>();
    private static final Set<Frame> FIRES=Collections.newSetFromMap(new IdentityHashMap<>());
    public static final class Frame{
        final ScopedLavaAssault lane;final Mob a,t;final ServerLevel w;final int slot;final long born;final ManasSkillInstance i;
        Body body;PoolBody pool;Vec3 originalPoint;boolean entered,attempted,paid,committed,revoked,erupted;
        boolean eruptionHit;int poolHits;long slowEnd,up=Long.MIN_VALUE;
        long lastHit=Long.MIN_VALUE,fireEnd;int strikes;float lastRaw;
        Frame(ScopedLavaAssault lane,Mob a,Mob t,ManasSkillInstance i,int slot){
            this.lane=lane;this.a=a;this.t=t;this.i=i;this.slot=slot;w=(ServerLevel)a.level();born=w.getGameTime();
        }
        boolean authority(){return !revoked&&same(lane,a,t,i,w);}
        boolean arm(){var s=TensuraStorages.getAbilityFrom(a);return authority()&&s!=null&&s.isAbilityInActivePreset(slot,i.getSkill(),0);}
        boolean active(){
            return authority()&&committed&&body!=null&&body.aci$hazard()==this&&PENDING.get(a)==this
                &&w.getGameTime()>=born&&w.getGameTime()-born<=lane.life;
        }
        boolean retains(){return authority()&&committed&&w.getGameTime()<=fireEnd;}
        boolean slowRetains(){return authority()&&committed&&w.getGameTime()<=slowEnd;}
    }
    public static ScopedLavaAssault adapter(ManasSkillInstance i){
        if(i==null||i.getModes()!=1||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic
             ||!Settings.scopedLavaAssault||Settings.legacyNativeAdapters||!Exact.PACK)return null;
        return identity(i);
    }
    static ScopedLavaAssault identity(ManasSkillInstance i){
        if(i==null)return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&r.cls.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private static boolean cfg(ScopedLavaAssault r){
        var root=NightmareLavaMagicConfig.get();
        if(root==null||root.General==null||root.General.elementShare!=.3F)return false;
        if(r==FIST){
            var c=root.MagmaFist;
            return c!=null&&c.castTicks==10&&c.magiculeCost==1000D&&c.cooldown==4&&c.speed==1.6D&&c.range==32D
                &&c.hitRadius==.8D&&c.damage==81F&&c.burnSeconds==4F&&c.splashRadius==2.5D&&c.splashDamage==33.75F&&c.knockback==.8D;
        }
        if(r==ERUPTION){
            var c=root.GreatEruption;var pool=root.LavaPool;
            return c!=null&&pool!=null&&c.castTicks==60&&c.magiculeCost==77000D&&c.cooldown==90&&c.aimRange==32D
                &&c.warningTicks==12&&c.radius==6D&&c.pillarHeight==14D&&c.damage==400F&&c.knockUp==1.2D
                &&c.burnSeconds==6F&&c.poolRadius==8D&&c.poolDurationTicks==160
                &&pool.damagePerSecond==29F&&pool.burnSeconds==3F&&pool.slownessAmplifier==1;
        }
        var c=root.MeteorVolcano;
        return c!=null&&c.castTicks==50&&c.magiculeCost==52500D&&c.cooldown==60&&c.aimRange==32D&&c.radius==12D
             &&c.fistCount==24&&c.riseTicks==20&&c.rainTicks==60&&c.fallTicks==12&&c.damage==64F&&c.impactRadius==2.5D
             &&c.maxHitsPerTarget==6&&c.burnSeconds==3F&&c.seekShare==.4D;
    }
    private static boolean same(ScopedLavaAssault r,Mob a,Mob t,ManasSkillInstance i,ServerLevel w){
        if(r==null||adapter(i)!=r||!cfg(r)||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!w.getServer().isSameThread()||a.level()!=w||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||t.fireImmune()||a.getTarget()!=t||t.getTarget()!=a||!a.hasLineOfSight(t)||!a.canAttack(t)||!t.canAttack(a)
            ||a.distanceToSqr(t)<9||a.distanceToSqr(t)>r.reach*r.reach||a.isPassenger()||a.isVehicle()||t.isPassenger()||t.isVehicle()
            ||a.isInLiquid()||t.isInLiquid()||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||SerpentLance.summoned(a)||SerpentLance.summoned(t)
            ||w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)||i.isTemporarySkill()||i.shouldRemove()||i.isSubInstance()
            ||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)||!(i.getSkill() instanceof Magic m)
            ||m.getCastingTime(i,a)!=r.ticks||m.getMagiculeCost(a,i,0)!=r.fee||m.getAuraCost(a,i,0)!=0D)return false;
        var s=SkillAPI.getSkillsFrom(a);
        return s!=null&&s.getSkill(r.id).orElse(null)==i&&loaded(w,new AABB(a.position(),t.position()).inflate(r==FIST?3:16,5,r==FIST?3:16));
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean budget(ScopedLavaAssault r,Mob a,ManasSkillInstance i){
        var ep=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return ep!=null&&Double.isFinite(max)&&max>0D&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=r.fee+Math.max(1D,max*.10D)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static List<?> group(ScopedLavaAssault r){
        return switch(r){case FIST->ScopedLavaAssaultQueues.aci$fists();case VOLCANO->ScopedLavaAssaultQueues.aci$volcanoes();case ERUPTION->ScopedLavaAssaultQueues.aci$eruptions();};
    }
    private static boolean vacant(Mob a,Mob t){
        if(PENDING.containsKey(a)||PENDING.size()>=24||FIRES.size()>=64||!ScopedFlameBurn.permitsCounter(a,t))return false;
        for(var r:values())for(var item:group(r)){
            if(!(item instanceof Body b)||b.aci$striker().caster()==a||b.aci$hazard()!=null&&b.aci$hazard().t==t)return false;
        }
        for(var item:GrimoireLavaState.aci$pools()){
            if(!(item instanceof PoolBody b)||b.aci$striker().caster()==a||b.aci$hazard()!=null&&b.aci$hazard().t==t)return false;
        }
        return true;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){return ready(a,a.getTarget(),i);}
    static boolean ready(Mob a,LivingEntity target,ManasSkillInstance i){
        var r=adapter(i);
        return r!=null&&target instanceof Mob t&&a.level() instanceof ServerLevel w&&same(r,a,t,i,w)
            &&vacant(a,t)&&budget(r,a,i);
    }
    private static Vec3 muzzle(Mob a,Vec3 dir){return a.getEyePosition().add(dir.scale(1.3)).add(0D,-.35D,0D);}
    private static Vec3 aimPoint(Mob a,Mob t,ServerLevel w){
        if(ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,32,1.5,true,true,true)!=t)return null;
        var at=LavaMagic.aimPoint(w,a,32);
        return at!=null&&Math.abs(at.x-t.getX())<.001D&&Math.abs(at.z-t.getZ())<.001D&&Math.abs(at.y-t.getY())<1.1D
            &&loaded(w,new AABB(at,at).inflate(16,9,16))?at:null;
    }
    private static boolean nativeAim(ScopedLavaAssault r,Mob a,Mob t,ServerLevel w){
        var eye=a.getEyePosition();var end=eye.add(a.getLookAngle().scale(32D));
        if(!loaded(w,new AABB(eye,end).inflate(3D)))return false;
        if(r!=FIST)return aimPoint(a,t,w)!=null;
        var dir=a.getLookAngle().normalize();var start=muzzle(a,dir);
        return t.getBoundingBox().inflate(.78D).clip(start,start.add(dir.scale(32D))).isPresent();
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!ready(a,t,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return nativeAim(adapter(i),a,(Mob)t,(ServerLevel)a.level());
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return ticks;}
    @Override public double range(Mob a,ManasSkillInstance i){return reach;}
    @Override public double priority(){return 83;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return adapter(i)==this&&ready(a,t,i);}
    static boolean release(ScopedLavaAssault r,Mob a,LivingEntity t,ManasSkillInstance i,int slot,Runnable nativeRelease){
        if(RELEASE.get()!=null||adapter(i)!=r||!aim(a,t,i)||!ScopedAcidChant.ready(a,t,i,slot))return false;
        var x=new Frame(r,a,(Mob)t,i,slot);RELEASE.set(x);
        try{
            nativeRelease.run();
            x.committed=x.entered&&x.paid&&x.body!=null&&x.arm()&&i.getCoolDown(0)==r.cd;
            if(x.committed)PENDING.put(a,x);
            return x.committed;
        }catch(Declined ignored){return false;}
        finally{if(!x.committed)x.revoked=true;RELEASE.remove();}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativeFee){
        var x=RELEASE.get();if(x==null||x.a!=a)return nativeFee.getAsBoolean();
        if(x.i!=i||mode!=0||x.attempted||!x.arm()||!budget(x.lane,x.a,i)||!vacant(x.a,x.t)||!nativeAim(x.lane,x.a,x.t,x.w))return true;
        x.attempted=true;
        var e=TensuraStorages.getExistenceFrom(a);double mp=e.getMagicule(),ap=e.getAura();
        x.paid=!nativeFee.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==e&&Math.abs(mp-e.getMagicule()-x.lane.fee)<1e-5
            &&ap==e.getAura()&&x.arm();
        return !x.paid;
    }
    public static void cast(ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode,Runnable nativeCast){
        var x=RELEASE.get();if(x==null||x.a!=a){nativeCast.run();return;}
        if(!x.paid||x.entered||x.i!=i||mode!=0||x.w!=w||!x.arm()||!vacant(x.a,x.t)||!nativeAim(x.lane,x.a,x.t,w))throw new Declined();
        if(x.lane!=FIST&&(x.originalPoint=aimPoint(x.a,x.t,w))==null)throw new Declined();
        x.entered=true;nativeCast.run();if(x.body==null)throw new Declined();
    }
    private static boolean exact(Frame x,LavaMagic.Striker s){
        return s!=null&&s.caster()==x.a&&s.magic()==x.i.getSkill()&&s.instance()==x.i&&s.mode()==0&&s.scale()==1F;
    }
    public static boolean insert(ScopedLavaAssault lane,Object body,ServerLevel w,LavaMagic.Striker striker,BooleanSupplier stock){
        var x=RELEASE.get();
        if(x==null||x.a!=striker.caster()){
            boolean inserted=stock.getAsBoolean();
            if(inserted&&striker.caster() instanceof Mob a){var old=PENDING.get(a);if(old!=null)old.revoked=true;}
            return inserted;
        }
        if(!x.entered||!x.paid||x.body!=null||x.w!=w||!x.arm()||!vacant(x.a,x.t)||!exact(x,striker)
            ||!(body instanceof Body b)||b.aci$hazard()!=null||b.aci$world()!=w||b.aci$striker()!=striker
            ||lane!=x.lane)throw new Declined();
        if(lane==FIST){
            var direction=x.a.getLookAngle().normalize();
            if(!(b instanceof FistBody q)||q.aci$direction().distanceToSqr(direction)>.000001
                 ||q.aci$point().distanceToSqr(muzzle(x.a,direction))>.000001||q.aci$range()!=32D||q.aci$speed()!=1.6D
                 ||q.aci$traveled()!=0D)throw new Declined();
        }else if(lane==ERUPTION){
            if(!(b instanceof EruptionBody q)||q.aci$at()!=x.born+12||!q.aci$point().equals(x.originalPoint)
                ||!loaded(w,new AABB(x.originalPoint,x.originalPoint).inflate(9,16,9)))throw new Declined();
        }else{
            if(!(b instanceof VolcanoBody q)||!q.aci$point().equals(x.originalPoint)
                 ||!q.aci$vent().equals(x.a.position()))throw new Declined();
            if(q.aci$fall()!=12||q.aci$radius()!=12D||q.aci$times().length!=24||q.aci$impacts().length!=24)throw new Declined();
            for(int j=0;j<q.aci$times().length;j++)if(q.aci$times()[j]!=x.born+32+Math.round(60D*j/23D))throw new Declined();
        }
        b.aci$hazard(x);x.body=b;
        if(!stock.getAsBoolean())throw new Declined();
        return true;
    }
    public static Frame frame(Object record){return record instanceof Body b?b.aci$hazard():null;}
    public static boolean valid(Frame x){
        if(x==null)return true;
        if(!x.active()||!exact(x,x.body.aci$striker())||x.body.aci$world()!=x.w)return false;
        var p=x.body.aci$point();
        if(x.body instanceof FistBody b)return b.aci$traveled()<=32D&&loaded(x.w,new AABB(p,p.add(b.aci$direction().scale(2D))).inflate(3));
        return p.equals(x.originalPoint)&&loaded(x.w,new AABB(p,p).inflate(16,x.lane==ERUPTION?16:9,16));
    }
    public static void impact(Object record,LivingEntity victim,Runnable original){
        var x=frame(record);
        if(x==null){var old=IMPACT.get();IMPACT.remove();try{original.run();}finally{if(old!=null)IMPACT.set(old);}return;}
        if(IMPACT.get()!=null||!valid(x)||victim!=null&&victim!=x.t)return;
        IMPACT.set(x);try{original.run();}finally{IMPACT.remove();}
    }
    public static Frame impactFrame(){return IMPACT.get();}
    public static Frame eruptionFrame(){return ERUPTING.get();}
    public static void erupt(Object record,Runnable original){
        var x=frame(record);var outer=ERUPTING.get();
        if(x==null){
            ERUPTING.remove();try{original.run();}finally{if(outer!=null)ERUPTING.set(outer);}
            return;
        }
        if(outer!=null||x.lane!=ERUPTION||x.body!=record||!(x.body instanceof EruptionBody b)
            ||x.w.getGameTime()!=b.aci$at()||!valid(x)||x.erupted)return;
        x.erupted=true;ERUPTING.set(x);
        try{original.run();}catch(Declined ignored){}finally{ERUPTING.remove();}
    }
    public static boolean insertPool(Object raw,ServerLevel w,LavaMagic.Striker s,Vec3 center,double radius,int life,BooleanSupplier stock){
        var x=ERUPTING.get();
        if(x==null||x.a!=s.caster()){
            boolean inserted=stock.getAsBoolean();
            if(inserted&&s.caster() instanceof Mob a){
                var prior=PENDING.get(a);if(prior!=null&&prior.lane==ERUPTION)prior.revoked=true;
            }
            return inserted;
        }
        if(x.lane!=ERUPTION||!x.erupted||!valid(x)||x.pool!=null||x.w!=w||x.body.aci$striker()!=s||!exact(x,s)
            ||radius!=8D||life!=160||!center.equals(x.originalPoint)||!(raw instanceof PoolBody b)
            ||b.aci$hazard()!=null||b.aci$world()!=w||b.aci$striker()!=s||!b.aci$point().equals(center)
            ||b.aci$radius()!=radius||b.aci$start()!=w.getGameTime()||b.aci$until()!=b.aci$start()+160
            ||!loaded(w,new AABB(center,center).inflate(9D)))throw new Declined();
        b.aci$hazard(x);x.pool=b;
        if(!stock.getAsBoolean()){x.revoked=true;throw new Declined();}
        return true;
    }
    public static Frame poolFrame(Object raw){
        var x=frame(raw);return x!=null&&x.pool==raw?x:null;
    }
    private static boolean poolValid(Frame x){
        return x.pool!=null&&x.pool.aci$hazard()==x&&x.pool.aci$world()==x.w&&x.pool.aci$striker()==x.body.aci$striker()
            &&x.w.getGameTime()>=x.pool.aci$start()&&x.w.getGameTime()<x.pool.aci$until()&&valid(x);
    }
    public static <T extends Entity> List<T> poolTargets(Object raw,Supplier<List<T>> stock){
        var x=poolFrame(raw);return x==null?stock.get():!poolValid(x)?List.of():targets(x,stock);
    }
    public static boolean poolSlow(Frame x,LivingEntity t,MobEffectInstance slow,Entity caster,BooleanSupplier stock){
        if(x==null)return stock.getAsBoolean();
        if(t!=x.t||caster!=x.a||!poolValid(x)||!slow.is(MobEffects.MOVEMENT_SLOWDOWN)
            ||(x.w.getGameTime()-x.pool.aci$start())%10!=0)return false;
        long prior=x.slowEnd;x.slowEnd=x.w.getGameTime()+31;
        boolean done=ScopedNightmareHybridStatus.plainRefresh(x,t,slow,30,1,x::slowRetains,stock);
        if(done)FIRES.add(x);else x.slowEnd=prior;return done;
    }
    public static boolean lift(Frame x,LivingEntity t,double dx,double dy,double dz){
        if(x==null)return true;
        var v=new Vec3(dx,dy,dz);long now=x.w.getGameTime();
        if(x.lane!=ERUPTION||x.up==now||t!=x.t||!x.eruptionHit||x.lastHit!=now||!valid(x)
            ||!Double.isFinite(v.lengthSqr())||v.horizontalDistanceSqr()>.75D||v.y<0D||v.y>1.2D
            ||t.getType().is(io.github.manasmods.tensura.data.TensuraEntityTags.NO_FORCED_MOVE)
            ||!loaded(x.w,t.getBoundingBox().expandTowards(v.scale(1.75D)).inflate(.1D,0,.1D))
            ||!x.w.noCollision(t,t.getBoundingBox().move(v)))return false;
        x.up=now;return true;
    }
    public static boolean lifted(Frame x,LivingEntity t,boolean value){
        return x==null||value&&x.t==t&&x.up==x.w.getGameTime()&&valid(x);
    }
    public static <T extends Entity> List<T> targets(Frame x,Supplier<List<T>> nativeList){
        return x==null?nativeList.get():!valid(x)?List.of():nativeList.get().stream().filter(t->t==x.t).toList();
    }
    public static Vec3 impactPoint(Object record,Vec3 actual){
        var x=frame(record);if(x==null)return actual;
        if(actual==null||!valid(x)||Math.hypot(actual.x-x.originalPoint.x,actual.z-x.originalPoint.z)>12.2D
            ||!loaded(x.w,new AABB(actual,actual).inflate(3D))) {x.revoked=true;return x.originalPoint;}
        return actual;
    }
    public static boolean strike(Frame x,LavaMagic.Striker striker,LivingEntity t,float amount,BooleanSupplier nativeHit){
        if(x==null)return nativeHit.getAsBoolean();
        long now=x.w.getGameTime();
        if(WRITE.get()!=null||!valid(x)||t!=x.t||x.body.aci$striker()!=striker||!exact(x,striker))return false;
        if(x.lane==ERUPTION){
            if(ERUPTING.get()==x){
                if(x.eruptionHit||amount!=400F)return false;
                x.eruptionHit=true;
            }else{
                if(!poolValid(x)||x.poolHits>=8||x.lastHit==now||amount!=29F||(now-x.pool.aci$start())%20!=0)return false;
                x.poolHits++;
            }
        }else if(x.lastHit==now&&x.lane==FIST||x.strikes>=(x.lane==FIST?1:6)
            ||!(x.lane==FIST?amount==81F||amount==33.75F:amount==64F))return false;
        x.lastHit=now;x.lastRaw=amount;x.strikes++;WRITE.set(x);
        try{return nativeHit.getAsBoolean();}finally{WRITE.remove();}
    }
    private static boolean sources(Frame x,DamageSource d){
        return d!=null&&d.getEntity()==x.a&&d instanceof TensuraDamageSource ts
            &&ts.tensura$getAbilityInstance()==x.i&&ts.tensura$getAbilityMode()==0;
    }
    public static boolean split(Entity t,DamageSource a,DamageSource b,BooleanSupplier nativeHit){
        var x=WRITE.get();
        if(x==null||t!=x.t||SPLIT.get()!=null)return nativeHit.getAsBoolean();
        if(!valid(x)||!sources(x,a)||!sources(x,b))return false;
        var old=SPLIT.get();SPLIT.set(new Mark(x,a,b));
        try{return nativeHit.getAsBoolean();}finally{if(old==null)SPLIT.remove();else SPLIT.set(old);}
    }
    public static boolean splitWrite(Entity t,DamageSource a,DamageSource b){
        var s=SPLIT.get();return s==null||s.frame.t!=t||s.first!=a||s.second!=b||valid(s.frame);
    }
    public static void ignite(Frame x,LivingEntity t,float seconds,Runnable stock){
        if(x==null){stock.run();return;}
        if(!valid(x)||t!=x.t||x.lastHit!=x.w.getGameTime()||seconds!=(x.lane==FIST?(x.lastRaw==81F?4F:2F):x.lane==ERUPTION&&ERUPTING.get()==x?6F:3F))return;
        int ticks=(int)(seconds*20F);x.fireEnd=Math.max(x.fireEnd,x.w.getGameTime()+ticks);
        ScopedFlameBurn.nativeIgnition(x,t,ticks,x::retains,stock);
        FIRES.add(x);
    }
    public static boolean push(Frame x,LivingEntity t,Vec3 dir,double strength,double lift){
        if(x==null)return true;
        return x.lane==FIST&&t==x.t&&x.lastHit==x.w.getGameTime()&&valid(x)&&dir.lengthSqr()<1.01D
             &&strength==.8D&&lift==.25D&&loaded(x.w,t.getBoundingBox().expandTowards(dir.scale(2D)).inflate(.5D))
             &&x.w.noCollision(t,t.getBoundingBox().move(dir.scale(strength)));
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(!e.isCanceled())invalidate(e.getEntity(),e.getNewAboutToBeSetTarget(),false);
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){invalidate(e.getEntity(),null,true);}
    private static void invalidate(Entity who,Entity next,boolean leave){
        if(!(who.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var active=RELEASE.get();
        if(active!=null&&active.w==w&&(active.a==who&&(leave||next!=active.t)||active.t==who&&(leave||next!=active.a)))active.revoked=true;
        for(var x:PENDING.values())if(x.w==w&&(x.a==who&&(leave||next!=x.t)||x.t==who&&(leave||next!=x.a)))x.revoked=true;
        for(var x:FIRES)if(x.w==w&&(x.a==who&&(leave||next!=x.t)||x.t==who&&(leave||next!=x.a)))x.revoked=true;
    }
    public static void prune(net.minecraft.server.MinecraftServer server,ScopedLavaAssault lane){
        group(lane).removeIf(b->{
            var x=frame(b);return x!=null&&x.w.getServer()==server&&!valid(x);
        });
    }
    public static void prunePools(net.minecraft.server.MinecraftServer server){
        GrimoireLavaState.aci$pools().removeIf(raw->{var x=poolFrame(raw);return x!=null&&x.w.getServer()==server&&!poolValid(x);});
    }
    static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        var s=e.getServer();
        for(var x:List.copyOf(PENDING.values()))if(x.w.getServer()==s){
            if(!x.authority())x.revoked=true;
            if(x.revoked||(!group(x.lane).contains(x.body)&&(x.pool==null||!GrimoireLavaState.aci$pools().contains(x.pool)))
                ||x.w.getGameTime()>x.born+x.lane.life)PENDING.remove(x.a,x);
        }
        for(var x:List.copyOf(FIRES))if(x.w.getServer()==s&&!x.retains()&&!x.slowRetains()&&FIRES.remove(x)){
            ScopedFlameBurn.revokeByBody(x);ScopedNightmareHybridStatus.revoke(x);
        }
    }
    static void stop(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        var server=e.getServer();
        for(var x:List.copyOf(PENDING.values()))if(x.w.getServer()==server){x.revoked=true;PENDING.remove(x.a,x);}
        for(var x:List.copyOf(FIRES))if(x.w.getServer()==server){x.revoked=true;FIRES.remove(x);ScopedNightmareHybridStatus.dropIf(o->o==x);}
        if(Exact.PACK){for(var r:values())prune(server,r);prunePools(server);}
    }
}
