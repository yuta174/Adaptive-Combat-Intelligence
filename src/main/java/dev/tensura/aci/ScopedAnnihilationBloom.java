package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.fire.explosion.ExplosionBlasts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareExplosionMagicConfig;
import com.github.hvnbael.trnightmare.network.play2client.ExplosionMagicFxPacket;
import com.github.hvnbael.trnightmare.util.damage.NightmareDamageTypes;
import dev.tensura.aci.mixin.ScopedAnnihilationBloomAccess;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.monster.GreaterDaemonEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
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

/** Paid native threshold and normal release of precisely one unmastered Bloom cloud. */
public enum ScopedAnnihilationBloom implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.fire.explosion.AnnihilationBloomMagic";
    public interface Woven {}
    public interface Row {
        ServerLevel aci$world(); LivingEntity aci$actor(); ManasSkillInstance aci$skill(); int aci$mode();
        boolean aci$mastered(); LivingEntity aci$locked(); Vec3 aci$center(); long aci$formed(); long aci$seed();
    }
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:annihilation_bloom");
    private static final int CHANT=80,CD=90;
    private static final float DAMAGE=300F;
    private static final double COST=20000D,RANGE=32D,STOCK_RANGE=48D,RADIUS=8D,HEIGHT=6D,SHOCK=14D,FORCE=2.5D;
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Denied extends RuntimeException {Denied(){super(null,null,false,false);}}
    private static final class Flow {
        final Mob a;final Warden t;final ManasSkillInstance i;final ServerLevel w;final int key;
        TickingSkill held; Row row; Vec3 center; DamageSource raw;
        int last;
        boolean pressed,registered,paid,releaseSeen,provider,removed,detonating,hitTried,hit,forceTried,pushed,marked,cooled,revoked,complete;
        Flow(Mob a,Warden t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();}
    }
    private static final ThreadLocal<Flow> PRESS=new ThreadLocal<>(),HOLD=new ThreadLocal<>(),RELEASE=new ThreadLocal<>(),PUSH=new ThreadLocal<>();
    private static final Map<Mob,Flow> STARTED=new IdentityHashMap<>();
    private static final Map<Row,Flow> OWNED=new IdentityHashMap<>();
    static ScopedAnnihilationBloom adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.experimentalAnnihilationBloom
            &&!Settings.legacyNativeAdapters&&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Magic&&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean config(){
        var root=NightmareExplosionMagicConfig.get();if(root==null||root.AnnihilationBloom==null)return false;
        var c=root.AnnihilationBloom;
        return c.castTicks==CHANT&&c.magiculeCost==COST&&c.cooldown==CD&&c.aimRange==STOCK_RANGE&&c.radius==RADIUS&&c.height==HEIGHT
            &&c.damage==DAMAGE&&c.allyMultiplier==.5D&&c.selfMultiplier==1D&&c.shockwaveReach==1.75D&&c.shockwaveKnockback==FORCE
            &&c.terrainRadius==4D&&c.maxLingerTicks==200&&c.followTicks==60&&c.burnTicks==100&&c.burnDamagePerSecond==15F;
    }
    private static boolean id(ServerLevel w,LivingEntity x){
        return x.isAlive()&&!x.isRemoved()&&x.level()==w&&w.getEntity(x.getUUID())==x&&w.getEntity(x.getId())==x;
    }
    private static boolean finite(Vec3 x){return x!=null&&Double.isFinite(x.x)&&Double.isFinite(x.y)&&Double.isFinite(x.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean pair(Flow f){
        var a=f.a;var t=f.t;var w=f.w;var i=f.i;var b=SkillAPI.getSkillsFrom(a);
        return !f.revoked&&adapter(i)!=null&&config()&&w.getServer().isSameThread()&&!TensuraGameRules.canSkillGrief(w)
            &&!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
            &&(a.getClass()==GoblinEntity.class||a.getClass()==GreaterDaemonEntity.class)
            &&t.getClass()==Warden.class&&t.getType()==EntityType.WARDEN&&t.getMaxHealth()==500F
            &&t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)==1D
            &&id(w,a)&&id(w,t)&&a.getTarget()==t&&t.getTarget()==a&&t.canTargetEntity(a)&&a.canAttack(t)
            &&!a.isNoAi()&&!a.isBaby()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()
            &&!t.isInvulnerable()&&t.isPickable()&&ExplosionBlasts.enemy(a,t)&&!t.isAlliedTo(a)
            &&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)&&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)
            &&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)&&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)
            &&NativeOwnership.singleOwnerLane(a,t,null)&&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)
            &&w.players().stream().noneMatch(p->p.distanceToSqr(a)<64D*64D||p.distanceToSqr(t)<64D*64D)
            &&b!=null&&b.getSkill(ID).orElse(null)==i&&!i.isTemporarySkill()&&!i.isSubInstance()&&!i.shouldRemove()
            &&Double.isFinite(i.getMastery())&&i.getMastery()>=0D&&!i.isToggled()&&i.canInteractSkill(a);
    }
    private static boolean funds(Flow f){
        var ep=TensuraStorages.getExistenceFrom(f.a);var m=(Magic)f.i.getSkill();double max=EnergyHelper.getMaxMagicule(f.a);
        return ep!=null&&!f.a.hasInfiniteMaterials()&&Double.isFinite(max)&&max>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getMagicule()>=COST+Math.max(1D,max*.1D)&&!f.i.isMastered(f.a)&&!f.i.onCoolDown(0)
            &&!m.isCastingBlocked(f.i,f.a)&&m.getCastingTime(f.i,f.a)==CHANT&&m.getMagiculeCost(f.a,f.i,0)==COST&&m.getAuraCost(f.a,f.i,0)==0D
            &&f.i.canActivateSkill(f.a,0)&&ScopedNuclearProtection.clear(f.t);
    }
    private static boolean slot(Flow f){
        var slots=TensuraStorages.getAbilityFrom(f.a);return slots!=null&&slots.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static Flow draft(Mob a,LivingEntity t,ManasSkillInstance i,int key){
        return t instanceof Warden q&&a.level() instanceof ServerLevel?new Flow(a,q,i,key):null;
    }
    private static Vec3 center(Warden t){return t.position().add(0,t.getBbHeight()*.5D,0);}
    private static boolean inside(LivingEntity t,Vec3 c){
        var p=t.getBoundingBox().getCenter();double dx=p.x-c.x,dz=p.z-c.z,rad=RADIUS+t.getBbWidth()*.5D;
        return dx*dx+dz*dz<=rad*rad&&Math.abs(p.y-c.y)<=HEIGHT+t.getBbHeight()*.5D;
    }
    private static AABB hull(Vec3 c){return new AABB(c,c).inflate(SHOCK+2D,Math.max(HEIGHT,SHOCK*.5D)+2D,SHOCK+2D);}
    private static boolean space(Flow f,Vec3 c){
        if(!finite(c)||inside(f.a,c)||!inside(f.t,c)||!loaded(f.w,hull(c)))return false;
        return f.w.getEntitiesOfClass(LivingEntity.class,hull(c),x->x!=f.a&&x!=f.t&&x.isAlive()&&!x.isSpectator()).isEmpty();
    }
    private static boolean reach(Flow f){
        return f.a.distanceToSqr(f.t)>=9D*9D&&f.a.distanceToSqr(f.t)<=RANGE*RANGE&&f.t.getHealth()>DAMAGE
            &&f.a.hasLineOfSight(f.t);
    }
    private static boolean choose(Flow f,boolean aim,boolean select){
        if(!pair(f)||!funds(f)||!reach(f)||!space(f,center(f.t))||ScopedAnnihilationBloomAccess.clouds().containsKey(f.a.getUUID()))return false;
        if(aim){f.a.lookAt(Anchor.EYES,f.t.getBoundingBox().getCenter());f.a.setYHeadRot(f.a.getYRot());}
        if(!select)return true;
        var view=f.a.getViewVector(1F).scale(STOCK_RANGE);
        if(!finite(view)||!loaded(f.w,f.a.getBoundingBox().expandTowards(view).inflate(2D)))return false;
        var actual=ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,f.a,STOCK_RANGE,1.5D,true,true,true);
        return actual==f.t||actual==null&&f.a.getTarget()==f.t&&f.a.distanceTo(f.t)<=STOCK_RANGE;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=draft(a,a.getTarget(),i,-1);return f!=null&&choose(f,false,false);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var f=draft(a,t,i,-1);return f!=null&&choose(f,true,true);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    public double range(Mob a,ManasSkillInstance i){return RANGE;}
    public double priority(){return 79D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    public double estimatedMagiculeCost(Mob a,LivingEntity t,ManasSkillInstance i,double ignored){return COST;}
    private static boolean held(Flow f,int age){
        var b=SkillAPI.getSkillsFrom(f.a);
        return f.held!=null&&b!=null&&b.getHeldSkills().size()==1&&b.getHeldSkills().stream().anyMatch(h->h==f.held)
            &&f.held.matches(f.i.getSkill(),0,f.key)&&f.held.getDuration()==age;
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        var f=draft(a,t,i,key);var b=SkillAPI.getSkillsFrom(a);
        if(PRESS.get()!=null||HOLD.get()!=null||RELEASE.get()!=null||f==null||b==null||!b.getHeldSkills().isEmpty()
            ||STARTED.containsKey(a)||STARTED.size()>=24||!slot(f)||!choose(f,true,true))return false;
        PRESS.set(f);
        try{
            if(!stock.getAsBoolean()||!f.pressed||!f.registered||!held(f,0)||!pair(f)||!slot(f))return false;
            STARTED.put(a,f);return true;
        }catch(Denied denied){return false;}finally{
            PRESS.remove();
            if(STARTED.get(a)!=f&&f.held!=null)for(var it=b.getHeldSkills().iterator();it.hasNext();)if(it.next()==f.held){
                it.remove();i.getSkill().removeAttributeModifiers(i,a,0);break;
            }
        }
    }
    public static boolean canActivate(ManasSkillInstance i,LivingEntity a,int m,BooleanSupplier stock){
        var f=PRESS.get();if(f==null)f=RELEASE.get();
        if(f==null||a!=f.a)return stock.getAsBoolean();
        return i==f.i&&m==0&&slot(f)&&pair(f)&&stock.getAsBoolean();
    }
    public static void pressInput(ManasSkillInstance i,LivingEntity a,int key,int m,Runnable stock){
        var f=PRESS.get();if(f==null||a!=f.a){stock.run();return;}
        if(f.pressed||i!=f.i||key!=f.key||m!=0||!slot(f)||!pair(f))throw new Denied();
        f.pressed=true;stock.run();
    }
    public static void registerInput(LivingEntity a,ManasSkill skill,int m,int key,Runnable stock){
        var f=PRESS.get();if(f==null||a!=f.a){stock.run();return;}
        var b=SkillAPI.getSkillsFrom(a);
        if(!f.pressed||f.registered||skill!=f.i.getSkill()||m!=0||key!=f.key||b==null||!b.getHeldSkills().isEmpty()
            ||!slot(f)||!pair(f))throw new Denied();
        f.registered=true;stock.run();
        var owned=b.getHeldSkills().stream().filter(h->h.matches(skill,0,key)&&h.getDuration()==0).toList();
        if(owned.size()!=1)throw new Denied();
        f.held=owned.getFirst();
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int age,BooleanSupplier stock){
        var f=STARTED.get(a);if(HOLD.get()!=null||f==null||f.t!=t||f.i!=i||f.key!=key||age!=f.last+1||age>CHANT
            ||!held(f,age)||!slot(f)||!choose(f,true,true))return false;
        HOLD.set(f);
        try{
            if(!stock.getAsBoolean()||!pair(f)||!slot(f)||!held(f,age)||(age==CHANT?!f.paid||!pending(f):f.paid||f.row!=null))return false;
            f.last=age;return true;
        }catch(Denied denied){return false;}finally{HOLD.remove();}
    }
    public static boolean chantCircle(LivingEntity a,ManasSkillInstance i,int m){
        var f=HOLD.get();return f==null||f.a!=a||f.i!=i||m!=0;
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var f=HOLD.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.i!=i||m!=0||f.paid||!held(f,CHANT)||!slot(f)||!choose(f,false,true))return true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-COST)<1e-6&&ep.getAura()==ap;
        return !f.paid||!pair(f)||!slot(f);
    }
    public static void form(ServerLevel w,LivingEntity a,ManasSkillInstance i,int m,Runnable stock){
        var f=HOLD.get();if(f==null||f.a!=a){stock.run();return;}
        if(f.w!=w||f.i!=i||m!=0||!f.paid||f.row!=null||!held(f,CHANT)||!slot(f)||!pair(f)
            ||!reach(f)||!ScopedNuclearProtection.clear(f.t)||!space(f,center(f.t)))throw new Denied();
        f.center=center(f.t);stock.run();
    }
    public static Entity selected(LivingEntity a,Entity result){
        var f=HOLD.get();if(f==null||a!=f.a)return result;
        if(f.center==null||!pair(f)||!slot(f)||(result!=f.t&&(result!=null||f.a.getTarget()!=f.t||f.a.distanceTo(f.t)>STOCK_RANGE)))
            throw new Denied();
        return result; // Retain the native exact Mob.getTarget fallback, do not set or replace a selection.
    }
    private static boolean shape(Flow f,Row row){
        return row!=null&&row.aci$world()==f.w&&row.aci$actor()==f.a&&row.aci$skill()==f.i&&row.aci$mode()==0
            &&!row.aci$mastered()&&row.aci$locked()==null&&finite(row.aci$center())&&row.aci$center().equals(f.center)
            &&f.w.getGameTime()-row.aci$formed()>=0&&f.w.getGameTime()-row.aci$formed()<=2L;
    }
    private static boolean pending(Flow f){
        return shape(f,f.row)&&OWNED.get(f.row)==f&&ScopedAnnihilationBloomAccess.clouds().get(f.a.getUUID())==f.row;
    }
    public static Object insert(Map<?,?> rows,Object k,Object row,Supplier<Object> stock){
        var f=HOLD.get();if(f==null)return stock.get();
        if(rows!=ScopedAnnihilationBloomAccess.clouds()||!f.a.getUUID().equals(k)||f.row!=null||!f.paid
            ||rows.containsKey(k)||!(row instanceof Row r)||!shape(f,r)||r.aci$formed()!=f.w.getGameTime()
            ||!slot(f)||!pair(f)||!space(f,r.aci$center()))throw new Denied();
        f.row=r;OWNED.put(r,f);var prior=stock.get();
        if(prior!=null||!pending(f))throw new Denied();
        return prior;
    }
    private static boolean authority(Flow f){
        return f.paid&&shape(f,f.row)&&OWNED.get(f.row)==f&&pair(f)&&slot(f)&&space(f,f.center)
            &&f.a.distanceToSqr(f.t)<=STOCK_RANGE*STOCK_RANGE&&ScopedNuclearProtection.clear(f.t);
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        var f=STARTED.get(a);
        if(RELEASE.get()!=null||f==null||f.t!=t||f.i!=i||f.key!=key||f.last!=CHANT||!held(f,CHANT+1)
            ||!pending(f)||!authority(f)||f.t.getHealth()<=DAMAGE||f.i.onCoolDown(0))return false;
        RELEASE.set(f);
        try{
            stock.run();f.complete=f.releaseSeen&&f.provider&&f.removed&&f.detonating&&f.hitTried&&f.cooled
                &&!ScopedAnnihilationBloomAccess.clouds().containsKey(a.getUUID());
            if(f.complete&&f.hit)Combat.projectileOutcome(a,t,ID,true);
            return f.complete;
        }catch(Denied denied){return false;}finally{RELEASE.remove();}
    }
    public static void releaseInput(ManasSkillInstance i,LivingEntity a,int age,int k,int m,boolean provider,Runnable stock){
        var f=RELEASE.get();if(f==null||a!=f.a){stock.run();return;}
        if(f.i!=i||f.key!=k||m!=0||age!=CHANT+1||!held(f,age)||!pending(f)||!authority(f))throw new Denied();
        if(provider){if(!f.releaseSeen||f.provider)throw new Denied();f.provider=true;}
        else{if(f.releaseSeen)throw new Denied();f.releaseSeen=true;}
        stock.run();
    }
    public static Object remove(Map<?,?> rows,Object key,Supplier<Object> stock){
        var r=rows.get(key);var f=OWNED.get(r);if(f==null)return stock.get();
        if(RELEASE.get()!=f||!f.provider||f.removed||rows!=ScopedAnnihilationBloomAccess.clouds()||!f.a.getUUID().equals(key)
            ||!pending(f)||!authority(f))return null;
        var actual=stock.get();if(actual!=r)throw new Denied();
        f.removed=true;return actual;
    }
    public static void detonate(Object row,Runnable stock){
        var f=OWNED.get(row);if(f==null){stock.run();return;}
        if(RELEASE.get()!=f||!f.provider||!f.removed||f.detonating||!authority(f))return;
        f.detonating=true;stock.run();
    }
    private static boolean source(Flow f,DamageSource d){
        return d!=null&&d.getEntity()==f.a&&d.getDirectEntity()==f.a&&d.is(NightmareDamageTypes.PIERCING_BLAST)
            &&d instanceof TensuraDamageSource s&&s.tensura$getAbilityInstance()==f.i&&s.tensura$getAbilityMode()==0
            &&s.tensura$getMagiculeCost()==COST&&s.tensura$getAuraCost()==0D;
    }
    private static Flow at(Object row){
        var f=OWNED.get(row);if(f==null)return null;
        if(RELEASE.get()!=f||!f.detonating||!f.removed||!authority(f))throw new Denied();
        return f;
    }
    public static <T extends LivingEntity> List<T> roster(Object row,ServerLevel w,AABB box,List<T> stock){
        var f=at(row);if(f==null)return stock;
        if(w!=f.w||!box.equals(hull(f.center))||stock.stream().noneMatch(x->x==f.t))throw new Denied();
        return stock; // Actor stays in native scan (native outside/no-force gates) rather than removing self-risk.
    }
    public static boolean hurt(Object row,LivingEntity t,DamageSource d,float damage,BooleanSupplier stock){
        var f=at(row);if(f==null)return stock.getAsBoolean();
        if(f.hitTried||t!=f.t||!source(f,d)||damage!=DAMAGE||!inside(t,f.center)||inside(f.a,f.center))throw new Denied();
        f.hitTried=true;f.raw=d;int old=t.invulnerableTime;
        try{
            f.hit=ScopedNativePegasusContactFrame.externalNonlethal(t,d,f.a,damage,()->RELEASE.get()==f&&authority(f)&&source(f,d),stock);
            return f.hit;
        }finally{if(!f.hit&&id(f.w,t)&&t.invulnerableTime==0)t.invulnerableTime=old;}
    }
    public static void nativePush(Object row,LivingEntity t,Vec3 center,double force,Runnable stock){
        var f=at(row);if(f==null){stock.run();return;}
        if(PUSH.get()!=null||!f.hitTried||f.forceTried||t!=f.t||!center.equals(f.center))throw new Denied();
        double distance=t.getBoundingBox().getCenter().distanceTo(center);
        if(distance>SHOCK||force!=FORCE*net.minecraft.util.Mth.clamp(1D-distance/(SHOCK+.5D),.25D,1D))throw new Denied();
        var travel=t.getBoundingBox().expandTowards(t.getDeltaMovement()).inflate(1e-4);
        if(!finite(t.getDeltaMovement())||!loaded(f.w,travel))throw new Denied();
        f.forceTried=true;PUSH.set(f);try{stock.run();}finally{PUSH.remove();}
    }
    public static boolean push(LivingEntity t,double x,double y,double z){
        var f=PUSH.get();if(f==null)return true;
        if(f.pushed||t!=f.t||x!=0D||y!=0D||z!=0D||!authority(f))return false;
        f.pushed=true;return true;
    }
    public static boolean mark(LivingEntity t,boolean m){
        var f=PUSH.get();if(f==null)return true;
        return t==f.t&&m&&f.pushed&&!f.marked&&authority(f)&&(f.marked=true);
    }
    public static boolean terrain(Object row){return OWNED.get(row)==null;}
    public static boolean burn(Object row){if(OWNED.containsKey(row))throw new Denied();return true;}
    public static void cooldown(Object row,ManasSkillInstance i,int s,int m,Runnable stock){
        var f=at(row);if(f==null){stock.run();return;}
        if(f.cooled||!f.hitTried||i!=f.i||s!=CD||m!=0)throw new Denied();
        stock.run();f.cooled=i.onCoolDown(0);
    }
    public static boolean blocked(DamageSource d){
        var f=RELEASE.get();return f!=null&&f.raw==d&&d!=null&&!ScopedNuclearProtection.clear(f.t);
    }
    private static void retire(Flow f,boolean fx){
        f.revoked=true;
        if(f.row!=null&&OWNED.remove(f.row,f)){
            var rows=ScopedAnnihilationBloomAccess.clouds();rows.remove(f.a.getUUID(),f.row);
            if(fx&&!f.complete&&f.center!=null&&loaded(f.w,hull(f.center)))ExplosionBlasts.fx(f.w,f.center,
                new ExplosionMagicFxPacket(9,f.a.getId(),-1,f.center,f.center,0,0F,f.row.aci$seed()));
        }
    }
    static void finish(Mob a,ManasSkillInstance i){
        var f=STARTED.get(a);if(f!=null&&(i==null||i==f.i)&&STARTED.remove(a,f))retire(f,true);
    }
    static void sweep(ServerTickEvent.Post e){
        for(var f:List.copyOf(STARTED.values()))if(f.w.getServer()==e.getServer()){
            var b=SkillAPI.getSkillsFrom(f.a);
            if(f.revoked||b==null||b.getHeldSkills().stream().noneMatch(h->h==f.held)||f.row!=null&&!pending(f))finish(f.a,f.i);
        }
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:STARTED.values())if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:STARTED.values())if(e.getEntity()==f.a||e.getEntity()==f.t)f.revoked=true;
    }
    static void stop(ServerStoppedEvent e){
        for(var f:List.copyOf(STARTED.values()))if(f.w.getServer()==e.getServer()&&STARTED.remove(f.a,f))retire(f,false);
    }
}
