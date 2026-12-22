package dev.tensura.aci;

import net.minecraft.world.level.ClipContext;

import com.github.hvnbael.trnightmare.ability.magic.nuclear.NuclearMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareNuclearMagicConfig;
import com.github.hvnbael.trnightmare.util.damage.NightmareDamageTypes;
import com.github.hvnbael.trnightmare.entity.beam.DeathStreakEntity;
import com.github.hvnbael.trnightmare.entity.beam.GravityCollapseEntity;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.GreaterDaemonEntity;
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
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** The pinned native charge-1 Gravity Collapse body, from actual held formation through stock terminal supernova. */
public enum ScopedNuclearCollapse implements AciApi.Adapter {
    INPUT;
    public interface Woven {}
    public interface BodyState {
        LivingEntity aci$owner();
        ManasSkillInstance aci$skill();
        Supplier<DamageSource> aci$source();
        Object aci$hitter();
        List<?> aci$debris();
        float aci$damage();
    }
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.nuclear.GravityCollapseMagic";
    public static final String BODY="com.github.hvnbael.trnightmare.entity.beam.GravityCollapseEntity";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:gravity_collapse");
    private static final String CHARGE="GravityCollapseCharge",CORE="GravityCollapseCore";
    private static final int FIELD=40,PULL=20,COOLDOWN=40;
    private static final double COST=25000D,REACH=26D,SPEED=1.2D,FLY=64D;
    private static final float DAMAGE=187.5F,RADIUS=12F;
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final Map<Mob,Flow> STARTED=new IdentityHashMap<>();
    private static final Map<GravityCollapseEntity,Flow> BODIES=new IdentityHashMap<>();
    private static final ThreadLocal<Input> INPUT_SCOPE=new ThreadLocal<>();
    private static final ThreadLocal<Flow> TICK=new ThreadLocal<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final class Flow{
        final Mob a; final Zombie t; final ServerLevel w; final ManasSkillInstance i; final int key,chant; final long start;
        final CompoundTag charge=new CompoundTag();
        TickingSkill held;GravityCollapseEntity body;
        int last=-1;long launched=Long.MIN_VALUE;
        boolean revoked,armed,cooled,paid,reset,hit,terminal;DamageSource raw;int oldInv;
        Flow(Mob a,Zombie t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;
            w=(ServerLevel)a.level();chant=chant(a,i);start=w.getGameTime();}
    }
    private record Input(Flow f,int age,boolean release){}
    static ScopedNuclearCollapse adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.experimentalNuclearCollapse
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Magic&&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean config(){
        var C=ConfigRegistry.getConfig(NightmareNuclearMagicConfig.class);if(C==null||C.GravityCollapse==null)return false;var c=C.GravityCollapse;
        return c.castTime==14&&c.castTimeMastered==7&&c.castTimeAnnuled==7&&c.castTimeBoth==4
            &&c.daemonCastTime==10&&c.daemonCastTimeMastered==5&&c.daemonCastTimeAnnuled==5&&c.daemonCastTimeBoth==2
            &&c.magiculeCost==COST&&c.nuclearDamage==DAMAGE&&c.radiusPerLevel==RADIUS&&c.chargeTicksPerLevel==40&&c.maxChargeLevels==8
            &&c.projectileSpeed==SPEED&&c.projectileRange==FLY&&c.fieldTicks==FIELD&&c.collapseTicks==PULL
            &&c.crushForce==1.5D&&c.collapsePull==.45D&&c.barrierBypass==6F&&c.hitsAllies&&c.cooldown==COOLDOWN;
    }
    private static int chant(Mob a,ManasSkillInstance i){
        int n=((Magic)i.getSkill()).getCastingTime(i,a);
        return n==280||n==200||n==140||n==100||n==80||n==40?n:-1;
    }
    static boolean extended(AciApi.Adapter a,int n){return a==INPUT&&(n==201||n==281);}
    static boolean track(AciApi.Adapter a){return a==INPUT;}
    private static boolean vacant(ManasSkillInstance i){
        var n=i.getTag();return n==null||!n.contains(CORE)&&n.getInt(CHARGE)==0;
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean noGrief(ServerLevel w){
        return !TensuraGameRules.canSkillGrief(w)&&!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }
    private static boolean pair(Flow f){
        var a=f.a;var t=f.t;var w=f.w;var i=f.i;var book=SkillAPI.getSkillsFrom(a);
        return !f.revoked&&adapter(i)!=null&&config()&&noGrief(w)&&w.getDifficulty()!=Difficulty.HARD&&w.getServer().isSameThread()
            &&(a.getClass()==GoblinEntity.class||a.getClass()==GreaterDaemonEntity.class)
            &&t.getClass()==Zombie.class&&t.getType()==EntityType.ZOMBIE
            &&a.level()==w&&t.level()==w&&w.getEntity(a.getUUID())==a&&w.getEntity(t.getUUID())==t
            &&w.getEntity(a.getId())==a&&w.getEntity(t.getId())==t
            &&a.isAlive()&&t.isAlive()&&!a.isRemoved()&&!t.isRemoved()&&!a.isBaby()&&!t.isBaby()
            &&!a.isNoAi()&&!t.isNoAi()&&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()
            &&!a.isUsingItem()&&!a.isSleeping()&&!a.isInLiquid()&&!t.isInLiquid()&&!a.isShiftKeyDown()
            &&!t.isInvulnerable()&&t.isPickable()&&a.getTarget()==t&&t.getTarget()==a&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)&&!StockCastOwnership.blocksAci(a)
            &&!StockCastOwnership.blocksAci(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&w.players().stream().noneMatch(p->p.distanceToSqr(a)<64D*64D||p.distanceToSqr(t)<64D*64D)
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&!i.isToggled()&&i.getMastery()>=0D
            &&Double.isFinite(i.getMastery())&&i.canInteractSkill(a)&&vacant(i)
            &&book!=null&&book.getSkill(ID).orElse(null)==i&&NuclearMagic.hasNuclearMastery(a);
    }
    private static boolean budget(Flow f){
        var ex=TensuraStorages.getExistenceFrom(f.a);double cap=EnergyHelper.getMaxMagicule(f.a);
        return ex!=null&&Double.isFinite(cap)&&cap>0&&!f.a.hasInfiniteMaterials()&&Double.isFinite(ex.getMagicule())
            &&Double.isFinite(ex.getAura())&&ex.getMagicule()>=COST+Math.max(1D,cap*.1D)
            &&((Magic)f.i.getSkill()).getAuraCost(f.a,f.i,0)==0D
            &&((Magic)f.i.getSkill()).getMagiculeCost(f.a,f.i,0)==COST
            &&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0)&&chant(f.a,f.i)==f.chant;
    }
    private static boolean slot(Flow f){
        var r=TensuraStorages.getAbilityFrom(f.a);return r!=null&&r.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean held(Flow f,int age){
        var b=SkillAPI.getSkillsFrom(f.a);
        return f.held!=null&&b!=null&&b.getHeldSkills().size()==1&&b.getHeldSkills().stream().anyMatch(x->x==f.held)
            &&f.held.matches(f.i.getSkill(),0,f.key)&&f.held.getDuration()==age;
    }
    private static boolean saneRoom(Flow f,Vec3 x){
        var b=new AABB(x,x).inflate(20D,10D,20D);
        return loaded(f.w,b)&&f.w.getEntitiesOfClass(LivingEntity.class,b,e->e!=f.a&&e!=f.t&&e.isAlive()&&!e.isSpectator()).isEmpty();
    }
    private static boolean aimGeometry(Flow f,boolean choose){
        var a=f.a;var t=f.t;double d=a.distanceToSqr(t);
        if(d<36D||d>REACH*REACH||!a.onGround()||!t.onGround()||!a.hasLineOfSight(t)||!saneRoom(f,t.position()))return false;
        Vec3 center=t.getBoundingBox().getCenter();
        if(choose){a.lookAt(Anchor.EYES,center);a.setYHeadRot(a.getYRot());}
        Vec3 p=DeathStreakEntity.palmPosition(a,1F),dir=a.getLookAngle().normalize(),delta=center.subtract(p);
        double along=delta.dot(dir);
        if(along<3D||along>REACH||delta.subtract(dir.scale(along)).lengthSqr()>1.21D)return false;
        Vec3 end=p.add(dir.scale(along));
        return loaded(f.w,new AABB(p,end).inflate(2D))
            &&f.w.clip(new ClipContext(p,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()==HitResult.Type.MISS;
    }
    private static Flow scoped(Mob a,LivingEntity t,ManasSkillInstance i,int key){
        return t instanceof Zombie z&&a.level() instanceof ServerLevel?new Flow(a,z,i,key):null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return false;
        var f=STARTED.get(a);
        if(f!=null)return f.i==i&&pair(f)&&budget(f)&&f.chant>=0&&f.w.getGameTime()-f.start<=f.chant+4L;
        f=scoped(a,a.getTarget(),i,-1);
        return f!=null&&f.chant>=0&&pair(f)&&budget(f)&&!busy(a,f.t)&&a.distanceToSqr(f.t)>=36D&&a.distanceToSqr(f.t)<=REACH*REACH;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i))return false;
        var f=STARTED.get(a);return aimGeometry(f==null?scoped(a,t,i,-1):f,true);
    }
    private static boolean busy(Mob a,Zombie t){
        return BODIES.size()>=24||BODIES.values().stream().anyMatch(f->f.a==a||f.t==t)
            ||STARTED.values().stream().anyMatch(f->f.a==a||f.t==t)||!ScopedNightmareHybridStatus.availablePlain(null,t,MobEffects.MOVEMENT_SLOWDOWN);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){int c=chant(a,i);return c<0?-1:c+1;}
    public double range(Mob a,ManasSkillInstance i){return REACH;}
    public double priority(){return 81D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double ignored){return COST;}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(INPUT_SCOPE.get()!=null||STARTED.containsKey(a)||STARTED.size()>=24||!aim(a,t,i))return false;
        var f=scoped(a,t,i,key);var book=SkillAPI.getSkillsFrom(a);
        if(book==null||!book.getHeldSkills().isEmpty()||!slot(f)||!stock.getAsBoolean()||!pair(f)||!slot(f))return false;
        var records=book.getHeldSkills().stream().filter(x->x.matches(i.getSkill(),0,key)&&x.getDuration()==0).toList();
        if(records.size()!=1||book.getHeldSkills().size()!=1)return false;
        f.held=records.getFirst();STARTED.put(a,f);return true;
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int age,BooleanSupplier stock){
        var f=STARTED.get(a);
        if(INPUT_SCOPE.get()!=null||f==null||f.t!=t||f.i!=i||f.key!=key||age!=f.last+1||age>f.chant
            ||!held(f,age)||!slot(f)||!pair(f)||!budget(f)||!aimGeometry(f,true))return false;
        INPUT_SCOPE.set(new Input(f,age,false));
        try{
            if(!stock.getAsBoolean()||!pair(f)||f.charge.getInt(CHARGE)!=(age==f.chant?1:0))return false;
            if(age==f.chant&&(!exactBody(f)||f.body.isLaunched()||!storedBody(f)))return false;
            f.last=age;return true;
        }catch(Declined fail){return false;}finally{INPUT_SCOPE.remove();}
    }
    private static boolean storedBody(Flow f){return f.body!=null&&f.charge.hasUUID(CORE)&&f.charge.getUUID(CORE).equals(f.body.getUUID());}
    private static boolean exactBody(Flow f){
        var b=f.body;return b!=null&&!b.isRemoved()&&b.level()==f.w&&b.getOwnerClient()==f.a
            &&(Object)b instanceof BodyState access&&access.aci$owner()==f.a&&access.aci$hitter()==null&&access.aci$debris().isEmpty()
            &&(!b.isLaunched()||access.aci$skill()==f.i&&access.aci$source()!=null&&access.aci$damage()==DAMAGE)
            &&f.w.getEntity(b.getId())==b&&f.w.getEntity(b.getUUID())==b&&BODIES.get(b)==f;
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        var f=STARTED.get(a);if(INPUT_SCOPE.get()!=null||f==null||f.t!=t||f.i!=i||f.key!=key||f.last!=f.chant
            ||!held(f,f.chant+1)||!slot(f)||!pair(f)||!budget(f)||!aimGeometry(f,true)||!exactBody(f)||!storedBody(f)
            ||f.body.isLaunched()||f.charge.getInt(CHARGE)!=1)return false;
        INPUT_SCOPE.set(new Input(f,f.chant+1,true));
        try{
            stock.run();
            f.armed=f.paid&&f.cooled&&f.body.isLaunched()&&f.launched==f.w.getGameTime()&&exactBody(f)&&pair(f)
                &&slot(f)&&!f.charge.contains(CORE)&&f.charge.getInt(CHARGE)==0;
            return f.armed;
        }catch(Declined fail){return false;}finally{INPUT_SCOPE.remove();}
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=STARTED.get(a);if(f!=null&&(i==null||f.i==i)&&STARTED.remove(a,f)&&!f.armed)f.revoked=true;
    }
    public static CompoundTag nativeTag(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var x=INPUT_SCOPE.get();return x!=null&&x.f.i==i?x.f.charge:stock.get();
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var x=INPUT_SCOPE.get();if(x==null||x.f.a!=a)return stock.getAsBoolean();var f=x.f;
        if(!x.release||f.i!=i||m!=0||f.paid||!pair(f)||!slot(f)||!budget(f)||!exactBody(f)
            ||f.charge.contains(CORE)||f.charge.getInt(CHARGE)!=1)return true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-COST)<1e-6&&ep.getAura()==ap;
        return !f.paid||!pair(f)||!slot(f);
    }
    public static boolean inserted(Level w,Entity e,BooleanSupplier stock){
        var x=INPUT_SCOPE.get();if(x==null)return stock.getAsBoolean();var f=x.f;
        if(w!=f.w||x.release||x.age!=f.chant||f.charge.getInt(CHARGE)!=1||f.body!=null
            ||!(e instanceof GravityCollapseEntity b)||b.getClass()!=GravityCollapseEntity.class||!pair(f)||!slot(f)
            ||!aimGeometry(f,false)||!b.position().equals(DeathStreakEntity.palmPosition(f.a,1F)))throw new Declined();
        f.body=b;BODIES.put(b,f);
        if(!stock.getAsBoolean()||!exactBody(f))throw new Declined();
        return true;
    }
    public static void launch(GravityCollapseEntity b,Vec3 dir,double speed,double range,float damage,float r,int ft,int ct,
                              double crush,double pull,boolean allies,ManasSkillInstance i,Supplier<DamageSource> src,Runnable stock){
        var x=INPUT_SCOPE.get();if(x==null){stock.run();return;}var f=x.f;
        if(!x.release||!f.paid||f.body!=b||f.i!=i||f.launched!=Long.MIN_VALUE||!pair(f)||!slot(f)||!exactBody(f)
            ||b.isLaunched()||!dir.equals(f.a.getLookAngle())||speed!=SPEED||range!=FLY||damage!=DAMAGE||r!=RADIUS
            ||ft!=FIELD||ct!=PULL||crush!=1.5D||pull!=.45D||!allies||src==null||!aimGeometry(f,false))throw new Declined();
        stock.run();
        if(!b.isLaunched()||b.getCharge()!=1||b.getRadius()!=RADIUS||b.getFieldTicks()!=FIELD||b.getCollapseTicks()!=PULL)throw new Declined();
        f.launched=f.w.getGameTime();
    }
    public static void cooldown(ManasSkillInstance i,int seconds,int mode,Runnable stock){
        var x=INPUT_SCOPE.get();if(x==null||x.f.i!=i){stock.run();return;}var f=x.f;
        if(!x.release||!f.paid||!exactBody(f)||f.launched!=f.w.getGameTime()||f.cooled||seconds!=COOLDOWN||mode!=0
            ||!pair(f)||!slot(f))throw new Declined();
        stock.run();f.cooled=i.onCoolDown(0);
    }
    private static boolean local(Flow f){
        var b=f.body;if(!pair(f)||!exactBody(f)||!saneRoom(f,b.position()))return false;
        if(!b.isLaunched())return !f.armed&&STARTED.get(f.a)==f&&f.w.getGameTime()-f.start<=f.chant+3L;
        return f.armed&&f.launched!=Long.MIN_VALUE&&f.w.getGameTime()-f.launched<=201L
            &&b.getCharge()==1&&b.getRadius()==RADIUS&&b.getFieldTicks()==FIELD&&b.getCollapseTicks()==PULL
            &&b.position().distanceToSqr(f.t.position())<=32D*32D;
    }
    public static void nativeTick(GravityCollapseEntity b,Runnable stock){
        var f=BODIES.get(b);if(f==null){stock.run();return;}
        if(TICK.get()!=null||!local(f)){f.revoked=true;b.discard();return;}
        TICK.set(f);
        try{stock.run();}
        finally{
            TICK.remove();
            if(f.reset&&!f.terminal&&f.t.invulnerableTime==0){f.t.invulnerableTime=f.oldInv;f.reset=false;}
            if(f.revoked&&!b.isRemoved())b.discard();
        }
    }
    public static void removed(GravityCollapseEntity b){
        var f=BODIES.remove(b);if(f!=null){f.revoked=true;ScopedNightmareHybridStatus.revoke(f);}
    }
    private static Flow tickFlow(GravityCollapseEntity b){var f=TICK.get();return f!=null&&f.body==b?f:null;}
    public static <E extends Entity> List<E> roster(GravityCollapseEntity b,ServerLevel w,AABB box,boolean fly,List<E> nativeList){
        var f=tickFlow(b);if(f==null)return BODIES.containsKey(b)?List.of():nativeList;
        if(w!=f.w||!local(f)||!loaded(w,box)||fly&&nativeList.stream().anyMatch(e->e!=f.t)){
            f.revoked=true;return List.of();
        }
        return nativeList.stream().filter(e->e==f.t).limit(1).toList();
    }
    private static int stage(Flow f){return f.body.tickCount-f.body.getImpactAt();}
    public static boolean move(GravityCollapseEntity b,Entity e,boolean pull){
        var f=tickFlow(b);if(f==null)return !BODIES.containsKey(b);
        return e==f.t&&local(f)&&f.body.hasImpacted()&&stage(f)>=0
            &&(pull?stage(f)>=FIELD&&stage(f)<FIELD+PULL:stage(f)<FIELD);
    }
    public static boolean vector(GravityCollapseEntity b,Entity e,boolean pull,Vec3 v){
        var f=tickFlow(b);if(f==null)return !BODIES.containsKey(b);
        if(!move(b,e,pull)||v==null||!Double.isFinite(v.x)||!Double.isFinite(v.y)||!Double.isFinite(v.z)){f.revoked=true;return false;}
        var swept=e.getBoundingBox().expandTowards(v).inflate(1.e-4D);
        if(!loaded(f.w,swept)||!f.w.getEntities(e,swept,z->z!=f.a&&z!=b&&z.isAlive()&&z.canBeCollidedWith()).isEmpty()){
            f.revoked=true;return false;
        }
        return true; // Ordinary collisions with the actual loaded floor remain native.
    }
    public static boolean slow(GravityCollapseEntity b,LivingEntity e,MobEffectInstance s,BooleanSupplier stock){
        var f=tickFlow(b);if(f==null)return !BODIES.containsKey(b)&&stock.getAsBoolean();
        if(!move(b,e,false)||!s.is(MobEffects.MOVEMENT_SLOWDOWN))return false;
        return ScopedNightmareHybridStatus.collapseSlow(f,e,s,()->!f.terminal&&local(f)&&stage(f)<FIELD+5,stock);
    }
    public static boolean terrain(GravityCollapseEntity b){
        var f=BODIES.get(b);if(f==null)return true;
        if(!noGrief(f.w))f.revoked=true;
        return false; // The pinned both-gamerules-off branch has no debris or crater.
    }
    public static boolean terminalReset(GravityCollapseEntity b,LivingEntity t,int n){
        var f=tickFlow(b);if(f==null)return !BODIES.containsKey(b);
        if(n!=0||f.reset||f.terminal||t!=f.t||!local(f)||!ScopedNuclearProtection.clear(t)||!b.hasImpacted()||stage(f)!=FIELD+PULL)return false;
        f.oldInv=t.invulnerableTime;f.reset=true;return true;
    }
    public static Object terminalSource(GravityCollapseEntity b,Object supplier,Object raw){
        var f=tickFlow(b);
        if(f!=null&&f.reset&&!f.terminal&&f.raw==null&&local(f)&&stage(f)==FIELD+PULL
            &&supplier==((BodyState)(Object)b).aci$source()&&raw instanceof DamageSource d)f.raw=d;
        return raw;
    }
    public static boolean blockedNuclear(DamageSource d){
        var f=TICK.get();
        if(f==null||!f.terminal||f.raw==null||f.raw!=d)return false;
        f.revoked=true;return true;
    }
    public static boolean terminalHurt(GravityCollapseEntity b,LivingEntity t,DamageSource d,float n,BooleanSupplier stock){
        var f=tickFlow(b);if(f==null)return !BODIES.containsKey(b)&&stock.getAsBoolean();
        if(!f.reset||f.terminal||!local(f)||t!=f.t||!ScopedNuclearProtection.clear(t)||stage(f)!=FIELD+PULL||n!=DAMAGE||d==null||d!=f.raw
            ||d.getEntity()!=f.a||d.getDirectEntity()!=f.a||!d.is(NightmareDamageTypes.NUCLEAR)
            ||!(d instanceof TensuraDamageSource src)||src.tensura$getAbilityInstance()!=f.i||src.tensura$getAbilityMode()!=0
            ||src.tensura$getBarrierBypassLevel()!=6F||!src.tensura$isDodgeBypass())return false;
        f.terminal=true;
        f.hit=ScopedNativePegasusContactFrame.external(t,d,f.a,n,
            ()->tickFlow(b)==f&&local(f)&&t==f.t&&stage(f)==FIELD+PULL&&d==f.raw&&ScopedNuclearProtection.clear(t),stock);
        Combat.projectileOutcome(f.a,f.t,ID,f.hit);
        return f.hit;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:active(w.getServer()))if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t
            ||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:active(w.getServer()))if(e.getEntity()==f.a||e.getEntity()==f.t)f.revoked=true;
        if(e.getEntity() instanceof GravityCollapseEntity b)removed(b);
    }
    private static Set<Flow> active(net.minecraft.server.MinecraftServer server){
        var s=new HashSet<Flow>();for(var f:STARTED.values())if(f.w.getServer()==server)s.add(f);
        for(var f:BODIES.values())if(f.w.getServer()==server)s.add(f);return s;
    }
    static void sweep(ServerTickEvent.Post e){
        for(var f:active(e.getServer())){
            if(!f.armed&&(f.revoked||f.w.getGameTime()-f.start>f.chant+4L||!pair(f)))finish(f.a,f.i);
            if(f.body!=null&&!local(f)){if(!f.body.isRemoved())f.body.discard();else removed(f.body);}
        }
    }
    static void stop(ServerStoppedEvent e){
        STARTED.values().removeIf(f->f.w.getServer()==e.getServer());
        BODIES.values().removeIf(f->f.w.getServer()==e.getServer());
    }
}

