package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.spiritual.SpiritualMagic;
import io.github.manasmods.tensura.ability.magic.spiritual.water.MegiddoMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.magic.barrier.MegiddoBubbleEntity;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public enum ScopedNativeMegiddo implements AciApi.Adapter {
    PREPARE,FIRE;
    public interface InputHook {}
    public interface BodyHook { boolean aci$nativeSunlight(); }
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:megiddo");
    private static final int CAST=140,LIFE=6000,CHARGES=10;
    private static final float FRACTION=.1F;
    private static final double BASE=30000D,SHOT=BASE*(double)FRACTION,REACH=18D,NATIVE_RAY=60D;
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    private static final Map<Mob,Lease> PENDING=new IdentityHashMap<>(),LIVE=new IdentityHashMap<>();
    private static final Map<MegiddoBubbleEntity,Boolean> MARKS=new WeakHashMap<>();
    private static final Map<MegiddoBubbleEntity,Lease> OWNED=new IdentityHashMap<>();
    private static final Map<Mob,Long> NEXT=new WeakHashMap<>();
    private static final ThreadLocal<Lease> INPUT=new ThreadLocal<>();
    private static final ThreadLocal<Lease> CONTACT=new ThreadLocal<>();
    private static final class Lease {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final long born;
        MegiddoBubbleEntity body;Vec3 placement,point,beamOrigin;
        boolean windup,preparing,entered,attempted,paid,firing,fired,revoked,committed,pulseHit;
        int key,chargesBefore;
        long lastShot=Long.MIN_VALUE;
        Lease(Mob a,Mob t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();born=w.getGameTime();}
    }
    static boolean matches(ManasSkillInstance i){
        return i!=null&&i.getSkill().getClass()==MegiddoMagic.class&&i.getSkill() instanceof InputHook&&i.getModes()==2&&ID.equals(i.getSkillId())
            &&Settings.scopedNativeMegiddo&&Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static boolean loaded(ServerLevel w,AABB b){return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(
        BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));}
    private static Vec3 anchor(Mob a){return a.position().add(0,20,0);}
    private static boolean bright(ServerLevel w,Vec3 p){
        return w.isDay()&&!w.isNight()&&!w.isRaining()&&!w.isThundering()&&!w.dimensionType().hasFixedTime()
            &&w.getBrightness(LightLayer.SKY,BlockPos.containing(p))>14;
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        var root=ConfigRegistry.getConfig(SpiritualMagicConfig.class);if(root==null)return false;
        var c=root.Megiddo;var m=(MegiddoMagic)i.getSkill();var spirit=TensuraStorages.getSpiritFrom(a);
        return c!=null&&c.castTime==CAST&&c.castTimeMastered==CAST&&c.magiculeCostSingle==BASE&&c.magiculeCostAuto==50000D
            &&c.singleDuration==LIFE&&c.singleBeam==CHARGES&&c.singleBeamMastered==20&&c.singleRange==NATIVE_RAY&&c.singleCooldown==1
            &&c.beamDamage==150F&&spirit!=null&&spirit.getSpiritLevelId(m.getElemental())>=SpiritualMagic.SpiritLevel.GREATER.getId()
            &&m.canLearnSkill(i,a)&&m.getCastingTime(i,a)==CAST&&m.getMagiculeCost(a,i,0)==BASE&&m.getAuraCost(a,i,0)==0D&&!m.isCastingBlocked(i,a);
    }
    private static boolean pair(Mob a,Mob t,ManasSkillInstance i){
        if(t==null||!matches(i)||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class||!(a.level() instanceof ServerLevel w)
            ||!w.getServer().isSameThread()||w.getDifficulty()==Difficulty.HARD||w.dimensionType().ultraWarm()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.getTarget()!=t||t.getTarget()!=a
            ||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||!t.isPickable()||t.isInvulnerable()||a.isPassenger()||a.isVehicle()
            ||t.isPassenger()||t.isVehicle()||a.isInLiquid()||t.isInLiquid()||a.isSleeping()||a.isUsingItem()||a.isShiftKeyDown()
            ||!a.onGround()||!a.hasLineOfSight(t)||a.distanceToSqr(t)>REACH*REACH||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||i.shouldRemove()||i.isTemporarySkill()||i.isSubInstance()||i.isToggled()
            ||i.isMastered(a)||!Double.isFinite(i.getMastery())||i.getMastery()<0||!i.canInteractSkill(a)
            ||!a.getMainHandItem().isEmpty()||!a.getOffhandItem().isEmpty()||!a.getAttributes().hasAttribute(TensuraAttributes.MAGIC_COST_MULTIPLIER)
            ||a.getAttributeValue(TensuraAttributes.MAGIC_COST_MULTIPLIER)!=1D||!config(a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(ID).orElse(null)==i&&loaded(w,new AABB(anchor(a),t.getBoundingBox().getCenter()).inflate(4))
            &&bright(w,anchor(a));
    }
    private static Vec3 aimPoint(Mob target){
        return new Vec3((float)target.getX(),(float)(target.getY()+(double)(target.getBbHeight()/2F)),(float)target.getZ());
    }
    private static boolean open(ServerLevel w,Vec3 from,Vec3 to,Entity source){
        var box=new AABB(from,to).inflate(.75);
        return loaded(w,box)&&from.distanceToSqr(to)>1E-6&&w.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,source)).getType()==HitResult.Type.MISS
            &&w.getEntities(source,box,e->e instanceof io.github.manasmods.tensura.entity.magic.barrier.BarrierPart).isEmpty();
    }
    private static boolean forecast(Mob a,Mob t,ServerLevel w){
        var spot=anchor(a);var from=spot.add(0,-.75,0);
        var exact=new Vec3((float)from.x,(float)from.y,(float)from.z);
        var box=new AABB(spot.add(-1.5,0,-1.5),spot.add(1.5,3,1.5));
        return loaded(w,box)&&w.noCollision(a,box)&&open(w,exact,aimPoint(t),a);
    }
    private static boolean sight(Lease f,MegiddoBubbleEntity b){
        return open(f.w,b.position().add(0,-b.getSize()*.25,0),aimPoint(f.t),b);
    }
    private static boolean fund(Mob a,double mp){
        var e=TensuraStorages.getExistenceFrom(a);
        return e!=null&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())&&e.getMagicule()>=mp+1D;
    }
    private static MegiddoBubbleEntity originalLookup(Mob a,ServerLevel w){
        var at=new BlockPos((int)a.getX(),(int)(a.getY()+20),(int)a.getZ());var b=new AABB(at).inflate(5);
        if(!loaded(w,b))return null;
        for(var resident:w.getEntitiesOfClass(MegiddoBubbleEntity.class,b))if(resident.getOwner()==a)return resident;
        return null;
    }
    private static boolean slot(Lease f){
        var s=TensuraStorages.getAbilityFrom(f.a);return s!=null&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean bodyShape(Lease f,MegiddoBubbleEntity b){
        if(b==null||b.getClass()!=MegiddoBubbleEntity.class||!(b instanceof BodyHook)||b.getOwner()!=f.a||b.level()!=f.w||b.isRemoved()
            ||b.getMode()!=0||b.getLife()!=LIFE||b.getChainCharge()!=0||b.getSize()!=3F||b.getMpCost()!=BASE)return false;
        var s=b.getSkill();return s!=null&&ID.equals(s.getSkillId())&&s.getSkill()==f.i.getSkill();
    }
    private static boolean live(Lease f){
        var b=f.body;
        return f.committed&&!f.revoked&&LIVE.get(f.a)==f&&OWNED.get(b)==f&&bodyShape(f,b)&&f.w.getEntity(b.getUUID())==b
            &&pair(f.a,f.t,f.i)&&b.position().distanceToSqr(anchor(f.a))<16D;
    }
    private static boolean selecting(Lease f){
        var eye=f.a.getEyePosition();
        return loaded(f.w,new AABB(eye,eye.add(f.a.getViewVector(1F).scale(NATIVE_RAY))).inflate(1))
            &&ObjectSelectionHelper.getTargetingEntity(f.a,NATIVE_RAY,false,true)==f.t;
    }
    private static boolean canFire(Lease f){
        return live(f)&&f.body.getCharge()>0&&f.body.getTargetPos().equals(Vec3.ZERO)&&originalLookup(f.a,f.w)==f.body
            &&((BodyHook)f.body).aci$nativeSunlight()&&sight(f,f.body)&&fund(f.a,SHOT)
            &&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!matches(i)||!(a.getTarget() instanceof Mob t)||!pair(a,t,i))return false;
        var q=LIVE.get(a);if(q!=null)return q.i==i&&canFire(q);
        var f=PENDING.get(a);
        return !i.onCoolDown(0)&&i.canActivateSkill(a,0)&&fund(a,BASE+SHOT)&&forecast(a,t,(ServerLevel)a.level())
            &&(f!=null?f.i==i&&f.t==t&&!f.revoked:originalLookup(a,(ServerLevel)a.level())==null&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L));
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public boolean pressed(){return this==FIRE;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return this==FIRE?0:CAST;}
    @Override public double range(Mob a,ManasSkillInstance i){return REACH;}
    @Override public double priority(){return this==FIRE?83:72;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double nativeQuote){return this==FIRE?SHOT:BASE;}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){
        return t==a.getTarget()&&candidate(a,i)&&((LIVE.get(a)!=null)==(this==FIRE));
    }
    static boolean aim(ScopedNativeMegiddo r,Mob a,LivingEntity t,ManasSkillInstance i){
        if(!r.eligible(a,t,i))return false;
        var f=LIVE.get(a);return r==PREPARE||f!=null&&selecting(f);
    }
    static boolean press(ScopedNativeMegiddo r,Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(INPUT.get()!=null||!(t instanceof Mob foe)||!aim(r,a,t,i))return false;
        if(r==PREPARE){
            var f=new Lease(a,foe,i,key);f.windup=true;PENDING.put(a,f);INPUT.set(f);boolean keep=false;
            try{
                if(!slot(f)||!stock.getAsBoolean()||f.revoked||!slot(f)||!pair(a,foe,i)||originalLookup(a,f.w)!=null)return false;
                NEXT.put(a,f.born+CAST+90);keep=true;return true;
            }catch(Decline no){return false;}
            finally{f.windup=false;INPUT.remove();if(!keep)retire(f);}
        }
        var f=LIVE.get(a);f.key=key;f.firing=true;f.entered=f.attempted=f.paid=f.fired=false;f.chargesBefore=f.body.getCharge();
        INPUT.set(f);
        try{return slot(f)&&stock.getAsBoolean()&&f.paid&&f.fired&&f.body.getCharge()==f.chargesBefore-1&&i.getCoolDown(0)==1;}
        catch(Decline refused){return false;}
        finally{f.firing=false;INPUT.remove();}
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        var f=PENDING.get(a);
        if(f==null||INPUT.get()!=null||f.i!=i||f.t!=t||f.key!=key||f.revoked||!slot(f)||!pair(f.a,f.t,i)
            ||originalLookup(a,f.w)!=null||!fund(a,BASE+SHOT)||!forecast(f.a,f.t,f.w))return false;
        f.preparing=true;f.placement=anchor(a);INPUT.set(f);
        try{
            stock.run();if(!f.paid||f.body==null||f.revoked||!bodyShape(f,f.body)||f.w.getEntity(f.body.getUUID())!=f.body)return false;
            f.committed=true;LIVE.put(a,f);return true;
        }catch(Decline disallowed){return false;}
        finally{INPUT.remove();f.preparing=false;PENDING.remove(a,f);if(!f.committed)retire(f);}
    }
    public static MegiddoBubbleEntity selectBody(LivingEntity a,ManasSkillInstance i,int key,int mode,Supplier<MegiddoBubbleEntity> stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.get();
        if(f.i!=i||f.key!=key||mode!=0||!slot(f)||f.revoked)throw new Decline();
        var b=stock.get();
        if(f.windup?b!=null:!f.firing||b!=f.body)throw new Decline();
        return b;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,int duration,int key,float fraction,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();if(f.i!=i)return true;
        double quote=f.firing?SHOT:BASE;
        if(mode!=0||f.attempted||!slot(f)||fraction!=(f.firing?FRACTION:1F)||!fund(f.a,quote)
            ||(f.preparing?duration!=CAST||key!=f.key||!pair(f.a,f.t,i)||originalLookup(f.a,f.w)!=null||!forecast(f.a,f.t,f.w)
                :!f.firing||!canFire(f)||!selecting(f)))return true;
        f.attempted=true;var e=TensuraStorages.getExistenceFrom(a);double m=e.getMagicule(),ap=e.getAura();
        if(stock.getAsBoolean())return true;
        f.paid=e==TensuraStorages.getExistenceFrom(a)&&Math.abs(m-e.getMagicule()-quote)<1e-6&&ap==e.getAura()&&!f.revoked;
        return !f.paid;
    }
    public static boolean spawn(Level w,Entity e,LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.getAsBoolean();if(f.i!=i)throw new Decline();
        if(!f.preparing||!f.paid||mode!=0||w!=f.w||f.body!=null||!(e instanceof MegiddoBubbleEntity b)||!bodyShape(f,b)
            ||!b.getTargetPos().equals(Vec3.ZERO)||b.getAge()!=0||b.getCharge()!=CHARGES||!b.position().equals(f.placement)
            ||!slot(f)||!pair(f.a,f.t,i)||!bright(f.w,b.position())||!sight(f,b)||originalLookup(f.a,f.w)!=null)throw new Decline();
        f.body=b;MARKS.put(b,Boolean.TRUE);OWNED.put(b,f);
        if(!stock.getAsBoolean()||f.w.getEntity(b.getUUID())!=b||f.revoked){b.discard();return false;}
        return true;
    }
    public static LivingEntity selection(LivingEntity a,double r,boolean aFlag,boolean bFlag,Supplier<LivingEntity> stock){
        var f=INPUT.get();if(f==null||f.a!=a)return stock.get();
        if(!f.firing||r!=NATIVE_RAY||aFlag||!bFlag||!slot(f)||!canFire(f))throw new Decline();
        var t=stock.get();if(t!=f.t)throw new Decline();f.entered=true;return t;
    }
    public static boolean nativeStart(MegiddoBubbleEntity b,LivingEntity t,BooleanSupplier stock){
        var f=OWNED.get(b);
        if(f==null)return !marked(b)&&stock.getAsBoolean();
        if(INPUT.get()!=f||!f.firing||!f.entered||!f.paid||f.fired||t!=f.t||!live(f)||!slot(f)||!sight(f,b)
            ||b.getCharge()!=f.chargesBefore||!b.getTargetPos().equals(Vec3.ZERO))return false;
        if(!stock.getAsBoolean())return false;
        f.point=b.getTargetPos();f.beamOrigin=b.getStartBeamOffset();f.lastShot=f.w.getGameTime();
        f.fired=b.getCharge()==f.chargesBefore-1&&!f.point.equals(Vec3.ZERO)&&f.point.equals(aimPoint(f.t))
            &&f.beamOrigin.equals(new Vec3((float)b.getX(),(float)(b.getY()-.75D),(float)b.getZ()));
        if(!f.fired)retire(f);return f.fired;
    }
    public static boolean marked(Entity e){return e instanceof MegiddoBubbleEntity b&&MARKS.containsKey(b);}
    private static void retire(Lease f){retire(f,true);}
    private static void retire(Lease f,boolean removeNow){
        f.revoked=true;PENDING.remove(f.a,f);LIVE.remove(f.a,f);
        if(f.body!=null){OWNED.remove(f.body,f);if(removeNow&&!f.body.isRemoved())f.body.discard();}
    }
    static void finish(Mob a,ManasSkillInstance i){var f=PENDING.get(a);if(f!=null&&f.i==i)retire(f);}
    public static void tick(MegiddoBubbleEntity b,Runnable stock){
        var f=OWNED.get(b);
        if(f==null){if(!marked(b))stock.run();else if(!b.isRemoved())b.discard();return;}
        if(!live(f)){retire(f);return;}
        var prior=CONTACT.get();CONTACT.set(f);f.pulseHit=false;
        try{stock.run();}catch(Decline unsafe){retire(f);}
        finally{if(prior==null)CONTACT.remove();else CONTACT.set(prior);}
    }
    public static void follow(MegiddoBubbleEntity b,double x,double y,double z,Runnable stock){
        var f=OWNED.get(b);if(f==null){if(!marked(b))stock.run();return;}
        var to=new Vec3(x,y,z);var from=b.position();
        if(!live(f)||!to.equals(anchor(f.a))||!loaded(f.w,b.getBoundingBox().expandTowards(to.subtract(from)).inflate(.5))
            ||!f.w.noCollision(b,b.getBoundingBox().expandTowards(to.subtract(from)))||!bright(f.w,to))throw new Decline();
        stock.run();
    }
    private static boolean beam(Lease f){
        long elapsed=f.w.getGameTime()-f.lastShot;
        return live(f)&&f.point!=null&&f.beamOrigin!=null&&f.body.getTargetPos().equals(f.point)
            &&f.body.getStartBeamOffset().equals(f.beamOrigin)&&open(f.w,f.beamOrigin,f.point,f.body)
            &&open(f.w,f.beamOrigin,aimPoint(f.t),f.body)&&elapsed>=0&&elapsed<=2;
    }
    public static <E extends Entity>List<E> contacts(MegiddoBubbleEntity body,Level w,Class<E> type,AABB b,Predicate<? super E> p,Function<Predicate<? super E>,List<E>> stock){
        if(!marked(body))return stock.apply(p);
        var f=CONTACT.get();if(f==null||f.body!=body)return List.of();
        if(w!=f.w||f.pulseHit||!beam(f)||!loaded(f.w,b)||!type.isInstance(f.t))return List.of();
        var t=type.cast(f.t);return stock.apply(e->e==t&&p.test(e));
    }
    public static boolean hurt(MegiddoBubbleEntity b,LivingEntity t,DamageSource s,float amount,BooleanSupplier stock){
        var f=OWNED.get(b);if(f==null)return !marked(b)&&stock.getAsBoolean();
        if(CONTACT.get()!=f||!beam(f)||f.pulseHit||t!=f.t||s.getDirectEntity()!=b||s.getEntity()!=f.a||!s.is(TensuraDamageTypes.MEGIDDO)
            ||!(s instanceof TensuraDamageSource d)||d.tensura$getAbilityMode()!=0||d.tensura$getAbilityInstance()==null
            ||d.tensura$getAbilityInstance().getSkill()!=f.i.getSkill()||amount!=150F)return false;
        f.pulseHit=true;return stock.getAsBoolean();
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var group:List.of(PENDING,LIVE))for(var f:List.copyOf(group.values()))if(f.w==w&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))retire(f);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var group:List.of(PENDING,LIVE))for(var f:List.copyOf(group.values()))if(f.w==w&&(e.getEntity()==f.a||e.getEntity()==f.t||e.getEntity()==f.body))retire(f,false);
    }
    static void sweep(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        for(var f:List.copyOf(PENDING.values()))if(f.w.getServer()==e.getServer()&&f.w.getGameTime()-f.born>CAST+5)retire(f);
    }
    static void stop(ServerStoppedEvent e){
        for(var group:List.of(PENDING,LIVE))for(var f:List.copyOf(group.values()))if(f.w.getServer()==e.getServer())retire(f);
        NEXT.clear();
    }
}
