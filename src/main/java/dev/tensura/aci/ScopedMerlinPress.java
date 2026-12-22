package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire;
import com.github.hvnbael.trnightmare.ability.magic.merlin.*;
import com.github.hvnbael.trnightmare.ability.skill.ultimate.MerlinSkill;
import com.github.hvnbael.trnightmare.config.ability.magic.MerlinMagicConfig;
import com.github.hvnbael.trnightmare.entity.merlin.MerlinProjectionEntity;
import dev.tensura.aci.mixin.ScopedMerlinQueue;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Native Merlin-owned direct press and its bounded native records. Source draft: not yet built or runtime-tested. */
public enum ScopedMerlinPress implements AciApi.Adapter {
    STINGER("shock_stinger","ShockStingerMagic",12000,6,32,0),
    RANDOM("random_ball","RandomBallMagic",15000,5,48,8),
    FAKE("fake_ball","FakeBallMagic",18000,8,56,1),
    STORM("merlin_fire_storm","FireStormMagic",25000,18,40,0);
    public static final String P="com.github.hvnbael.trnightmare.ability.magic.merlin.";
    private static final ResourceLocation MERLIN=ResourceLocation.parse("trnightmare:merlin");
    private final ResourceLocation id;private final String type;private final double cost,ray;
    private final int cooldown,count;
    ScopedMerlinPress(String name,String type,double cost,int cool,double ray,int count){
        this.id=ResourceLocation.parse("trnightmare:"+name);this.type=type;this.cost=cost;cooldown=cool;this.ray=ray;this.count=count;
    }
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    public interface Storm {
        Frame aci$merlin();
        void aci$merlin(Frame frame);
        ServerLevel aci$level();
        UUID aci$caster();
        ManasSkillInstance aci$slot();
        Magic aci$magic();
        Vec3 aci$center();
        double aci$radius();
        double aci$height();
        long aci$start();
        long aci$until();
        float aci$damage();
    }
    public interface Ball {
        Frame aci$merlin();
        void aci$merlin(Frame frame);
        ServerLevel aci$level();
        UUID aci$caster();
        ManasSkillInstance aci$slot();
        Magic aci$magic();
        MerlinElement aci$element();
        boolean aci$fake();
        Vec3 aci$pos();
        Vec3 aci$vel();
        int aci$life();
        float aci$damage();
        float aci$size();
    }
    public static final class Frame{
        final ScopedMerlinPress rule;final Mob actor,foe;final ServerLevel world;final ManasSkillInstance skill,sponsor;final long time;
        final int key;final Set<Ball> balls=Collections.newSetFromMap(new IdentityHashMap<>());
        MerlinCast cast;Ball impact;Storm storm;
        long stormPulse=Long.MIN_VALUE;DamageSource first,second;boolean attempted,paid,body,accepted,damage,shock;
        Frame(ScopedMerlinPress r,Mob a,Mob t,ManasSkillInstance i,ManasSkillInstance m,int key){
            rule=r;actor=a;foe=t;skill=i;sponsor=m;this.key=key;world=(ServerLevel)a.level();time=world.getGameTime();
        }
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final ThreadLocal<Frame> CURRENT=new ThreadLocal<>();
    private static final Map<Mob,Frame> PENDING=new WeakHashMap<>();
    private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
    static ScopedMerlinPress adapter(ManasSkillInstance i){
        if(i==null||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic||Settings.legacyNativeAdapters
            ||!Settings.scopedMerlinPress||!Profile.MATCH||!StockCastOwnership.pinnedPair()||i.getModes()!=1)return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&i.getSkill().getClass().getName().equals(P+r.type))return r;
        return null;
    }
    private boolean config(){
        var c=MerlinMagicConfig.get();
        return switch(this){
            case STINGER -> c.shockMagiculeCost==12000&&c.shockRange==32&&c.shockChainRange==10&&c.shockTargets==5
                &&c.shockDamage==120&&c.shockStunTicks==30&&c.shockCooldown==6;
            case RANDOM -> c.randomMagiculeCost==15000&&c.randomCount==8&&c.randomSpeed==1.6&&c.randomSpreadDegrees==18
                &&c.randomRange==48&&c.randomDamage==60&&c.randomElementShare==.5f&&c.randomEffectTicks==60
                &&c.randomKnockback==1.2&&c.randomCooldown==5;
            case STORM -> c.stormMagiculeCost==25000&&c.stormCooldown==18&&c.stormRange==40&&c.stormRadius==4.5
                &&c.stormHeight==9&&c.stormDurationTicks==160&&c.stormPulseTicks==10&&c.stormDamage==40
                &&c.stormDamagePerMillionMagicules==20&&c.stormMaxDamage==200&&c.stormPull==.25&&c.stormBurnSeconds==5;
            case FAKE -> c.fakeMagiculeCost==18000&&c.fakeSpeed==1.8&&c.fakeRange==56&&c.fakeDamage==250
                &&c.fakeElementShare==.7f&&c.fakeRadius==2.5&&c.fakeEffectTicks==80&&c.fakeCasterSeesTruth
                &&c.fakeCooldown==8&&c.randomKnockback==1.2;
        };
    }
    private static boolean learned(ManasSkillInstance i){
        return i!=null&&i.getMastery()>=0&&!i.shouldRemove()&&!i.isSubInstance()&&!i.isTemporarySkill();
    }
    private static ManasSkillInstance sponsor(Mob a){
        var skills=SkillAPI.getSkillsFrom(a);
        var i=skills==null?null:skills.getSkill(MERLIN).orElse(null);
        return learned(i)&&i.getSkill() instanceof MerlinSkill&&MerlinMagicHelper.holdsMerlin(a)?i:null;
    }
    private static boolean live(ScopedMerlinPress r,Mob a,LivingEntity t,ManasSkillInstance i,ManasSkillInstance m){
        if(r==null||adapter(i)!=r||!r.config()||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w||w.getEntity(a.getUUID())!=a
            ||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||!a.isAlive()||!t.isAlive()
            ||a.isBaby()||t.isBaby()||a.isRemoved()||t.isRemoved()||t.isInvulnerable()||!t.isPickable()||t.isPassenger()||t.isVehicle()
            ||a.isPassenger()||a.isVehicle()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()||a.distanceToSqr(t)<16
            ||a.distanceToSqr(t)>576||NativeOrigins.changing(a)||StockCastOwnership.blocksAci(a)||SerpentLance.summoned(a)
            ||(!(t instanceof net.minecraft.world.entity.Mob)||SerpentLance.summoned((net.minecraft.world.entity.Mob)t))||Grimoire.isThrall(a)||Grimoire.isThrall(t)||!NativeOwnership.confirmedUnowned(a)
            ||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)||w.getNearestPlayer(a,64)!=null
            ||w.getNearestPlayer(t,64)!=null||!Combat.eligibleBaseDelayedAttack(a,t)||!a.hasLineOfSight(t)
            ||m==null||sponsor(a)!=m||MerlinProjectionEntity.of(a)!=null||!learned(i)||i.isToggled()||i.isMastered(a)
            ||!i.canInteractSkill(a)||!(i.getSkill() instanceof Magic k)||k.getMagiculeCost(a,i,0)!=r.cost||k.getAuraCost(a,i,0)!=0)
            return false;
        var storage=SkillAPI.getSkillsFrom(a);
        return storage!=null&&storage.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean loaded(ServerLevel w,Vec3 p,double r){
        return p!=null&&Double.isFinite(p.lengthSqr())&&w.hasChunksAt(BlockPos.containing(p.add(-r,-2,-r)),BlockPos.containing(p.add(r,4,r)))
            &&w.getWorldBorder().isWithinBounds(new AABB(p,p).inflate(r,4,r));
    }
    private static boolean fraction(ScopedMerlinPress r,Mob a,ManasSkillInstance i){
        var x=TensuraStorages.getExistenceFrom(a);double max=EnergyHelper.getMaxMagicule(a);
        return x!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(x.getMagicule())
            &&x.getMagicule()>=r.cost+Math.max(1,max*.1)&&!MerlinSkill.isSpellbookCostReductionContext(a,i);
    }
    private static boolean freeQueue(Mob a,Mob t){
        return ScopedMerlinQueue.aci$balls().stream().noneMatch(q->q instanceof Ball b&&b.aci$level()==a.level()
            &&(b.aci$caster().equals(a.getUUID())||b.aci$merlin()!=null&&b.aci$merlin().foe==t))
            &&ScopedMerlinQueue.aci$storms().stream().noneMatch(q->q instanceof Storm b&&b.aci$level()==a.level()
                &&(b.aci$caster().equals(a.getUUID())||b.aci$merlin()!=null&&b.aci$merlin().foe==t));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);
        return a.getTarget() instanceof Mob t&&live(r,a,t,i,sponsor(a))&&!i.onCoolDown(0)&&i.canActivateSkill(a,0)
            &&fraction(r,a,i)&&a.level().getGameTime()>=RETRY.getOrDefault(a,0L)
            &&loaded((ServerLevel)a.level(),a.position(),r.ray+2)&&freeQueue(a,t)
            &&(r!=STORM||t.onGround()&&!t.isInWaterOrBubble()&&!t.isInLava())
            &&(r!=STINGER||!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.PARALYSIS)));
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return MerlinMagicHelper.enemy(a,t)&&MerlinCast.of(a,adapter(i).ray,1,false).aimed()==t;
    }
    @Override public AciApi.Role role(){return this==STINGER?AciApi.Role.CONTROL:AciApi.Role.DAMAGE;}
    @Override public double priority(){return 86;}
    @Override public int mode(){return 0;}
    @Override public double range(Mob a,ManasSkillInstance i){return 24;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    @Override public boolean pressed(){return true;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&adapter(i)==this&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(CURRENT.get()!=null||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var f=new Frame(adapter(i),a,foe,i,sponsor(a),key);
        CURRENT.set(f);
        try{
            if(!stock.getAsBoolean())return false;
            f.accepted=f.paid&&f.body&&i.onCoolDown(0)&&(f.rule==STINGER?f.shock:f.rule==STORM?f.storm!=null:f.balls.size()==f.rule.count);
            if(f.accepted&&(f.storm!=null||!f.balls.isEmpty()))PENDING.put(a,f);
            return f.accepted;
        }catch(Declined stop){return false;}
        finally{CURRENT.remove();if(!f.accepted&&f.paid)RETRY.put(a,f.time+20L*f.rule.cooldown);}
    }
    private static boolean authority(Frame f){
        return f.paid&&f.body&&f.world.getGameTime()-f.time<=(f.rule==STORM?160:34)&&live(f.rule,f.actor,f.foe,f.skill,f.sponsor);
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,double cost,BooleanSupplier stock){
        var f=CURRENT.get();if(f==null||f.actor!=a)return stock.getAsBoolean();
        var slots=TensuraStorages.getAbilityFrom(a);
        if(f.attempted||f.skill!=i||f.rule.cost!=cost||!aim(f.actor,f.foe,i)||f.sponsor!=sponsor(f.actor)
            ||slots==null||!slots.isAbilityInActivePreset(f.key,i.getSkill(),0))return false;
        f.attempted=true;f.paid=stock.getAsBoolean();return f.paid;
    }
    public static void echo(Magic magic,ManasSkillInstance i,MerlinCast c,Runnable stock){
        var f=CURRENT.get();if(f==null||c.caster()!=f.actor){stock.run();return;}
        if(f.body||!f.paid||f.skill!=i||magic!=i.getSkill()||c.body()!=f.actor||c.aimed()!=f.foe||c.power()!=1||c.free()
            ||!live(f.rule,f.actor,f.foe,i,f.sponsor)||!loaded(f.world,c.origin(),2)||!freeQueue(f.actor,f.foe))
            throw new Declined();
        f.cast=c;f.body=true;stock.run();
    }
    public static boolean admit(List<?> queue,Object record,Magic magic,ManasSkillInstance i,LivingEntity a,BooleanSupplier stock){
        var f=CURRENT.get();if(f==null||a!=f.actor)return stock.getAsBoolean();
        if(queue!=ScopedMerlinQueue.aci$balls()||!authority(f)||f.rule.count==0||magic!=f.skill.getSkill()||f.skill!=i
            ||!(record instanceof Ball b)||b.aci$merlin()!=null||b.aci$level()!=f.world||!b.aci$caster().equals(a.getUUID())
            ||b.aci$slot()!=i||b.aci$magic()!=magic||b.aci$fake()!=(f.rule==FAKE)||b.aci$element()==null
            ||b.aci$damage()!=(f.rule==FAKE?250:60)||b.aci$life()!=(f.rule==FAKE?32:30)||f.balls.size()>=f.rule.count
            ||!loaded(f.world,b.aci$pos(),2)||b.aci$pos().distanceToSqr(f.cast.origin())>.2
            ||!Double.isFinite(b.aci$size())||b.aci$size()<.4f||b.aci$size()>1f
            ||!Double.isFinite(b.aci$vel().lengthSqr())||b.aci$vel().lengthSqr()>(f.rule==FAKE?3.240001:3.385601)
            ||b.aci$vel().normalize().dot(f.cast.direction())<.93)
            throw new Declined();
        b.aci$merlin(f);
        if(!stock.getAsBoolean()){b.aci$merlin(null);throw new Declined();}
        f.balls.add(b);return true;
    }
    private static boolean ballLive(Ball b,Frame f){
        return f.accepted&&PENDING.get(f.actor)==f&&f.balls.contains(b)&&b.aci$caster().equals(f.actor.getUUID())
            &&b.aci$level()==f.world&&b.aci$slot()==f.skill&&b.aci$magic()==f.skill.getSkill()&&authority(f)
            &&loaded(f.world,b.aci$pos(),3)&&loaded(f.world,b.aci$pos().add(b.aci$vel()),3);
    }
    public static void sweep(List<?> queue){
        queue.removeIf(q->q instanceof Ball b&&b.aci$merlin()!=null&&b.aci$level().getServer().isSameThread()
            &&!ballLive(b,b.aci$merlin()));
    }
    public static void impact(Object rec,LivingEntity caster,Vec3 point,LivingEntity t,Runnable stock){
        var b=rec instanceof Ball x?x:null;var f=b==null?null:b.aci$merlin();
        if(f==null){stock.run();return;}
        // Native nearest contact keeps its original block/foreign-body precedence; those collisions may only absorb.
        if(CURRENT.get()!=null||caster!=f.actor||t!=f.foe||!ballLive(b,f)||!loaded(f.world,point,3)
            ||f.world.clip(new ClipContext(b.aci$pos(),point,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,f.actor)).getType()!=HitResult.Type.MISS)return;
        f.impact=b;CURRENT.set(f);
        try{stock.run();}finally{CURRENT.remove();f.impact=null;f.balls.remove(b);}
    }
    public static <T extends Entity> List<T> impactTargets(Object record,ServerLevel w,Class<T> type,Supplier<List<T>> nativeTargets){
        var b=record instanceof Ball x?x:null;var f=b==null?null:b.aci$merlin();
        if(f==null)return nativeTargets.get();
        return CURRENT.get()==f&&f.impact==b&&w==f.world&&type==LivingEntity.class&&ballLive(b,f)
            ?nativeTargets.get().stream().filter(e->e==f.foe).toList():List.of();
    }
    public static boolean admitStorm(List<?> queue,Object record,Magic magic,ManasSkillInstance i,LivingEntity a,Vec3 center,
                                    float p,BooleanSupplier stock){
        var f=CURRENT.get();if(f==null||a!=f.actor)return stock.getAsBoolean();
        if(queue!=ScopedMerlinQueue.aci$storms()||!authority(f)||f.rule!=STORM||f.storm!=null||f.skill!=i||magic!=i.getSkill()
            ||!(record instanceof Storm q)||q.aci$merlin()!=null||q.aci$level()!=f.world||!q.aci$caster().equals(a.getUUID())
            ||q.aci$slot()!=i||q.aci$magic()!=magic||p!=1||!q.aci$center().equals(center)||!loaded(f.world,center,6)
            ||Math.abs(center.x-f.foe.getX())>.001||Math.abs(center.z-f.foe.getZ())>.001||Math.abs(center.y-f.foe.getY())>2
            ||q.aci$radius()!=4.5||q.aci$height()!=9||q.aci$start()!=f.time||q.aci$until()!=f.time+160
            ||!Float.isFinite(q.aci$damage())||q.aci$damage()<40||q.aci$damage()>200||!freeQueue(f.actor,f.foe))throw new Declined();
        q.aci$merlin(f);
        if(!stock.getAsBoolean()){q.aci$merlin(null);throw new Declined();}
        f.storm=q;return true;
    }
    private static boolean stormLive(Storm q,Frame f){
        return f.accepted&&PENDING.get(f.actor)==f&&q==f.storm&&q.aci$level()==f.world&&authority(f)
            &&loaded(f.world,q.aci$center(),6)&&f.world.getGameTime()<q.aci$until();
    }
    public static void sweepStorms(List<?> queue){
        queue.removeIf(q->q instanceof Storm b&&b.aci$merlin()!=null&&b.aci$level().getServer().isSameThread()
            &&!stormLive(b,b.aci$merlin()));
    }
    public static <T extends Entity> List<T> stormTargets(Object record,ServerLevel w,Class<T> type,Supplier<List<T>> stock){
        var q=record instanceof Storm s?s:null;var f=q==null?null:q.aci$merlin();
        if(f==null)return stock.get();
        return w==f.world&&type==LivingEntity.class&&stormLive(q,f)
            ?stock.get().stream().filter(e->e==f.foe).toList():List.of();
    }
    public static boolean stormHit(Object record,Magic magic,ManasSkillInstance i,LivingEntity a,LivingEntity t,MerlinElement e,
                                   float amount,float share,BooleanSupplier stock){
        var q=record instanceof Storm s?s:null;var f=q==null?null:q.aci$merlin();
        if(f==null)return stock.getAsBoolean();
        if(CURRENT.get()!=null||!stormLive(q,f)||a!=f.actor||t!=f.foe||i!=f.skill||i.getSkill()!=magic
            ||e!=MerlinElement.FIRE||amount!=q.aci$damage()||share!=.5f||f.stormPulse==f.world.getGameTime())return false;
        f.stormPulse=f.world.getGameTime();f.damage=true;CURRENT.set(f);
        try{return stock.getAsBoolean();}finally{CURRENT.remove();f.damage=false;}
    }
    public static boolean stormWrite(Object record,LivingEntity t){
        var q=record instanceof Storm s?s:null;var f=q==null?null:q.aci$merlin();
        return f==null||t==f.foe&&stormLive(q,f)&&f.stormPulse==f.world.getGameTime();
    }
    public static boolean stormGround(Object record){
        return !(record instanceof Storm s)||s.aci$merlin()==null;
    }
    public static LivingEntity nextShock(LivingEntity a,Supplier<LivingEntity> stock){
        var f=CURRENT.get();if(f==null||f.rule!=STINGER||f.actor!=a)return stock.get();
        // The native aimed original foe is required before payment; no fallback/reacquisition or chain collateral.
        return null;
    }
    public static boolean harm(Magic magic,ManasSkillInstance i,LivingEntity a,LivingEntity t,MerlinElement e,float amount,
                               float share,BooleanSupplier stock){
        var f=CURRENT.get();if(f==null||f.actor!=a||f.skill!=i||i.getSkill()!=magic)return stock.getAsBoolean();
        if(!authority(f)||t!=f.foe||f.damage)return false;
        if(f.rule==STINGER){
            if(f.shock||e!=MerlinElement.LIGHTNING||amount!=120||share!=.5f)return false;
            f.shock=true;
        }else if(f.impact==null||!ballLive(f.impact,f)||e!=f.impact.aci$element()||amount!=f.impact.aci$damage()
            ||share!=(f.rule==FAKE?.7f:.5f))return false;
        f.damage=true;try{return stock.getAsBoolean();}finally{f.damage=false;}
    }
    private static boolean liveWrite(Frame f,LivingEntity t){
        return t==f.foe&&authority(f)&&(f.rule==STINGER?f.shock:f.rule==STORM?stormLive(f.storm,f):f.impact!=null&&ballLive(f.impact,f));
    }
    public static boolean effect(LivingEntity t,MobEffectInstance e,Entity caster){
        var f=CURRENT.get();return f==null||caster!=f.actor||liveWrite(f,t)&&e.getDuration()>0&&e.getDuration()<=80
            &&e.getAmplifier()<=3&&!t.hasEffect(e.getEffect());
    }
    public static boolean motion(LivingEntity t){
        var f=CURRENT.get();return f==null||liveWrite(f,t);
    }
    public static boolean resetNativeFire(LivingEntity t){
        var f=CURRENT.get();return f==null||liveWrite(f,t)&&t.getRemainingFireTicks()<=0;
    }
    private static boolean source(Frame f,DamageSource d){
        return d instanceof TensuraDamageSource t&&d.getEntity()==f.actor&&t.tensura$getAbilityInstance()==f.skill&&t.tensura$getAbilityMode()==0;
    }
    public static boolean split(Entity t,DamageSource first,DamageSource second,BooleanSupplier stock){
        var f=CURRENT.get();
        if(f==null||!f.damage||!source(f,first)||!source(f,second))return stock.getAsBoolean();
        if(t!=f.foe||!authority(f)||f.first!=null)return false;
        f.first=first;f.second=second;
        try{return stock.getAsBoolean();}finally{f.first=null;f.second=null;}
    }
    public static boolean splitNext(Entity t,DamageSource first,DamageSource second){
        var f=CURRENT.get();
        return f==null||f.first!=first||f.second!=second||t==f.foe&&liveWrite(f,f.foe);
    }
}
