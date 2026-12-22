package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.nuclear.GrandFlameArray;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareNuclearMagicConfig;
import com.github.hvnbael.trnightmare.entity.projectile.NuclearFlameProjectile;
import com.github.hvnbael.trnightmare.entity.mysticism.NuclearFlameEffectEntity;
import com.github.hvnbael.trnightmare.util.damage.NightmareDamageTypes;
import com.github.hvnbael.trnightmare.registry.entity.NightmareEntityTypes;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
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
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** A native charged shot and genuine separate early release; never the stock broad parent impact/array route. */
public enum ScopedNuclearFlame implements AciApi.Adapter {
    INPUT;
    public static final String SKILL="com.github.hvnbael.trnightmare.ability.magic.nuclear.NuclearFlameMagic";
    public static final String SHOT="com.github.hvnbael.trnightmare.entity.projectile.NuclearFlameProjectile";
    public static final String CHILD="com.github.hvnbael.trnightmare.entity.mysticism.NuclearFlameEffectEntity";
    public interface Woven {}
    public interface EffectState {
        LivingEntity aci$owner();
        DamageSource aci$source();
        float aci$damage();
        float aci$radius();
        int aci$life();
        boolean aci$didPulse();
    }
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:nuclear_flame");
    private static final String CHARGE="Charge",FLAME="flame";
    private static final double COST=15000D, REACH=15D;
    private static final float SIZE=3F,RADIUS=16F,DAMAGE=125F,SPEED=1.5F;
    private static final int LIFE=70;
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private enum Phase{PRESS, HOLD, LAUNCH, EARLY_PRESS, EARLY_RELEASE}
    private static final class Flow {
        final Mob a;final Zombie t;final ServerLevel w;final ManasSkillInstance i;final int key,chant;final long began;
        final CompoundTag state=new CompoundTag();
        TickingSkill held;
        NuclearFlameProjectile shot;
        NuclearFlameEffectEntity child;
        DamageSource raw;
        Vec3 flightPos;
        long launchTick=-1,flightTick=-1,childTick=-1;
        int last=-1;
        boolean paid,armed,attempted,committed,revoked,hitAttempt;
        Flow(Mob a,Zombie t,ManasSkillInstance i,int key){
            this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();chant=chant(a,i);began=w.getGameTime();
        }
    }
    private static final class Native {
        final Flow f;final Phase phase;final int key,age;
        boolean pressed,registered,releasing,provider,payment;
        TickingSkill early,record;
        Native(Flow f,Phase phase,int key,int age){this.f=f;this.phase=phase;this.key=key;this.age=age;}
    }
    private static final class Flight {
        final Flow f;final Vec3 before,velocity;final int age;
        boolean scanned,clipped;
        Flight(Flow f){this.f=f;before=f.shot.position();velocity=f.shot.getDeltaMovement();age=f.shot.getAge();}
    }
    private static final Map<Mob,Flow> STARTED=new IdentityHashMap<>();
    private static final Map<NuclearFlameProjectile,Flow> PARENTS=new IdentityHashMap<>();
    private static final Map<NuclearFlameEffectEntity,Flow> CHILDREN=new IdentityHashMap<>();
    private static final ThreadLocal<Native> NATIVE=new ThreadLocal<>();
    private static final ThreadLocal<Flight> FLYING=new ThreadLocal<>();
    private static final ThreadLocal<Flow> PULSE=new ThreadLocal<>();

