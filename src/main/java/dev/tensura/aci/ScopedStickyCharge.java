package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.fire.explosion.ExplosionBlasts;
import com.github.hvnbael.trnightmare.ability.magic.fire.explosion.StickyChargeMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareExplosionMagicConfig;
import com.github.hvnbael.trnightmare.entity.explosion.StickyChargeEntity;
import com.github.hvnbael.trnightmare.util.damage.NightmareDamageTypes;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** One paid native throw, genuine body contact, then a distinct 20-tick native held detonation. */
public enum ScopedStickyCharge implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.fire.explosion.StickyChargeMagic",
        BODY="com.github.hvnbael.trnightmare.entity.explosion.StickyChargeEntity";
    public interface Woven{}
    public interface Shell { LivingEntity aci$host(); Vec3 aci$offset(); BlockPos aci$anchor(); double aci$gravity(); }
    static final ResourceLocation ID=ResourceLocation.parse("trnightmare:sticky_charge");
    private static final String USED="StickyChargeDetonated";
    private static final int THROW=10,DETONATE=20,CD=4,LIFE_SECONDS=60,LIFE=1200;
    private static final double COST=600D,RANGE=6D,SPEED=1.15D,GRAVITY=.04D,RADIUS=2.5D;
    private static final class Pin { static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11); }
    private static final class Denied extends RuntimeException { Denied(){super(null,null,false,false);} }
    private enum Phase { THROW_PRESS,THROW_HOLD,THROW_RELEASE,REMOTE_PRESS,REMOTE_HOLD }
    private static final class Flow {
        final Mob a;final Warden t;final ManasSkillInstance i;final ServerLevel w;
        final CompoundTag providerTag=new CompoundTag();
        final int originalKey;
        TickingSkill held,remote;NativeSlot remoteSlot;StickyChargeEntity b;
        int heldAge,remoteAge;
        boolean paid,armed,attached,attempted,revoked,detonated,observed;
        Flow(Mob a,Warden t,ManasSkillInstance i,int originalKey){
            this.a=a;this.t=t;this.i=i;this.originalKey=originalKey;w=(ServerLevel)a.level();
        }
    }
    private static final class Input {
        final Flow f;final Phase phase;final int key,age;
        TickingSkill record;boolean pressed,registered,releasing,provider,cooled,launching;
        Input(Flow f,Phase p,int key,int age){this.f=f;phase=p;this.key=key;this.age=age;}
        boolean remote(){return phase==Phase.REMOTE_PRESS||phase==Phase.REMOTE_HOLD;}
    }
    private static final class Flight {
        final Flow f;boolean clip,scan; Vec3 contact;
        Flight(Flow f){this.f=f;}
    }
    private static final class Burst {
        final Flow f;final Vec3 at;DamageSource raw;boolean invoked,hurt,pushing,pushed,marked,closed;
        Burst(Flow f,Vec3 at){this.f=f;this.at=at;}
    }
    private static final ThreadLocal<Input> NATIVE=new ThreadLocal<>();
    private static final ThreadLocal<Flight> TRAVEL=new ThreadLocal<>();
    private static final ThreadLocal<Burst> SHOCK=new ThreadLocal<>();
    private static final Map<Mob,Flow> CASTS=new IdentityHashMap<>();
    private static final Map<StickyChargeEntity,Flow> SHOTS=new IdentityHashMap<>();

    static ScopedStickyCharge adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.experimentalStickyCharge
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Magic&&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean config(){
        var b=NightmareExplosionMagicConfig.get();if(b==null||b.StickyCharge==null)return false;
        var c=b.StickyCharge;
        return c.castTicks==THROW&&c.magiculeCost==COST&&c.cooldown==CD&&c.damage==40F&&c.masteredDamage==60F
            &&c.radius==RADIUS&&c.terrainRadius==1.5D&&c.maxCharges==3&&c.detonateHoldTicks==DETONATE&&c.lifetime==LIFE_SECONDS
            &&c.throwSpeed==SPEED&&c.gravity==GRAVITY;
    }
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean identity(ServerLevel w,Entity x){
        return !x.isRemoved()&&x.isAlive()&&x.level()==w&&w.getEntity(x.getId())==x&&w.getEntity(x.getUUID())==x;
    }
    private static boolean pair(Flow f){
        var a=f.a;var t=f.t;var w=f.w;var i=f.i;var book=SkillAPI.getSkillsFrom(a);
        return !f.revoked&&adapter(i)!=null&&config()&&w.getServer().isSameThread()&&!TensuraGameRules.canSkillGrief(w)
            &&!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)&&a.getClass()==GoblinEntity.class
            &&t.getClass()==Warden.class&&t.getType()==EntityType.WARDEN&&t.getMaxHealth()==500F
            &&t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)==1D
            &&identity(w,a)&&identity(w,t)&&a.getTarget()==t&&t.getTarget()==a&&t.canTargetEntity(a)&&a.canAttack(t)
            &&!a.isNoAi()&&!a.isBaby()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()&&!t.isInvulnerable()&&t.isPickable()
            &&ExplosionBlasts.enemy(a,t)&&!t.isAlliedTo(a)&&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&w.players().stream().noneMatch(p->p.distanceToSqr(a)<64D*64D||p.distanceToSqr(t)<64D*64D)
            &&book!=null&&book.getSkill(ID).orElse(null)==i&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&!i.isToggled()&&i.canInteractSkill(a);
    }
    private static boolean funds(Flow f){
        var ep=TensuraStorages.getExistenceFrom(f.a);var m=(Magic)f.i.getSkill();double max=EnergyHelper.getMaxMagicule(f.a);
        return ep!=null&&!f.a.hasInfiniteMaterials()&&Double.isFinite(max)&&max>0D&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=COST+Math.max(1D,max*.1D)&&!f.i.isMastered(f.a)&&!f.i.onCoolDown(0)
            &&!m.isCastingBlocked(f.i,f.a)&&m.getCastingTime(f.i,f.a)==THROW&&m.getMagiculeCost(f.a,f.i,0)==COST&&m.getAuraCost(f.a,f.i,0)==0D
            &&f.i.canActivateSkill(f.a,0)&&ScopedNuclearProtection.clear(f.t)&&f.t.getHealth()>40F;
    }
    private static boolean slot(Flow f,int key){
        var s=TensuraStorages.getAbilityFrom(f.a);return s!=null&&s.isAbilityInActivePreset(key,f.i.getSkill(),0);
    }
    private static List<StickyChargeEntity> charges(Flow f){return StickyChargeMagic.charges(f.w,f.a.getUUID());}
    private static Vec3 start(Flow f){return f.a.getEyePosition().add(f.a.getLookAngle().scale(.6D)).add(0,-.2D,0);}
    private static Vec3 velocity(Flow f){return f.a.getLookAngle().scale(SPEED).add(f.a.getDeltaMovement().multiply(1D,0D,1D));}
    private static boolean room(Flow f,Vec3 p){
        if(!finite(p))return false;
        var b=new AABB(p,p).inflate(RADIUS+2D);
        return loaded(f.w,b)&&f.w.getEntitiesOfClass(LivingEntity.class,b,t->t!=f.a&&t!=f.t&&t.isAlive()&&!t.isSpectator()).isEmpty();
    }
    private static boolean aim(Flow f,boolean turn){
        if(!pair(f)||!funds(f)||!charges(f).isEmpty()||!room(f,f.t.position())||!f.a.hasLineOfSight(f.t)
            ||f.i.getTag()!=null&&f.i.getTag().getBoolean(USED)
            ||f.a.distanceToSqr(f.t)<9D||f.a.distanceToSqr(f.t)>RANGE*RANGE)return false;
        var target=f.t.getBoundingBox().getCenter();
        if(turn){f.a.lookAt(Anchor.EYES,target);f.a.setYHeadRot(f.a.getYRot());}
        Vec3 p=start(f);var d=velocity(f);
        return finite(p)&&finite(d)&&d.lengthSqr()>.5D&&loaded(f.w,new AABB(p,target).inflate(1D))
            &&f.w.clip(new ClipContext(p,target,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,f.a)).getType()==HitResult.Type.MISS;
    }
    private static Flow draft(Mob a,LivingEntity t,ManasSkillInstance i,int k){
        return t instanceof Warden q&&a.level() instanceof ServerLevel?new Flow(a,q,i,k):null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=draft(a,a.getTarget(),i,-1);return f!=null&&pair(f)&&funds(f)&&charges(f).isEmpty()
            &&a.distanceToSqr(f.t)>=9D&&a.distanceToSqr(f.t)<=RANGE*RANGE;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){var f=draft(a,t,i,-1);return f!=null&&aim(f,true);}
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return THROW;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public double priority(){return 72D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double ignored){return COST;}

    private static boolean held(Flow f,TickingSkill h,int key,int age){
        var book=SkillAPI.getSkillsFrom(f.a);
        return h!=null&&book!=null&&book.getHeldSkills().size()==1&&book.getHeldSkills().stream().anyMatch(x->x==h)
            &&h.matches(f.i.getSkill(),0,key)&&h.getDuration()==age;
    }
    private static void clear(Flow f,TickingSkill h){
        var book=SkillAPI.getSkillsFrom(f.a);if(book==null||h==null)return;
        for(var it=book.getHeldSkills().iterator();it.hasNext();)if(it.next()==h){it.remove();f.i.getSkill().removeAttributeModifiers(f.i,f.a,0);break;}
    }
    private static boolean usePress(Input n,BooleanSupplier stock){
        var f=n.f;var book=SkillAPI.getSkillsFrom(f.a);
        if(NATIVE.get()!=null||book==null||!book.getHeldSkills().isEmpty()||!slot(f,n.key)||!pair(f))return false;
        NATIVE.set(n);boolean keep=false;
        try {
            keep=stock.getAsBoolean()&&n.pressed&&n.registered&&held(f,n.record,n.key,0)&&pair(f)&&slot(f,n.key);
            return keep;
        }catch(Denied denied){return false;}finally{NATIVE.remove();if(!keep)clear(f,n.record);}
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int k,BooleanSupplier stock){
        var f=draft(a,t,i,k);if(f==null||CASTS.containsKey(a)||CASTS.size()>=24||!aim(f,true))return false;
        var n=new Input(f,Phase.THROW_PRESS,k,0);
        if(!usePress(n,stock))return false;f.held=n.record;CASTS.put(a,f);return true;
    }
    public static boolean canActivate(ManasSkillInstance i,LivingEntity a,int m,BooleanSupplier stock){
        var n=NATIVE.get();if(n==null||n.f.a!=a)return stock.getAsBoolean();
        return n.f.i==i&&m==0&&pair(n.f)&&slot(n.f,n.key)&&stock.getAsBoolean();
    }
    public static CompoundTag privateTag(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var n=NATIVE.get();return n!=null&&n.f.i==i?n.f.providerTag:stock.get();
    }
    public static void pressed(ManasSkillInstance i,LivingEntity a,int k,int m,Runnable stock){
        var n=NATIVE.get();if(n==null||n.f.a!=a){stock.run();return;}
        if(n.phase!=Phase.THROW_PRESS&&n.phase!=Phase.REMOTE_PRESS||n.pressed||i!=n.f.i||m!=0||k!=n.key
            ||!pair(n.f)||!slot(n.f,k))throw new Denied();
        n.pressed=true;stock.run();
    }
    public static void register(LivingEntity a,ManasSkill skill,int m,int k,Runnable stock){
        var n=NATIVE.get();if(n==null||a!=n.f.a){stock.run();return;}
        var book=SkillAPI.getSkillsFrom(a);
        if(!n.pressed||n.registered||book==null||!book.getHeldSkills().isEmpty()||skill!=n.f.i.getSkill()||m!=0||k!=n.key
            ||!pair(n.f)||!slot(n.f,k))throw new Denied();
        n.registered=true;stock.run();
        var list=book.getHeldSkills().stream().filter(h->h.matches(skill,m,k)&&h.getDuration()==0).toList();
        if(list.size()!=1)throw new Denied();n.record=list.getFirst();
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int k,int age,BooleanSupplier stock){
        var f=CASTS.get(a);
        if(NATIVE.get()!=null||f==null||f.t!=t||f.i!=i||f.originalKey!=k||!held(f,f.held,k,age)||age!=f.heldAge+1||age>THROW
            ||!slot(f,k)||!aim(f,true))return false;
        NATIVE.set(new Input(f,Phase.THROW_HOLD,k,age));
        try{if(!stock.getAsBoolean()||!pair(f)||!slot(f,k))return false;f.heldAge=age;return true;}
        catch(Denied denied){return false;}finally{NATIVE.remove();}
    }
    static boolean launch(Mob a,LivingEntity t,ManasSkillInstance i,int k,Runnable stock){
        var f=CASTS.get(a);
        if(NATIVE.get()!=null||f==null||f.t!=t||f.i!=i||f.originalKey!=k||f.heldAge!=THROW||!held(f,f.held,k,THROW+1)||!slot(f,k)||!aim(f,true))return false;
        var n=new Input(f,Phase.THROW_RELEASE,k,THROW+1);NATIVE.set(n);
        try{
            stock.run();f.armed=n.releasing&&n.provider&&n.cooled&&f.paid&&shell(f)&&f.b.state()==0&&only(f);
            return f.armed;
        }catch(Denied denied){return false;}finally{NATIVE.remove();}
    }
    public static void releaseInput(ManasSkillInstance i,LivingEntity a,int age,int k,int m,boolean provider,Runnable stock){
        var n=NATIVE.get();if(n==null||a!=n.f.a){stock.run();return;}
        if(n.phase!=Phase.THROW_RELEASE||n.f.i!=i||n.age!=age||k!=n.key||m!=0||!pair(n.f)||!slot(n.f,k)||!held(n.f,n.f.held,k,age))throw new Denied();
        if(provider){if(!n.releasing||n.provider)throw new Denied();n.provider=true;}
        else{if(n.releasing)throw new Denied();n.releasing=true;}
        stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var n=NATIVE.get();if(n==null||a!=n.f.a)return stock.getAsBoolean();var f=n.f;
        if(n.phase!=Phase.THROW_RELEASE||!n.provider||f.i!=i||m!=0||f.paid||!slot(f,n.key)||!aim(f,false))return true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-COST)<1e-6&&ep.getAura()==ap;
        return !f.paid||!pair(f)||!slot(f,n.key);
    }
    public static StickyChargeEntity nativeLaunch(ServerLevel w,LivingEntity a,Vec3 p,Vec3 v,float damage,int life,double g,Supplier<StickyChargeEntity> stock){
        var n=NATIVE.get();if(n==null||n.f.a!=a)return stock.get();var f=n.f;
        if(n.phase!=Phase.THROW_RELEASE||!n.provider||!f.paid||n.launching||w!=f.w||f.b!=null||damage!=40F||life!=LIFE
            ||g!=GRAVITY||!start(f).equals(p)||!velocity(f).equals(v)||!pair(f)||!slot(f,n.key)||!charges(f).isEmpty())throw new Denied();
        n.launching=true;try{
            var result=stock.get();if(result!=f.b||!shell(f)||!only(f))throw new Denied();return result;
        }finally{n.launching=false;}
    }
    public static boolean insert(ServerLevel w,Entity e,BooleanSupplier stock){
        var n=NATIVE.get();if(n==null||!n.launching)return stock.getAsBoolean();var f=n.f;
        if(w!=f.w||f.b!=null||!(e instanceof StickyChargeEntity b)||b.getClass()!=StickyChargeEntity.class||!f.a.getUUID().equals(b.ownerId())
            ||b.state()!=0||b.damage()!=40F||b.thrownAt()!=w.getGameTime()||!b.position().equals(start(f))
            ||!b.getDeltaMovement().equals(velocity(f))||!((Object)b instanceof Shell x)||x.aci$host()!=null||x.aci$anchor()!=null
            ||x.aci$gravity()!=GRAVITY||!pair(f)||!slot(f,n.key)||!loaded(w,b.getBoundingBox()))throw new Denied();
        f.b=b;SHOTS.put(b,f);
        if(!stock.getAsBoolean()||!shell(f))throw new Denied();return true;
    }
    public static void cooldown(ManasSkillInstance i,int s,int m,Runnable stock){
        var n=NATIVE.get();if(n==null||n.f.i!=i){stock.run();return;}var f=n.f;
        if(n.phase!=Phase.THROW_RELEASE||n.cooled||!f.paid||!shell(f)||!only(f)||s!=CD||m!=0||!pair(f)||!slot(f,n.key))throw new Denied();
        stock.run();n.cooled=i.onCoolDown(0);
    }

    private static boolean shell(Flow f){
        var b=f.b;return b!=null&&SHOTS.get(b)==f&&identity(f.w,b)&&b.owner()==f.a&&f.a.getUUID().equals(b.ownerId())
            &&b.damage()==40F&&b.tickCount>=0&&b.tickCount<=LIFE&&finite(b.position())&&loaded(f.w,b.getBoundingBox());
    }
    private static boolean only(Flow f){var list=charges(f);return list.size()==1&&list.getFirst()==f.b;}
    private static boolean attached(Flow f){
        return f.attached&&shell(f)&&f.b.state()==2&&(Object)f.b instanceof Shell x&&x.aci$host()==f.t&&x.aci$anchor()==null
            &&finite(x.aci$offset())&&f.b.position().distanceToSqr(f.t.position())<=16D&&!f.b.isPassenger()&&f.b.getDeltaMovement().lengthSqr()==0D;
    }
    private static boolean current(Flow f){
        return f.armed&&pair(f)&&shell(f)&&only(f)&&f.a.distanceToSqr(f.t)<=16D*16D
            &&room(f,f.b.position())&&ScopedNuclearProtection.clear(f.t);
    }
    public static void tick(StickyChargeEntity b,Runnable stock){
        var f=SHOTS.get(b);if(f==null){stock.run();return;}
        if(TRAVEL.get()!=null||!current(f)||f.attached&&!attached(f)||!f.attached&&b.state()!=0){f.revoked=true;return;}
        if(!f.attached&&(!finite(b.getDeltaMovement())||!loaded(f.w,b.getBoundingBox().expandTowards(b.getDeltaMovement()).inflate(.45D)))){
            f.revoked=true;return;
        }
        TRAVEL.set(new Flight(f));
        try{stock.run();if(f.attached&&!attached(f)||!f.attached&&b.state()!=0)f.revoked=true;}
        catch(Denied denied){f.revoked=true;}finally{TRAVEL.remove();}
    }
    public static BlockHitResult clip(StickyChargeEntity b,ServerLevel w,Supplier<BlockHitResult> stock){
        var f=SHOTS.get(b);if(f==null)return stock.get();var n=TRAVEL.get();
        if(n==null||n.f!=f||n.clip||w!=f.w||f.attached||!current(f))throw new Denied();
        n.clip=true;return stock.get();
    }
    public static EntityHitResult collide(Level w,Entity b,Vec3 p,Vec3 end,AABB box,Supplier<EntityHitResult> stock){
        var f=SHOTS.get(b);if(f==null)return stock.get();var n=TRAVEL.get();
        if(n==null||n.f!=f||!n.clip||n.scan||w!=f.w||!current(f)||!p.equals(b.position())||!finite(end)||!loaded(f.w,box))throw new Denied();
        n.scan=true;var hit=stock.get();
        if(hit!=null){
            if(hit.getEntity()!=f.t||!finite(hit.getLocation()))throw new Denied();
            n.contact=hit.getLocation();
        }return hit;
    }
    public static void host(StickyChargeEntity b,ServerLevel w,LivingEntity t,Vec3 p,Runnable stock){
        var f=SHOTS.get(b);if(f==null){stock.run();return;}var n=TRAVEL.get();
        if(n==null||n.f!=f||!n.scan||f.attached||t!=f.t||w!=f.w||!p.equals(n.contact)||!current(f)||!room(f,p))throw new Denied();
        stock.run();f.attached=true;if(!attached(f))throw new Denied();
    }
    public static boolean block(StickyChargeEntity b){if(SHOTS.containsKey(b))throw new Denied();return true;}
    public static boolean position(StickyChargeEntity b,double x,double y,double z){
        var f=SHOTS.get(b);if(f==null)return true;
        var n=TRAVEL.get();var pos=new Vec3(x,y,z);
        if(n==null||n.f!=f||!finite(pos)||!current(f)||!loaded(f.w,b.getBoundingBox().move(pos.subtract(b.position()))))throw new Denied();
        return true;
    }
    public static boolean owned(Entity e){return SHOTS.containsKey(e);}
    static void firstFinished(Mob a,ManasSkillInstance i){
        var f=CASTS.get(a);if(f==null||i!=null&&f.i!=i)return;
        if(!f.armed){retire(f,true);return;}f.held=null;
    }
    private static boolean remoteCurrent(Flow f){
        return current(f)&&attached(f)&&f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0)&&f.t.getHealth()>40F
            &&ExplosionBlasts.inside(f.t,f.b.position(),RADIUS)&&f.b.tickCount<=LIFE;
    }
    private static boolean secondPress(Flow f){
        if(f.attempted||!remoteCurrent(f)||f.b.tickCount>LIFE-DETONATE-2||f.held!=null||NATIVE.get()!=null)return false;
        f.attempted=true;
        var b=SkillAPI.getSkillsFrom(f.a);var s=NativeSlot.choose(f.a,f.i,0,true);
        if(b==null||!b.getHeldSkills().isEmpty()||s==null||!s.temporary())return false;
        var n=new Input(f,Phase.REMOTE_PRESS,s.index(),0);
        boolean ok=s.perform(f.a,f.i,0,()->usePress(n,()->b.startHoldSkill(f.i,s.index(),0)));
        if(ok){f.remote=n.record;f.remoteSlot=s;}return ok;
    }
    static Boolean secondHold(Mob a,TickingSkill held,SkillStorage book){
        var f=CASTS.get(a);if(f==null||held!=f.remote)return null;
        if(NATIVE.get()!=null||!remoteCurrent(f)||f.remoteSlot==null||book!=SkillAPI.getSkillsFrom(a)){
            f.revoked=true;return false;
        }
        int age=held.getDuration(),k=f.remoteSlot.index();
        if(age!=f.remoteAge+1||age>DETONATE||!held(f,held,k,age)){f.revoked=true;return false;}
        boolean keep=f.remoteSlot.perform(a,f.i,0,()->{
            if(!slot(f,k)||!remoteCurrent(f))return false;
            var ep=TensuraStorages.getExistenceFrom(a);
            if(ep==null||!Double.isFinite(ep.getMagicule())||!Double.isFinite(ep.getAura()))return false;
            double mp=ep.getMagicule(),ap=ep.getAura();int cd=f.i.getCoolDown(0);
            var n=new Input(f,Phase.REMOTE_HOLD,k,age);NATIVE.set(n);
            try {
                boolean want=f.i.onHeld(a,age,0);
                if(TensuraStorages.getExistenceFrom(a)!=ep||ep.getMagicule()!=mp||ep.getAura()!=ap||f.i.getCoolDown(0)!=cd)return false;
                if(age==DETONATE){f.detonated=f.detonated&&!want&&f.providerTag.getBoolean(USED)&&f.b.isRemoved();return false;}
                if(!want||f.providerTag.getBoolean(USED)||!remoteCurrent(f))return false;
                f.remoteAge=age;return true;
            }catch(Denied denied){return false;}finally{NATIVE.remove();}
        });
        if(!keep&&!f.detonated)f.revoked=true;
        return keep;
    }
    public static List<StickyChargeEntity> nativeCharges(ServerLevel w,UUID owner,List<StickyChargeEntity> original){
        var n=NATIVE.get();if(n==null||!n.f.a.getUUID().equals(owner))return original;var f=n.f;
        if(w!=f.w||!pair(f))throw new Denied();
        if(n.remote()){if(original.size()!=1||original.getFirst()!=f.b||!attached(f))throw new Denied();}
        else if(!original.isEmpty())throw new Denied();
        return original;
    }

    public static void detonate(ServerLevel w,StickyChargeEntity b,Runnable stock){
        var f=SHOTS.get(b);if(f==null){stock.run();return;}var n=NATIVE.get();
        if(n==null||n.f!=f||n.phase!=Phase.REMOTE_HOLD||n.age!=DETONATE||w!=f.w||f.remoteAge!=DETONATE-1
            ||!slot(f,n.key)||!held(f,f.remote,n.key,DETONATE)||!remoteCurrent(f)||!f.providerTag.getBoolean(USED)||SHOCK.get()!=null)
            return;
        var s=new Burst(f,b.position());SHOCK.set(s);
        try{stock.run();f.detonated=s.closed&&s.hurt&&b.isRemoved();}
        finally{SHOCK.remove();}
    }
    private static boolean source(Flow f,DamageSource d){
        return d!=null&&d.getEntity()==f.a&&d.getDirectEntity()==f.a&&d.is(NightmareDamageTypes.BLAST)
            &&d instanceof TensuraDamageSource t&&t.tensura$getAbilityInstance()==f.i&&t.tensura$getAbilityMode()==0
            &&t.tensura$getMagiculeCost()==COST&&t.tensura$getAuraCost()==0D;
    }
    private static boolean terminal(Burst s){
        var f=s.f;var n=NATIVE.get();
        return n!=null&&n.f==f&&n.phase==Phase.REMOTE_HOLD&&n.age==DETONATE&&SHOCK.get()==s&&SHOTS.get(f.b)==f&&f.b.isRemoved()
            &&f.attached&&(Object)f.b instanceof Shell x&&x.aci$host()==f.t&&pair(f)&&slot(f,n.key)&&room(f,s.at)
            &&ExplosionBlasts.inside(f.t,s.at,RADIUS)&&ScopedNuclearProtection.clear(f.t);
    }
    public static List<LivingEntity> blast(ServerLevel w,LivingEntity a,Vec3 at,double radius,float power,DamageSource d,double force,Supplier<List<LivingEntity>> stock){
        var s=SHOCK.get();if(s==null)return stock.get();
        if(s.invoked||w!=s.f.w||a!=s.f.a||!at.equals(s.at)||radius!=RADIUS||power!=40F||force!=.4D||!terminal(s)||!source(s.f,d))throw new Denied();
        s.invoked=true;s.raw=d;
        var result=stock.get();s.closed=result.size()==1&&result.getFirst()==s.f.t;return result;
    }
    public static boolean hurt(LivingEntity t,DamageSource d,float damage,BooleanSupplier stock){
        var s=SHOCK.get();if(s==null||s.raw!=d)return stock.getAsBoolean();var f=s.f;
        if(s.hurt||t!=f.t||damage!=40F||!terminal(s)||!source(f,d))return false;
        s.hurt=true;int old=t.invulnerableTime;boolean accepted=false;
        try{
            accepted=ScopedNativePegasusContactFrame.externalNonlethal(t,d,f.a,damage,()->terminal(s)&&source(f,d),stock);
            if(accepted&&!f.observed){f.observed=true;Combat.projectileOutcome(f.a,t,ID,true);}return accepted;
        }finally{if(!accepted&&identity(f.w,t)&&t.invulnerableTime==0)t.invulnerableTime=old;}
    }
    public static void nativePush(LivingEntity t,Vec3 at,double f,DamageSource d,Runnable stock){
        var s=SHOCK.get();if(s==null||s.raw!=d){stock.run();return;}
        if(s.pushing||!s.hurt||t!=s.f.t||!at.equals(s.at)||f!=.4D||!terminal(s))return;
        s.pushing=true;try{stock.run();}finally{s.pushing=false;}
    }
    public static boolean push(LivingEntity t,double x,double y,double z){
        var s=SHOCK.get();if(s==null||!s.pushing)return true;
        if(t!=s.f.t||s.pushed||x!=0D||y!=0D||z!=0D||!terminal(s))return false;
        var v=t.getDeltaMovement();
        if(!finite(v)||!loaded(s.f.w,t.getBoundingBox().expandTowards(v).inflate(1e-4)))return false;
        s.pushed=true;return true;
    }
    public static boolean mark(LivingEntity t,boolean value){
        var s=SHOCK.get();if(s==null||!s.pushing)return true;
        return t==s.f.t&&value&&s.pushed&&!s.marked&&terminal(s)&&(s.marked=true);
    }
    public static boolean terrain(StickyChargeEntity b){return !SHOTS.containsKey(b);}
    public static boolean blocked(DamageSource d){var s=SHOCK.get();return s!=null&&d!=null&&s.raw==d&&!ScopedNuclearProtection.clear(s.f.t);}

    private static void retire(Flow f,boolean fx){
        f.revoked=true;CASTS.remove(f.a,f);clear(f,f.remote);
        if(f.b!=null&&SHOTS.remove(f.b,f)&&!f.b.isRemoved()){
            if(fx&&f.b.level()==f.w&&loaded(f.w,f.b.getBoundingBox()))StickyChargeMagic.fizzle(f.w,f.b);else f.b.discard();
        }
    }
    static void sweep(ServerTickEvent.Post e){
        for(var f:List.copyOf(CASTS.values()))if(f.w.getServer()==e.getServer()){
            if(!f.armed){if(f.revoked||f.held==null||!held(f,f.held,f.originalKey,f.held.getDuration()))retire(f,true);continue;}
            if(f.detonated||!current(f)){retire(f,true);continue;}
            if(f.attached&&!f.attempted){if(!secondPress(f))retire(f,true);}
            else if(f.remote!=null&&f.remoteSlot!=null&&!held(f,f.remote,f.remoteSlot.index(),f.remote.getDuration()))retire(f,true);
        }
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:CASTS.values())if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:CASTS.values())if(e.getEntity()==f.a||e.getEntity()==f.t)f.revoked=true;
    }
    static void stop(ServerStoppedEvent e){for(var f:List.copyOf(CASTS.values()))if(f.w.getServer()==e.getServer())retire(f,false);}
}
