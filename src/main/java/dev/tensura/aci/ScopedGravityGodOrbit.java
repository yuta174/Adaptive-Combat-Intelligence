package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.OrbitArt;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ShotArt;
import com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneSlayerElement;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import dev.tensura.aci.mixin.ScopedGravityGodOrbitQueue;
import dev.tensura.aci.mixin.ScopedGravitySingularityQueues;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** A native Orbit and only the Shot records this exact controller inserted into native SHOTS. */
public enum ScopedGravityGodOrbit implements AciApi.Adapter {
    INPUT;
    public static final String PKG="com.github.hvnbael.trnightmare.ability.magic.slayer.";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:gravity_god_orbit");
    private static final class Native {static final ArcaneSpell SPELL=ArcaneSpell.GRAVITY_GOD_ORBIT;}
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)&&VerifiedLanes.pinnedCore();
    }
    private static final double MP=18000d, SEEK=16d, RADIUS=2.2d, SPEED=2.2d, RANGE=20d, COLLAR=.9d;
    private static final int CAP=32, STONES=8, DURATION=400, CADENCE=20, COOLDOWN=30, FLIGHT_TICKS=11;
    private static final float DIRECT=70f, HEAVY_SECONDS=1f;
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public interface OrbitBody {
        ServerLevel aci$world(); SlayerArts.Striker aci$striker(); OrbitArt aci$art(); ShotArt aci$shot();
        long aci$until(); long aci$next(); int aci$stones();
    }
    private static final class Run {
        final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final OrbitArt art;final int key;final long start;
        SlayerArts.Striker striker;OrbitBody orbit;
        boolean dispatch,enter,billed,paid,committed,retired,revoked;
        int created;long nextChild=-1,statusUntil=-1;
        Run(Mob a,Mob t,ManasSkillInstance i,int slot,OrbitArt art){
            this.a=a;this.t=t;this.i=i;key=slot;this.art=art;w=(ServerLevel)a.level();start=w.getGameTime();
        }
    }
    private static final class Child {
        final Run run;final ScopedGravitySingularity.Shot shot;final Vec3 from,dir;final long born;
        boolean hit,pushed,pulsed,touched;
        Child(Run run,ScopedGravitySingularity.Shot shot,Vec3 from,Vec3 dir,long born){
            this.run=run;this.shot=shot;this.from=from;this.dir=dir;this.born=born;
        }
    }
    private record Pair(Child child,DamageSource gravity,DamageSource magic){}
    private static final ThreadLocal<Run> START=new ThreadLocal<>();
    private static final ThreadLocal<Child> HIT=new ThreadLocal<>(), TOUCH=new ThreadLocal<>();
    private static final ThreadLocal<Pair> PAIR=new ThreadLocal<>();
    private static final Map<Mob,Run> RUNS=new IdentityHashMap<>();
    private static final Map<Object,Run> BODIES=new IdentityHashMap<>();
    private static final Map<Object,Child> CHILDREN=new IdentityHashMap<>();
    private static final Map<Arrow,Run> ARROWS=new WeakHashMap<>();
    private static final Set<Mob> BAD_PAY=Collections.newSetFromMap(new WeakHashMap<>());

    static ScopedGravityGodOrbit adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters
            &&Settings.scopedGravityGodOrbit&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill().getClass().getName().equals(PKG+"ArcaneSlayerSpellMagic")&&Profile.MATCH&&StockCastOwnership.pinnedPair()?INPUT:null;
    }
    private static OrbitArt shape(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return null;
        try{
            var skill=(ArcaneSlayerSpellMagic)i.getSkill();var art=SlayerForms.art(Native.SPELL);
            if(skill.spell()!=Native.SPELL||skill.element()!=ArcaneSlayerElement.GRAVITY_GOD
                ||SlayerForms.chargeBit(Native.SPELL)!=0L||!SlayerForms.canStart(a,Native.SPELL)
                ||!(art instanceof OrbitArt c)||c.getClass()!=OrbitArt.class
                ||c.castTicks()!=0||skill.getCastingTime(i,a)!=1||skill.getMagiculeCost(a,i,0)!=MP||skill.getAuraCost(a,i,0)!=0
                ||c.magiculeCost!=MP||c.cooldown!=COOLDOWN||c.durationSeconds!=20||c.stones!=STONES
                ||c.radius!=RADIUS||c.fireTicks!=CADENCE||c.range!=SEEK||c.damage!=DIRECT||c.effectSeconds!=HEAVY_SECONDS
                ||c.blockChance!=.5d)return null;
            return c;
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    private static boolean shotShape(ShotArt c){
        return c!=null&&c.getClass()==ShotArt.class&&c.castTicks==0&&c.magiculeCost==0&&c.cooldown==0
            &&c.shots==1&&c.fanDegrees==0&&c.speed==SPEED&&c.range==RANGE&&c.hitRadius==COLLAR&&c.damage==DIRECT
            &&!c.pierce&&c.blastRadius==0&&c.blastDamage==0&&c.pullRadius==0&&c.pull==0&&c.effectSeconds==HEAVY_SECONDS;
    }
    private static boolean pair(Mob a,LivingEntity t,ManasSkillInstance i,OrbitArt art){
        if(art==null||a.getClass()!=GoblinEntity.class||!(t instanceof Mob foe)
            ||t.getClass()!=Zombie.class&&t.getClass()!=Skeleton.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||foe.getTarget()!=a
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||foe.isBaby()
            ||a.isNoAi()||foe.isNoAi()||!t.isPickable()||t.isInvulnerable()||t.isPassenger()||t.isVehicle()
            ||a.isUsingItem()||a.isShiftKeyDown()||a.isSleeping()||a.isInLiquid()||foe.isInLiquid()
            ||a.distanceToSqr(t)>576||Math.abs(a.getY()-t.getY())>3
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(foe)
            ||!NativeOwnership.singleOwnerLane(a,foe,null)||StockCastOwnership.blocksAci(a)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(foe)||SerpentLance.summoned(a)||SerpentLance.summoned(foe)
            ||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0
            ||!i.canInteractSkill(a)||shape(a,i)!=art)return false;
        var book=SkillAPI.getSkillsFrom(a);return book!=null&&book.getSkill(ID).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i){
        if(BAD_PAY.contains(a)||i.isMastered(a)||i.onCoolDown(0)||!i.canActivateSkill(a,0)
            ||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        var data=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return data!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(data.getMagicule())
            &&Double.isFinite(data.getAura())&&data.getMagicule()>=MP+.1*max;
    }
    private static boolean bounds(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(
            BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean finite(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
    private static boolean corridor(ServerLevel w,Vec3 p,Vec3 d){
        return finite(p)&&finite(d)&&bounds(w,new AABB(p,p.add(d.scale(SPEED))).inflate(COLLAR+2));
    }
    private static boolean queueClear(List<?> list,Mob a){
        return list.stream().noneMatch(x->!(x instanceof ScopedGravitySingularity.Shot s)||s.aci$striker().caster()==a);
    }
    static boolean busy(Mob a){return RUNS.containsKey(a);}
    private static boolean queueReady(Mob a){
        try{return !busy(a)&&RUNS.size()<CAP&&!ScopedGravityGodOrbitQueue.aci$orbits().containsKey(a.getUUID())
            &&queueClear(ScopedGravitySingularityQueues.aci$shots(),a)&&queueClear(ScopedGravitySingularityQueues.aci$splits(),a);}
        catch(RuntimeException|LinkageError failClosed){return false;}
    }
    static boolean chargeAuthority(Mob a,LivingEntity t,ManasSkillInstance i){
        var art=shape(a,i);
        return pair(a,t,i,art)&&a.onGround()&&((Mob)t).onGround()&&DragonDashes.floorPose(a)
            &&a.distanceToSqr(t)>=16&&a.distanceToSqr(t)<=SEEK*SEEK&&a.hasLineOfSight(t)&&budget(a,i)&&queueReady(a)
            &&bounds((ServerLevel)a.level(),new AABB(a.getEyePosition(),t.getBoundingBox().getCenter()).inflate(RADIUS+2));
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        return chargeAuthority(a,t,i)&&ScopedGoldDevilCharge.ready(a,i);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return 1;}
    public double range(Mob a,ManasSkillInstance i){return SEEK;}
    public double priority(){return 80;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return aim(a,t,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable nativeRelease){
        if(START.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var r=new Run(a,foe,i,key,shape(a,i));START.set(r);
        try{
            boolean stopped=ScopedGoldDevilCharge.release(a,t,i,key,nativeRelease);
            r.committed=stopped&&r.paid&&r.orbit!=null&&!r.revoked&&i.getCoolDown(0)==COOLDOWN&&authority(r)
                &&ScopedGravityGodOrbitQueue.aci$orbits().get(a.getUUID())==r.orbit;
            return r.committed;
        }catch(Declined ignored){return false;}
        finally{
            START.remove();
            // Retain provisional ownership until native tick can send its zero-stone visual and remove only its record.
            if(!r.committed&&r.orbit!=null)revoke(r);
        }
    }
    private static boolean authority(Run r){return !r.revoked&&r.a.level()==r.w&&pair(r.a,r.t,r.i,r.art);}
    private static boolean input(Run r){
        var slots=TensuraStorages.getAbilityFrom(r.a);
        return authority(r)&&r.w.getGameTime()==r.start&&slots!=null
            &&slots.isAbilityInActivePreset(r.key,r.i.getSkill(),0)&&r.a.hasLineOfSight(r.t)
            &&r.a.distanceToSqr(r.t)<=SEEK*SEEK;
    }
    public static boolean scoped(LivingEntity a){var r=START.get();return r!=null&&r.a==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode,Runnable stock){
        var r=START.get();
        if(r==null||r.a!=a||r.i!=i||r.key!=key||mode!=0||ticks<0||ticks>1||r.dispatch||r.enter
            ||!input(r)||!budget(r.a,i)||!queueReady(r.a))throw new Declined();
        r.dispatch=true;try{stock.run();}finally{r.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode,Runnable stock){
        var r=START.get();if(r==null||r.a!=a){stock.run();return;}
        if(!r.dispatch||r.enter||r.i!=i||r.key!=key||mode!=0||ticks<0||ticks>1||!input(r))return;
        r.enter=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var r=START.get();if(r==null||r.a!=a)return stock.getAsBoolean();
        if(!r.dispatch||!r.enter||r.billed||r.i!=i||mode!=0||!input(r)||!budget(r.a,i)||!queueReady(r.a)
            ||!ScopedGoldDevilCharge.released(a))return true;
        var data=TensuraStorages.getExistenceFrom(a);double mp=data.getMagicule(),ap=data.getAura();r.billed=true;
        boolean out=stock.getAsBoolean();
        r.paid=!out&&data==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-data.getMagicule()-MP)<1e-5&&ap==data.getAura();
        if(!r.paid&&(!out||mp!=data.getMagicule()||ap!=data.getAura()))BAD_PAY.add(r.a);
        return !r.paid;
    }
    public static boolean cast(SlayerArts.Striker k,BooleanSupplier stock){
        var r=START.get();if(r==null||r.a!=k.caster())return stock.getAsBoolean();
        if(!r.paid||!r.dispatch||!r.enter||r.striker!=null||!input(r)||!queueReady(r.a)
            ||k.instance()!=r.i||k.magic()!=r.i.getSkill()||k.mode()!=0||k.spell()!=Native.SPELL
            ||k.element()!=ArcaneSlayerElement.GRAVITY_GOD||!Float.isFinite(k.scale())||k.scale()<=.25f||k.scale()>4f)return false;
        r.striker=k;return stock.getAsBoolean()&&r.orbit!=null;
    }
    public static Object bind(Map<?,?> map,Object key,Object record,ServerLevel w,SlayerArts.Striker k,OrbitArt art,Supplier<Object> stock){
        var r=START.get();
        if(r==null||r.a!=k.caster()){
            var previous=BODIES.get(map.get(key));if(previous!=null)revoke(previous);
            if(k.caster() instanceof Mob a){var prior=RUNS.get(a);if(prior!=null&&prior.w==w)revoke(prior);}
            return stock.get();
        }
        if(!(record instanceof OrbitBody q)||map!=ScopedGravityGodOrbitQueue.aci$orbits()||!r.a.getUUID().equals(key)
            ||map.containsKey(key)||w!=r.w||k!=r.striker||art!=r.art||!r.dispatch||!r.paid||!input(r)||r.orbit!=null||!queueReady(r.a)
            ||q.aci$world()!=w||q.aci$striker()!=k||q.aci$art()!=art||!shotShape(q.aci$shot())
            ||q.aci$until()!=r.start+DURATION||q.aci$next()!=r.start+CADENCE||q.aci$stones()!=STONES)throw new Declined();
        r.orbit=q;RUNS.put(r.a,r);BODIES.put(q,r);
        Object previous=stock.get();
        if(previous!=null||map.get(key)!=q)throw new Declined();
        return null;
    }
    private static boolean custody(Run r){
        return r.committed&&!r.retired&&authority(r)&&ScopedGravityGodOrbitQueue.aci$orbits().get(r.a.getUUID())==r.orbit
            &&r.orbit.aci$world()==r.w&&r.orbit.aci$striker()==r.striker&&r.orbit.aci$art()==r.art&&shotShape(r.orbit.aci$shot())
            &&r.orbit.aci$until()==r.start+DURATION;
    }
    private static boolean active(Run r){return custody(r)&&r.w.getGameTime()<=r.orbit.aci$until();}
    public static boolean gone(Object body,boolean stock){
        var r=BODIES.get(body);if(r==null)return stock;
        if(stock||!r.committed||!authority(r)||!shotShape(r.orbit.aci$shot())
            ||ScopedGravityGodOrbitQueue.aci$orbits().get(r.a.getUUID())!=body){revoke(r);return true;}
        return false; // Native expiry/stones==0 still takes the native cleanup path.
    }
    public static void retire(Object body,Runnable stock){
        var r=BODIES.get(body);stock.run();
        if(r!=null){r.retired=true;BODIES.remove(body,r);}
    }
    public static List<LivingEntity> orbitRoster(Object body,ServerLevel w,AABB search,Supplier<List<LivingEntity>> stock){
        var r=BODIES.get(body);
        if(r==null)return stock.get();
        if(!active(r)||w!=r.w||!bounds(w,search))return List.of();
        return original(r,stock.get());
    }
    private static List<LivingEntity> original(Run r,List<LivingEntity> found){
        return found.stream().anyMatch(e->e==r.t)?List.of(r.t):List.of();
    }
    public static boolean child(Object parent,List<?> queue,Object record,BooleanSupplier stock){
        var r=BODIES.get(parent);if(r==null)return stock.getAsBoolean();
        if(!(record instanceof ScopedGravitySingularity.Shot s)||!active(r)||queue!=ScopedGravitySingularityQueues.aci$shots()
            ||r.created>=STONES||r.orbit.aci$stones()<1||r.orbit.aci$stones()>STONES||s.aci$world()!=r.w||s.aci$striker()!=r.striker
            ||s.aci$art()!=r.orbit.aci$shot()||!shotShape(s.aci$art())||s.aci$travel()!=0||s.aci$generation()!=0
            ||s.aci$power()!=1f||!s.aci$unpierced()||!r.a.hasLineOfSight(r.t)||r.a.distanceToSqr(r.t)>SEEK*SEEK){
            revoke(r);return false;
        }
        long now=r.w.getGameTime();double angle=now*.12d;
        var from=r.a.position().add(Math.cos(angle)*RADIUS,r.a.getBbHeight()*.6d,Math.sin(angle)*RADIUS);
        var dir=r.t.getBoundingBox().getCenter().subtract(from).normalize();
        if(now<r.start+CADENCE||r.orbit.aci$next()!=now+CADENCE||r.nextChild>=0&&now<r.nextChild
            ||dir.lengthSqr()<.99d||!DragonDashes.same(from,s.aci$point())||!DragonDashes.same(dir,s.aci$dir())
            ||!corridor(r.w,from,dir)){revoke(r);return false;}
        var c=new Child(r,s,from,dir,now);CHILDREN.put(record,c);
        if(!stock.getAsBoolean()){CHILDREN.remove(record,c);revoke(r);return false;}
        r.created++;r.nextChild=now+CADENCE;return true;
    }
    private static boolean valid(Child c){
        var r=c.run;var s=c.shot;long now=r.w.getGameTime();
        return r.committed&&authority(r)&&(r.retired?!ScopedGravityGodOrbitQueue.aci$orbits().containsKey(r.a.getUUID()):custody(r))
            &&now>=c.born&&now<=c.born+FLIGHT_TICKS&&s.aci$world()==r.w&&s.aci$striker()==r.striker
            &&s.aci$art()==r.orbit.aci$shot()&&shotShape(s.aci$art())&&s.aci$power()==1f&&s.aci$generation()==0
            &&Double.isFinite(s.aci$travel())&&s.aci$travel()>=0&&s.aci$travel()<=RANGE+SPEED
            &&DragonDashes.same(c.dir,s.aci$dir())&&DragonDashes.same(c.from.add(c.dir.scale(s.aci$travel())),s.aci$point())
            &&corridor(r.w,s.aci$point(),c.dir);
    }
    private static void revoke(Run r){if(!r.revoked){r.revoked=true;ScopedNightmareHybridStatus.revoke(r);}}
    public static void sweep(List<?> nativeShots,MinecraftServer server){
        if(!server.isSameThread()||RUNS.isEmpty())return;
        for(var entry:List.copyOf(CHILDREN.entrySet())){
            Object shot=entry.getKey();var c=entry.getValue();
            if(c.run.w.getServer()!=server)continue;
            if(!valid(c)||nativeShots.stream().noneMatch(x->x==shot)){
                nativeShots.removeIf(x->x==shot);CHILDREN.remove(shot,c);
            }
        }
        for(var r:List.copyOf(RUNS.values())){
            if(r.w.getServer()!=server)continue;
            if(!authority(r)||!r.retired&&ScopedGravityGodOrbitQueue.aci$orbits().get(r.a.getUUID())!=r.orbit)revoke(r);
            if(r.statusUntil>=0&&r.w.getGameTime()>=r.statusUntil){ScopedNightmareHybridStatus.revoke(r);r.statusUntil=-1;}
            if((r.retired||r.revoked&&ScopedGravityGodOrbitQueue.aci$orbits().get(r.a.getUUID())!=r.orbit)
                &&r.statusUntil<0&&CHILDREN.values().stream().noneMatch(c->c.run==r)){
                RUNS.remove(r.a,r);BODIES.remove(r.orbit,r);ARROWS.values().removeIf(x->x==r);
            }
        }
    }
    public static boolean tracked(Object body){return CHILDREN.containsKey(body);}
    public static List<LivingEntity> roster(Object body,List<LivingEntity> found){
        var c=CHILDREN.get(body);return c==null?found:valid(c)&&!c.hit?original(c.run,found):List.of();
    }
    public static void strike(Object body,SlayerArts.Striker k,LivingEntity t,float amount,float sec,boolean direct,Runnable stock){
        var c=CHILDREN.get(body);
        if(c==null){
            var outer=HIT.get();HIT.remove();try{stock.run();}finally{if(outer!=null)HIT.set(outer);}return;
        }
        if(!direct||HIT.get()!=null||!valid(c)||c.hit||k!=c.run.striker||t!=c.run.t||amount!=DIRECT||sec!=HEAVY_SECONDS)return;
        c.hit=true;HIT.set(c);try{stock.run();}finally{HIT.remove();}
    }
    public static boolean push(Object body,LivingEntity t,Vec3 direction,double power){
        var c=CHILDREN.get(body);if(c==null)return true;
        if(c.pushed||!c.hit||t!=c.run.t||power!=.3d||!DragonDashes.same(c.dir,direction)||!valid(c))return false;
        c.pushed=true;return true;
    }
    public static void finish(Object body,Vec3 at,LivingEntity direct,Runnable stock){
        var c=CHILDREN.get(body);if(c==null){stock.run();return;}
        if(valid(c)&&(direct==null||direct==c.run.t&&c.hit)&&finite(at)&&bounds(c.run.w,new AABB(at,at).inflate(2)))stock.run();
    }
    public static void touch(SlayerArts.Striker k,LivingEntity t,float sec,Runnable stock){
        var c=HIT.get();
        if(c==null||c.run.striker!=k){
            var outer=TOUCH.get();TOUCH.remove();try{stock.run();}finally{if(outer!=null)TOUCH.set(outer);}return;
        }
        if(!valid(c)||t!=c.run.t||sec!=HEAVY_SECONDS||c.touched||TOUCH.get()!=null)return;
        c.touched=true;TOUCH.set(c);try{stock.run();}finally{TOUCH.remove();}
    }
    public static void effect(LivingEntity t,Holder<MobEffect> kind,float sec,int amp,Runnable stock){
        var c=TOUCH.get();if(c==null){stock.run();return;}
        var r=c.run;
        if(!valid(c)||t!=r.t||!kind.equals(NightmareMobEffects.HEAVY_GRAVITY)||sec!=HEAVY_SECONDS||amp!=0)return;
        r.statusUntil=r.w.getGameTime()+21;
        ScopedNightmareHybridStatus.run(r,t,kind,sec,amp,()->authority(r)&&r.w.getGameTime()<r.statusUntil,stock);
    }
    public static boolean pulseWrite(SlayerArts.Striker k,LivingEntity t,int value){
        var c=HIT.get();if(c==null||c.run.striker!=k)return true;
        if(!valid(c)||t!=c.run.t||value!=0||c.pulsed)return false;
        c.pulsed=true;return true;
    }
    private static boolean source(Child c,DamageSource d){
        return d!=null&&d.getEntity()==c.run.a&&d.getDirectEntity()==c.run.a
            &&d instanceof TensuraDamageSource ds&&ds.tensura$getAbilityInstance()==c.run.i&&ds.tensura$getAbilityMode()==0
            &&(d.is(TensuraDamageTypes.GRAVITY_ELEMENTAL)||d.is(TensuraDamageTypes.MAGIC_GENERIC));
    }
    private static boolean total(Child c,float amount){
        return Float.isFinite(amount)&&Math.abs(amount-DIRECT*c.run.striker.scale())<.001f;
    }
    public static boolean direct(SlayerArts.Striker k,LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var c=HIT.get();if(c==null||c.run.striker!=k)return stock.getAsBoolean();
        return valid(c)&&c.pulsed&&t==c.run.t&&source(c,d)&&total(c,amount)&&stock.getAsBoolean();
    }
    public static boolean split(SlayerArts.Striker k,Entity t,DamageSource gravity,float x,DamageSource magic,float y,BooleanSupplier stock){
        var c=HIT.get();if(c==null||c.run.striker!=k)return stock.getAsBoolean();
        if(!valid(c)||!c.pulsed||t!=c.run.t||!source(c,gravity)||!source(c,magic)||x<=0||y<=0
            ||!gravity.is(TensuraDamageTypes.GRAVITY_ELEMENTAL)||!magic.is(TensuraDamageTypes.MAGIC_GENERIC)
            ||!total(c,x+y)||PAIR.get()!=null)return false;
        PAIR.set(new Pair(c,gravity,magic));try{return stock.getAsBoolean();}finally{PAIR.remove();}
    }
    public static boolean pairWrite(Entity t,DamageSource first,DamageSource second){
        var p=PAIR.get();return p==null||p.gravity()!=first||p.magic()!=second||t==p.child.run.t&&valid(p.child);
    }
    public static boolean skeletonArrow(Level w,Entity entity,LivingEntity archer,LivingEntity victim,BooleanSupplier stock){
        if(!(victim instanceof Mob mover)||!(entity instanceof Arrow arrow)||entity.getClass()!=Arrow.class
            ||archer.getClass()!=Skeleton.class)return stock.getAsBoolean();
        var r=RUNS.get(mover);
        boolean eligible=r!=null&&r.t==archer&&w==r.w&&entity.level()==w&&arrow.getOwner()==archer&&active(r)&&ARROWS.size()<512;
        boolean ok=stock.getAsBoolean();
        if(ok&&eligible&&active(r)&&r.w.getEntity(arrow.getUUID())==arrow&&arrow.getOwner()==archer)ARROWS.put(arrow,r);
        return ok;
    }
    public static boolean deflect(LivingEntity holder,ProjectileImpactEvent event,BooleanSupplier stock){
        if(!(holder instanceof Mob a))return stock.getAsBoolean();
        var r=RUNS.get(a);if(r==null||ScopedGravityGodOrbitQueue.aci$orbits().get(a.getUUID())!=r.orbit)return stock.getAsBoolean();
        Projectile projectile=event.getProjectile();
        if(event.isCanceled()||!(projectile instanceof Arrow arrow)||ARROWS.get(arrow)!=r
            ||!(event.getRayTraceResult() instanceof EntityHitResult hit)||hit.getEntity()!=a
            ||!arrowValid(r,arrow)||r.orbit.aci$stones()<1)return false;
        ARROWS.remove(arrow,r);
        return stock.getAsBoolean()&&arrowValid(r,arrow);
    }
    private static boolean arrowValid(Run r,Arrow b){
        return active(r)&&!b.isRemoved()&&b.level()==r.w&&r.w.getEntity(b.getUUID())==b
            &&b.getClass()==Arrow.class&&b.getOwner()==r.t&&r.t.getClass()==Skeleton.class;
    }
    private static void react(Entity who,Entity next,boolean leave){
        var x=START.get();
        if(x!=null&&(who==x.a&&(leave||next!=x.t)||who==x.t&&(leave||next!=x.a)))revoke(x);
        for(var r:List.copyOf(RUNS.values()))
            if(who==r.a&&(leave||next!=r.t)||who==r.t&&(leave||next!=r.a))revoke(r);
    }
    static void target(LivingChangeTargetEvent e){
        if(!e.isCanceled()&&e.getEntity().level() instanceof ServerLevel w&&w.getServer().isSameThread())react(e.getEntity(),e.getNewAboutToBeSetTarget(),false);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())react(e.getEntity(),null,true);
    }
    static void stopped(ServerStoppedEvent e){
        for(var entry:List.copyOf(RUNS.entrySet())){
            var r=entry.getValue();if(r.w.getServer()!=e.getServer())continue;
            r.revoked=true;ScopedNightmareHybridStatus.forget(r);
            var orbits=ScopedGravityGodOrbitQueue.aci$orbits();if(orbits.get(r.a.getUUID())==r.orbit)orbits.remove(r.a.getUUID());
            var shots=ScopedGravitySingularityQueues.aci$shots();
            shots.removeIf(body->{var c=CHILDREN.get(body);return c!=null&&c.run==r;});
            CHILDREN.values().removeIf(body->body.run==r);ARROWS.values().removeIf(x->x==r);
            BODIES.remove(r.orbit,r);RUNS.remove(r.a,r);
        }
    }
}