    static ScopedNuclearFlame adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.experimentalNuclearFlame
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==2
            &&i.getSkill() instanceof Magic&&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(SKILL)?INPUT:null;
    }
    private static boolean cfg(){
        var root=ConfigRegistry.getConfig(NightmareNuclearMagicConfig.class);if(root==null||root.NuclearFlame==null)return false;
        var c=root.NuclearFlame;
        return c.castTime==14&&c.castTimeMastered==7&&c.castTimeAnnuled==7&&c.castTimeBoth==4
            &&c.daemonCastTime==10&&c.daemonCastTimeMastered==5&&c.daemonCastTimeAnnuled==5&&c.daemonCastTimeBoth==2
            &&c.magiculeCost==COST&&c.nuclearDamage==DAMAGE&&c.chargeTicksPerLevel==40&&c.maxChargeLevels==8&&c.explosionRadius==5F;
    }
    private static int chant(Mob a,ManasSkillInstance i){
        int n=((Magic)i.getSkill()).getCastingTime(i,a);return n==280||n==200||n==140||n==100||n==80||n==40?n:-1;
    }
    static boolean extended(AciApi.Adapter a,int n){return a==INPUT&&(n==201||n==281);}
    private static boolean idleTag(ManasSkillInstance i){
        var n=i.getTag();return n==null||!n.contains(FLAME)&&n.getInt(CHARGE)==0;
    }
    private static boolean bothRules(ServerLevel w){
        return !TensuraGameRules.canSkillGrief(w)&&!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }
    private static boolean address(ServerLevel w,Entity e){
        return e!=null&&!e.isRemoved()&&e.level()==w&&w.getEntity(e.getUUID())==e&&w.getEntity(e.getId())==e;
    }
    private static boolean pair(Flow f){
        var a=f.a;var t=f.t;var w=f.w;var i=f.i;var b=SkillAPI.getSkillsFrom(a);
        return !f.revoked&&adapter(i)!=null&&cfg()&&bothRules(w)&&w.getServer().isSameThread()&&w.getDifficulty()!=Difficulty.HARD
            &&(a.getClass()==GoblinEntity.class||a.getClass()==GreaterDaemonEntity.class)
            &&t.getClass()==Zombie.class&&t.getType()==EntityType.ZOMBIE&&address(w,a)&&address(w,t)
            &&a.isAlive()&&t.isAlive()&&!a.isBaby()&&!t.isBaby()&&!a.isNoAi()&&!t.isNoAi()
            &&!a.isPassenger()&&!a.isVehicle()&&!t.isPassenger()&&!t.isVehicle()&&!t.isInvulnerable()&&t.isPickable()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()
            &&a.getTarget()==t&&t.getTarget()==a&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&a.hasLineOfSight(t)
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)&&!StockCastOwnership.blocksAci(a)
            &&!StockCastOwnership.blocksAci(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&w.players().stream().noneMatch(p->p.distanceToSqr(a)<64D*64D||p.distanceToSqr(t)<64D*64D)
            &&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()&&!i.isToggled()&&i.getMastery()>=0D
            &&Double.isFinite(i.getMastery())&&i.canInteractSkill(a)&&idleTag(i)&&b!=null&&b.getSkill(ID).orElse(null)==i;
    }
    private static boolean funds(Flow f){
        var ep=TensuraStorages.getExistenceFrom(f.a);var spell=(Magic)f.i.getSkill();double max=EnergyHelper.getMaxMagicule(f.a);
        return ep!=null&&!f.a.hasInfiniteMaterials()&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())
            &&Double.isFinite(ep.getAura())&&ep.getMagicule()>=COST+Math.max(1D,max*.1D)
            &&spell.getMagiculeCost(f.a,f.i,0)==COST&&spell.getAuraCost(f.a,f.i,0)==0D
            &&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0)&&chant(f.a,f.i)==f.chant;
    }
    private static boolean finite(Vec3 x){return x!=null&&Double.isFinite(x.x)&&Double.isFinite(x.y)&&Double.isFinite(x.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean air(ServerLevel w,AABB box){
        if(!loaded(w,box)||box.getXsize()>8D||box.getYsize()>8D||box.getZsize()>8D)return false;
        for(var p:BlockPos.betweenClosed(BlockPos.containing(box.minX,box.minY,box.minZ),
                                        BlockPos.containing(box.maxX,box.maxY,box.maxZ))){
            if(!w.getBlockState(p).isAir()||!w.getFluidState(p).isEmpty())return false;
        }
        return true;
    }
    private static Vec3 origin(Flow f,float actualHeight){
        return GrandFlameArray.chargePoint(f.a.getEyePosition(),f.a.getLookAngle(),f.a.getBbHeight()/1.8F)
            .subtract(0,actualHeight*.5D,0);
    }
    private static boolean aim(Flow f,boolean turn){
        double d=f.a.distanceToSqr(f.t);
        if(!f.a.onGround()||!f.t.onGround()||d<30.25D||d>REACH*REACH||!pair(f))return false;
        if(turn){f.a.lookAt(Anchor.EYES,f.t.getBoundingBox().getCenter());f.a.setYHeadRot(f.a.getYRot());}
        var o=origin(f,SIZE);var dir=f.a.getLookAngle();var v=dir.scale(SPEED);
        if(!finite(o)||!finite(v)||Math.abs(v.lengthSqr()-SPEED*SPEED)>1e-5)return false;
        var box=new AABB(o.x-1.5D,o.y,o.z-1.5D,o.x+1.5D,o.y+SIZE,o.z+1.5D).expandTowards(v);
        return air(f.w,box.inflate(.05D))&&f.w.getEntities(f.a,box.inflate(.5D),e->e.isAlive()&&e.isPickable()).isEmpty()
            &&f.t.getBoundingBox().getCenter().distanceToSqr(o.add(v))<=14D*14D;
    }
    private static Flow draft(Mob a,LivingEntity t,ManasSkillInstance i,int key){
        return t instanceof Zombie z&&a.level() instanceof ServerLevel?new Flow(a,z,i,key):null;
    }
    private static boolean occupied(Flow f){
        return PARENTS.size()>=24||CHILDREN.size()>=24||PARENTS.values().stream().anyMatch(p->p.a==f.a||p.t==f.t)
            ||CHILDREN.values().stream().anyMatch(p->!p.hitAttempt&&(p.a==f.a||p.t==f.t));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return false;
        var f=STARTED.get(a);
        if(f!=null)return f.i==i&&pair(f)&&funds(f)&&f.w.getGameTime()-f.began<=f.chant+4L;
        f=draft(a,a.getTarget(),i,-1);
        return f!=null&&f.chant>=0&&f.a.distanceToSqr(f.t)>=30.25D&&f.a.distanceToSqr(f.t)<=REACH*REACH
            &&pair(f)&&funds(f)&&!occupied(f);
    }
    private static boolean windupAim(Flow f){
        if(!pair(f)||f.a.distanceToSqr(f.t)>REACH*REACH)return false;
        f.a.lookAt(Anchor.EYES,f.t.getBoundingBox().getCenter());f.a.setYHeadRot(f.a.getYRot());
        return true;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(t!=a.getTarget()||!candidate(a,i))return false;
        var f=STARTED.get(a);
        return f==null?aim(draft(a,t,i,-1),true):f.last==f.chant?aim(f,true):windupAim(f);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){int c=chant(a,i);return c<0?-1:c+1;}
    public double range(Mob a,ManasSkillInstance i){return REACH;}
    public double priority(){return 78D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double ignored){return COST;}

    private static boolean slot(Flow f,int k){
        var slots=TensuraStorages.getAbilityFrom(f.a);return slots!=null&&slots.isAbilityInActivePreset(k,f.i.getSkill(),0);
    }
    private static boolean held(Flow f,TickingSkill held,int key,int age){
        var b=SkillAPI.getSkillsFrom(f.a);return b!=null&&held!=null&&b.getHeldSkills().size()==1&&b.getHeldSkills().contains(held)
            &&held.matches(f.i.getSkill(),0,key)&&held.getDuration()==age;
    }
    private static void clearExact(Flow f,TickingSkill owned){
        var b=SkillAPI.getSkillsFrom(f.a);
        if(owned!=null&&b!=null&&b.getHeldSkills().remove(owned))
            f.i.getSkill().removeAttributeModifiers(f.i,f.a,0);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(NATIVE.get()!=null||STARTED.containsKey(a)||STARTED.size()>=24||!aim(a,t,i))return false;
        var f=draft(a,t,i,key);var b=SkillAPI.getSkillsFrom(a);
        if(b==null||!b.getHeldSkills().isEmpty()||!slot(f,key))return false;
        var n=new Native(f,Phase.PRESS,key,0);NATIVE.set(n);
        try{
            if(!stock.getAsBoolean()||!n.pressed||!n.registered||!pair(f)||!slot(f,key))return false;
            if(!held(f,n.record,key,0))return false;
            f.held=n.record;STARTED.put(a,f);return true;
        }catch(Declined fail){return false;}finally{
            NATIVE.remove();if(STARTED.get(a)!=f)clearExact(f,n.record);
        }
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int age,BooleanSupplier stock){
        var f=STARTED.get(a);
        if(NATIVE.get()!=null||f==null||f.t!=t||f.i!=i||f.key!=key||age!=f.last+1||age>f.chant
            ||!held(f,f.held,key,age)||!slot(f,key)||!funds(f)||!windupAim(f))return false;
        NATIVE.set(new Native(f,Phase.HOLD,key,age));
        try{
            if(!stock.getAsBoolean()||!pair(f)||f.state.getInt(CHARGE)!=(age==f.chant?1:0)||f.state.contains(FLAME))return false;
            f.last=age;return true;
        }catch(Declined fail){return false;}finally{NATIVE.remove();}
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        var f=STARTED.get(a);if(NATIVE.get()!=null||f==null||f.t!=t||f.i!=i||f.key!=key||f.last!=f.chant
            ||!held(f,f.held,key,f.chant+1)||!slot(f,key)||!funds(f)||!aim(f,true)||occupied(f)
            ||f.state.contains(FLAME)||f.state.getInt(CHARGE)!=1)return false;
        var n=new Native(f,Phase.LAUNCH,key,f.chant+1);NATIVE.set(n);
        try{
            stock.run();
            f.armed=n.releasing&&n.provider&&n.payment&&f.paid&&parent(f)&&f.shot.getAge()==0
                &&stored(f)&&f.state.getInt(CHARGE)==0&&!i.onCoolDown(0)&&pair(f)&&slot(f,key);
            return f.armed;
        }catch(Declined fail){return false;}finally{NATIVE.remove();if(!f.armed)f.revoked=true;}
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=STARTED.get(a);if(f!=null&&(i==null||f.i==i)&&STARTED.remove(a,f)&&!f.armed)f.revoked=true;
    }
    public static CompoundTag customTag(ManasSkillInstance i,Supplier<CompoundTag> stock){
        var n=NATIVE.get();return n!=null&&n.f.i==i?n.f.state:stock.get();
    }
    public static boolean canActivate(ManasSkillInstance i,LivingEntity a,int m,BooleanSupplier stock){
        var n=NATIVE.get();if(n==null||n.f.a!=a)return stock.getAsBoolean();
        return n.f.i==i&&m==0&&pair(n.f)&&slot(n.f,n.key)&&stock.getAsBoolean();
    }
    public static void pressInput(ManasSkillInstance i,LivingEntity a,int key,int m,Runnable stock){
        var n=NATIVE.get();if(n==null||n.f.a!=a){stock.run();return;}
        if((n.phase!=Phase.PRESS&&n.phase!=Phase.EARLY_PRESS)||n.pressed||n.f.i!=i||n.key!=key||m!=0
            ||!pair(n.f)||!slot(n.f,key))throw new Declined();
        n.pressed=true;stock.run();
    }
    public static void registerInput(LivingEntity a,ManasSkill skill,int m,int key,Runnable stock){
        var n=NATIVE.get();if(n==null||n.f.a!=a){stock.run();return;}
        if((n.phase!=Phase.PRESS&&n.phase!=Phase.EARLY_PRESS)||!n.pressed||n.registered||n.f.i.getSkill()!=skill
            ||key!=n.key||m!=0||!pair(n.f)||!slot(n.f,key))throw new Declined();
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null||!book.getHeldSkills().isEmpty())throw new Declined();
        n.registered=true;stock.run();
        // Native add returns before generic dirty notification. Capture only its new exact object.
        var staged=book.getHeldSkills().stream().filter(x->x.matches(skill,m,key)&&x.getDuration()==0).toList();
        if(staged.size()!=1)throw new Declined();
        n.record=staged.getFirst();
    }
    public static void storageRelease(ManasSkillInstance i,LivingEntity a,int age,int key,int m,Runnable stock){
        var n=NATIVE.get();if(n==null||n.f.a!=a){stock.run();return;}
        if((n.phase!=Phase.LAUNCH&&n.phase!=Phase.EARLY_RELEASE)||n.f.i!=i||n.releasing||n.key!=key||m!=0||n.age!=age
            ||!pair(n.f)||!slot(n.f,key)||!held(n.f,n.phase==Phase.LAUNCH?n.f.held:n.early,key,age))throw new Declined();
        n.releasing=true;stock.run();
    }
    public static void providerRelease(ManasSkillInstance i,LivingEntity a,int age,int key,int m,Runnable stock){
        var n=NATIVE.get();if(n==null||n.f.a!=a){stock.run();return;}
        if(!n.releasing||n.provider||n.f.i!=i||n.key!=key||m!=0||n.age!=age||!pair(n.f)||!slot(n.f,key)
            ||n.phase==Phase.EARLY_RELEASE&&(age!=0||chant(n.f.a,i)<=0||!earlyCurrent(n.f)))throw new Declined();
        n.provider=true;stock.run();
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var n=NATIVE.get();if(n==null||n.f.a!=a)return stock.getAsBoolean();var f=n.f;
        if(n.phase==Phase.EARLY_RELEASE){n.payment=true;return true;}
        if(n.phase!=Phase.LAUNCH||!n.provider||n.payment||f.i!=i||m!=0||!pair(f)||!slot(f,n.key)
            ||!funds(f)||!aim(f,false)||f.state.contains(FLAME)||f.state.getInt(CHARGE)!=1)return true;
        n.payment=true;var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-COST)<1e-6&&ep.getAura()==ap;
        return !f.paid||!pair(f)||!slot(f,n.key);
    }
    private static boolean payload(NuclearFlameProjectile b,Flow f){
        var i=b.getSkill();
        return b.getType()==NightmareEntityTypes.NUCLEAR_FLAME.get()&&b.getOwner()==f.a&&b.level()==f.w
            &&b.getCharge()==1&&b.getSize()==SIZE&&b.getBbWidth()==SIZE&&b.getBbHeight()==SIZE&&b.getDamage()==DAMAGE
            &&b.getStoredDamage()==DAMAGE&&b.getStoredRadius()==RADIUS&&b.getExplosionRadius()==RADIUS&&b.getHitRadius()==RADIUS
            &&b.getSpeed()==SPEED&&b.getBurnTicks()==100&&b.getDelayTick()==0&&b.isNoGravity()&&b.getMode()==0
            &&b.getMpCost()==COST&&b.getApCost()==0D&&i!=null&&ID.equals(i.getSkillId())&&i.getSkill()==f.i.getSkill();
    }
    private static boolean parent(Flow f){
        return f.shot!=null&&address(f.w,f.shot)&&PARENTS.get(f.shot)==f&&payload(f.shot,f)&&!f.shot.hasHit();
    }
    private static boolean stored(Flow f){
        return f.shot!=null&&f.state.hasUUID(FLAME)&&f.state.getUUID(FLAME).equals(f.shot.getUUID());
    }
    public static boolean spawnParent(ServerLevel w,Entity e,BooleanSupplier stock){
        var n=NATIVE.get();if(n==null)return stock.getAsBoolean();var f=n.f;
        if(n.phase!=Phase.LAUNCH||!n.provider||!f.paid||w!=f.w||f.shot!=null||!(e instanceof NuclearFlameProjectile b)
            ||b.getClass()!=NuclearFlameProjectile.class||!pair(f)||!slot(f,n.key)||!aim(f,false)||!payload(b,f)||b.getAge()!=0
            ||!b.position().equals(origin(f,b.getBbHeight()))||!b.getDeltaMovement().equals(f.a.getLookAngle().scale(SPEED)))throw new Declined();
        f.shot=b;f.launchTick=w.getGameTime();PARENTS.put(b,f);
        if(!stock.getAsBoolean()||!parent(f))throw new Declined();
        return true;
    }
    public static boolean ownedParent(Entity p){return p instanceof NuclearFlameProjectile b&&PARENTS.containsKey(b);}
    public static boolean ownedBody(Entity p){return ownedParent(p)||p instanceof NuclearFlameEffectEntity b&&CHILDREN.containsKey(b);}
    public static void fly(NuclearFlameProjectile b,Runnable stock){
        var f=PARENTS.get(b);if(f==null){stock.run();return;}
        var h=new Flight(f);var next=h.before.add(h.velocity);
        if(FLYING.get()!=null||!f.armed||!pair(f)||!stored(f)||!parent(f)||!finite(next)||h.age!=0
            ||Math.abs(h.velocity.lengthSqr()-SPEED*SPEED)>1e-5||f.w.getGameTime()-f.launchTick>2L
            ||!air(f.w,b.getBoundingBox().expandTowards(h.velocity).inflate(.05D))){
            f.revoked=true;b.discard();return;
        }
        FLYING.set(h);
        try{
            stock.run();
            if(!h.scanned||!h.clipped||!parent(f)||!pair(f)||b.getAge()!=1||b.position().distanceToSqr(next)>1e-10
                ||b.position().distanceToSqr(h.before)<2D)throw new Declined();
            f.flightPos=b.position();f.flightTick=f.w.getGameTime();
        }catch(Declined fail){f.revoked=true;if(!b.isRemoved())b.discard();}
        finally{FLYING.remove();}
    }
    public static List<Entity> flightEntities(Entity body,Level w,AABB box,Supplier<List<Entity>> stock){
        if(!ownedParent(body))return stock.get();var h=FLYING.get();
        if(h==null||h.f.shot!=body||h.scanned||w!=h.f.w||!pair(h.f)||!loaded(h.f.w,box))throw new Declined();
        var result=stock.get();if(!result.isEmpty())throw new Declined();h.scanned=true;return result;
    }
    public static BlockHitResult flightClip(Entity body,Level w,ClipContext c,Supplier<BlockHitResult> stock){
        if(!ownedParent(body))return stock.get();var h=FLYING.get();
        if(h==null||h.f.shot!=body||!h.scanned||h.clipped||w!=h.f.w||!pair(h.f))throw new Declined();
        var result=stock.get();if(result.getType()!=HitResult.Type.MISS)throw new Declined();h.clipped=true;return result;
    }
    private static boolean earlyCurrent(Flow f){
        return f.armed&&pair(f)&&parent(f)&&stored(f)&&f.state.getInt(CHARGE)==0&&f.flightTick==f.w.getGameTime()
            &&f.flightPos!=null&&f.shot.position().equals(f.flightPos)&&f.shot.getAge()==1
            &&f.t.getBoundingBox().getCenter().distanceToSqr(f.flightPos)<=14D*14D&&f.a.distanceToSqr(f.t)<=REACH*REACH
            &&f.i.canActivateSkill(f.a,0)&&!f.i.onCoolDown(0)&&chant(f.a,f.i)>0
            &&loaded(f.w,f.shot.getBoundingBox().inflate(RADIUS+1D));
    }
    private static boolean early(Flow f){
        if(f.attempted||NATIVE.get()!=null||!earlyCurrent(f))return false;
        f.attempted=true;var book=SkillAPI.getSkillsFrom(f.a);var s=NativeSlot.choose(f.a,f.i,0,true);
        if(book==null||!book.getHeldSkills().isEmpty()||s==null||!s.temporary())return false;
        return s.perform(f.a,f.i,0,()->{
            if(!earlyCurrent(f)||!slot(f,s.index())||!book.getHeldSkills().isEmpty())return false;
            var ep=TensuraStorages.getExistenceFrom(f.a);if(ep==null)return false;
            double mp=ep.getMagicule(),ap=ep.getAura(),mastery=f.i.getMastery();
            if(!Double.isFinite(mp)||!Double.isFinite(ap))return false;
            var press=new Native(f,Phase.EARLY_PRESS,s.index(),0);TickingSkill owned=null;NATIVE.set(press);
            try{
                if(!book.startHoldSkill(f.i,s.index(),0)||!press.pressed||!press.registered)return false;
                owned=press.record;
                if(!held(f,owned,s.index(),0)||!earlyCurrent(f)||!slot(f,s.index()))return false;
                var end=new Native(f,Phase.EARLY_RELEASE,s.index(),0);end.early=owned;NATIVE.set(end);
                // Ordinary valid release: native activation is NOT forced, and the real held key's age is zero.
                book.handleSkillRelease(f.i,s.index(),0,false);
                f.committed=end.releasing&&end.provider&&!end.payment&&f.raw!=null&&f.child!=null&&child(f)
                    &&f.shot.isRemoved()&&!stored(f)&&f.state.getInt(CHARGE)==0&&!book.getHeldSkills().contains(owned)
                    &&!f.i.onCoolDown(0)&&slot(f,s.index())&&pair(f)&&TensuraStorages.getExistenceFrom(f.a)==ep
                    &&ep.getMagicule()==mp&&ep.getAura()==ap&&f.i.getMastery()==mastery;
                return f.committed;
            }catch(Declined fail){return false;}finally{
                NATIVE.remove();
                clearExact(f,press.record);
            }
        });
    }
    private static boolean raw(Flow f,DamageSource d){
        return d!=null&&d.getEntity()==f.a&&d.getDirectEntity()==f.a&&d.is(NightmareDamageTypes.NUCLEAR)
            &&d instanceof TensuraDamageSource s&&s.tensura$getAbilityInstance()==f.i&&s.tensura$getAbilityMode()==0
            &&s.tensura$getMagiculeCost()==COST&&s.tensura$getAuraCost()==0D;
    }
    public static void detonate(NuclearFlameProjectile b,DamageSource d,Runnable stock){
        var n=NATIVE.get();var f=PARENTS.get(b);
        if(f==null){if(n!=null&&n.phase==Phase.EARLY_RELEASE)throw new Declined();stock.run();return;}
        if(n==null||n.f!=f||n.phase!=Phase.EARLY_RELEASE||!n.provider||!f.attempted||f.raw!=null||!pair(f)||!parent(f)
            ||f.state.contains(FLAME)||!raw(f,d)||f.flightTick!=f.w.getGameTime()||!slot(f,n.key))throw new Declined();
        f.raw=d;stock.run();if(f.child==null||!b.isRemoved())throw new Declined();
    }
    public static void effect(NuclearFlameProjectile b,DamageSource d,Runnable stock){
        var f=PARENTS.get(b);if(f==null){stock.run();return;}var n=NATIVE.get();
        if(n==null||n.f!=f||n.phase!=Phase.EARLY_RELEASE||!n.provider||!b.hasHit()||f.raw!=d||f.child!=null
            ||!address(f.w,b)||!pair(f)||!slot(f,n.key)||!raw(f,d))return;
        stock.run();
    }
    private static boolean child(Flow f){
        var b=f.child;return b!=null&&address(f.w,b)&&CHILDREN.get(b)==f&&shape(f,b);
    }
    private static boolean shape(Flow f,NuclearFlameEffectEntity b){
        return b.getType()==NightmareEntityTypes.NUCLEAR_FLAME_EFFECT.get()&&(Object)b instanceof EffectState s&&s.aci$owner()==f.a&&s.aci$source()==f.raw&&s.aci$damage()==DAMAGE
            &&s.aci$radius()==RADIUS&&s.aci$life()==LIFE&&b.position().equals(f.flightPos)
            &&b.level()==f.w&&f.raw!=null&&raw(f,f.raw);
    }
    public static boolean spawnChild(NuclearFlameProjectile b,Level w,Entity e,BooleanSupplier stock){
        var f=PARENTS.get(b);if(f==null)return stock.getAsBoolean();var n=NATIVE.get();
        if(n==null||n.f!=f||n.phase!=Phase.EARLY_RELEASE||!n.provider||f.child!=null||w!=f.w||!b.hasHit()
            ||!pair(f)||!slot(f,n.key)||!(e instanceof NuclearFlameEffectEntity v)||v.getClass()!=NuclearFlameEffectEntity.class
            ||!shape(f,v)||((EffectState)(Object)v).aci$didPulse())throw new Declined();
        var box=v.getBoundingBox().inflate(RADIUS);
        if(!loaded(f.w,box)||!box.intersects(f.t.getBoundingBox()))throw new Declined();
        f.child=v;f.childTick=f.w.getGameTime();CHILDREN.put(v,f);
        if(!stock.getAsBoolean()||!child(f))throw new Declined();
        return true;
    }
    private static boolean childAuthority(Flow f){
        return f.committed&&pair(f)&&child(f)&&f.w.getGameTime()-f.childTick<=2L
            &&loaded(f.w,f.child.getBoundingBox().inflate(RADIUS))&&f.child.getBoundingBox().inflate(RADIUS).intersects(f.t.getBoundingBox());
    }
    public static void childTick(NuclearFlameEffectEntity b,Runnable stock){
        var f=CHILDREN.get(b);if(f==null){stock.run();return;}var s=(EffectState)(Object)b;
        if(!f.committed||!child(f)||s.aci$didPulse()&&!f.hitAttempt||!s.aci$didPulse()&&!childAuthority(f)||PULSE.get()!=null){
            f.revoked=true;b.discard();return;
        }
        PULSE.set(f);try{stock.run();}finally{PULSE.remove();}
        if(!f.hitAttempt&&!b.isRemoved()){f.revoked=true;b.discard();}
    }
    public static <T extends LivingEntity> List<T> recipients(NuclearFlameEffectEntity b,Level w,AABB box,List<T> stock){
        var f=CHILDREN.get(b);if(f==null)return stock;
        return PULSE.get()==f&&childAuthority(f)&&w==f.w&&box.equals(b.getBoundingBox().inflate(RADIUS))
            ?stock.stream().filter(t->t==f.t).limit(1).toList():List.of();
    }
    public static boolean blockedNuclear(DamageSource d){
        var f=PULSE.get();
        if(f==null||!f.hitAttempt||f.raw==null||f.raw!=d)return false;
        f.revoked=true;return true;
    }
    public static boolean hurt(NuclearFlameEffectEntity b,LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var f=CHILDREN.get(b);if(f==null)return stock.getAsBoolean();
        if(PULSE.get()!=f||f.hitAttempt||!childAuthority(f)||t!=f.t||d!=f.raw||!raw(f,d)||amount!=DAMAGE||!ScopedNuclearProtection.clear(t))return false;
        f.hitAttempt=true;
        boolean hit=ScopedNativePegasusContactFrame.external(t,d,f.a,amount,()->PULSE.get()==f&&childAuthority(f)&&raw(f,d)&&ScopedNuclearProtection.clear(t),stock);
        Combat.projectileOutcome(f.a,f.t,ID,hit);
        return hit;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:active(w.getServer()))if(!f.hitAttempt&&(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t
            ||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a))f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        var who=e.getEntity();
        if(!(who.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        if(who instanceof NuclearFlameProjectile b){
            var f=PARENTS.get(b);if(f!=null){
                var n=NATIVE.get();if(n==null||n.f!=f||n.phase!=Phase.EARLY_RELEASE||f.child==null)f.revoked=true;
                PARENTS.remove(b,f);
            }
        }
        if(who instanceof NuclearFlameEffectEntity b)CHILDREN.remove(b);
        for(var f:active(w.getServer()))if(!f.hitAttempt&&(who==f.a||who==f.t))f.revoked=true;
    }
    private static Set<Flow> active(net.minecraft.server.MinecraftServer s){
        var all=new HashSet<Flow>();for(var f:STARTED.values())if(f.w.getServer()==s)all.add(f);
        for(var f:PARENTS.values())if(f.w.getServer()==s)all.add(f);for(var f:CHILDREN.values())if(f.w.getServer()==s)all.add(f);
        return all;
    }
    static void sweep(ServerTickEvent.Post e){
        for(var f:active(e.getServer())){
            if(!f.armed&&(f.revoked||f.w.getGameTime()-f.began>f.chant+4L||!pair(f)))finish(f.a,f.i);
            if(f.shot!=null&&PARENTS.get(f.shot)==f){
                if(f.flightTick==f.w.getGameTime()&&!f.revoked&&!f.attempted&&!early(f))f.revoked=true;
                if(f.revoked||f.w.getGameTime()-f.launchTick>2L){
                    f.revoked=true;if(!f.shot.isRemoved())f.shot.discard();PARENTS.remove(f.shot,f);
                }
            }
            if(f.child!=null&&CHILDREN.get(f.child)==f&&(!f.committed||!f.hitAttempt&&f.revoked||f.w.getGameTime()-f.childTick>LIFE+2L)){
                if(!f.child.isRemoved())f.child.discard();CHILDREN.remove(f.child,f);
            }
        }
    }
    static void stop(ServerStoppedEvent e){
        STARTED.values().removeIf(f->f.w.getServer()==e.getServer());
        PARENTS.values().removeIf(f->f.w.getServer()==e.getServer());
        CHILDREN.values().removeIf(f->f.w.getServer()==e.getServer());
    }
}

