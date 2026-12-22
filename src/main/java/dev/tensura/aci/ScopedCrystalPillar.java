package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.fire.explosion.ExplosionBlasts;
import com.github.hvnbael.trnightmare.ability.magic.earth.wood.WoodMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareCrystalMagicConfig;
import com.github.hvnbael.trnightmare.feature.nation.NationService;
import dev.tensura.aci.mixin.ScopedCrystalPillarAccess;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Exact original-only melee face of the stock Crystal Wall. No projectile, terrain or foreign writes. */
public enum ScopedCrystalPillar implements AciApi.Adapter {
    INPUT;
    public static final String PACKAGE="com.github.hvnbael.trnightmare.ability.magic.crystal.",
        TYPE=PACKAGE+"CrystalPillarMagic", NATIVE=PACKAGE+"CrystalMagic";
    private static final ResourceLocation ID=ResourceLocation.parse("trnightmare:crystal_pillar");
    private static final int CHANT=20, COOLDOWN=20, LIFE=160;
    private static final double MP=12000D, RADIUS=10.5D, EPS=1e-7;
    private static final class Pin {static final boolean EXACT=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/skeleton-250.sha256",68);}
    public interface Woven {}
    public interface Wall {
        ServerLevel aci$world(); LivingEntity aci$caster(); Vec3 aci$base(); Vec3 aci$normal(); Vec3 aci$side();
        double aci$half(); double aci$height(); double aci$thick(); long aci$until(); long aci$seed();
    }
    private record Plot(Vec3 base,Vec3 normal,Vec3 side,AABB envelope) {}
    private static final class Cast {
        final Mob a;final Zombie t;final ManasSkillInstance i;final ServerLevel w;final int key;
        Wall wall;Plot plot;long time,seed;boolean invoked,inside,paid,cooled,armed,revoked;
        Cast(Mob a,Zombie t,ManasSkillInstance i,int key){this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();}
    }
    private static final class Tick {
        Cast cast;boolean shotScan,bodyScan,contains;
    }
    private static final class Move {
        final Cast cast;final Vec3 origin,velocity;Vec3 destination;
        boolean moved,pushed,notified;
        Move(Cast f){cast=f;origin=f.t.position();velocity=f.t.getDeltaMovement();}
    }
    private static final Map<Wall,Cast> WALLS=new IdentityHashMap<>();
    private static final ThreadLocal<Cast> HOLD=new ThreadLocal<>(), RELEASE=new ThreadLocal<>();
    private static final ThreadLocal<Tick> TICK=new ThreadLocal<>();
    private static final ThreadLocal<Move> MOVE=new ThreadLocal<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}

    static ScopedCrystalPillar adapter(ManasSkillInstance i){
        return i!=null&&Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.experimentalCrystalPillar
            &&!Settings.legacyNativeAdapters&&Pin.EXACT&&ID.equals(i.getSkillId())&&i.getModes()==1
            &&i.getSkill() instanceof Magic&&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean config(Cast f){
        var c=NightmareCrystalMagicConfig.get();if(c==null)return false;
        var q=c.CrystalPillar;var m=(Magic)f.i.getSkill();
        return q!=null&&q.castTicks==CHANT&&q.magiculeCost==MP&&q.cooldown==COOLDOWN&&q.durationTicks==LIFE
            &&q.distance==3D&&q.width==5D&&q.height==4D&&q.thickness==.8D&&q.pushBack==.35D
            &&q.blockProjectiles&&q.blockSpells&&q.reflectLightAndHoly&&q.reflectSpeedMultiplier==1.2D
            &&m.getMagiculeCost(f.a,f.i,0)==MP&&m.getAuraCost(f.a,f.i,0)==0D;
    }
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean same(Vec3 a,Vec3 b){return finite(a)&&finite(b)&&a.distanceToSqr(b)<=EPS*EPS;}
    private static boolean ordinary(Mob e,ServerLevel w){
        return e.level()==w&&w.getEntity(e.getUUID())==e&&e.isAlive()&&!e.isRemoved()&&!e.isBaby()&&!e.isNoAi()
            &&!e.isPassenger()&&!e.isVehicle()&&!e.isSleeping()&&!e.isUsingItem()&&!e.isInLiquid()&&!e.isNoGravity()
            &&!e.isFallFlying()&&!e.isInvulnerable()&&e.getActiveEffects().isEmpty()&&e.isPickable()
            &&NativeOwnership.confirmedUnowned(e)&&!StockCastOwnership.blocksAci(e)&&!NativeOrigins.changing(e)
            &&!SerpentLance.summoned(e)&&w.getNearestPlayer(e,48D)==null;
    }
    private static boolean pair(Cast f){
        var a=f.a;var t=f.t;var w=f.w;var i=f.i;
        if(adapter(i)==null||!w.getServer().isSameThread()
            ||!a.getClass().getName().equals("io.github.manasmods.tensura.entity.monster.GreaterDaemonEntity")
            ||t.getClass()!=Zombie.class||!ordinary(a,w)||!ordinary(t,w)||a.getTarget()!=t||t.getTarget()!=a
            ||!a.canAttack(t)||!t.canAttack(a)||!ExplosionBlasts.enemy(a,t)||WoodMagic.immovable(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||DragonForceModes.carrying(a)
            ||a.distanceToSqr(t)>RADIUS*RADIUS||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!i.canInteractSkill(a)||!config(f)
            ||w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))return false;
        var s=SkillAPI.getSkillsFrom(a);return s!=null&&s.getSkill(ID).orElse(null)==i;
    }
    private static Cast draft(Mob a,LivingEntity x,ManasSkillInstance i,int k){
        return x instanceof Zombie t&&a.level() instanceof ServerLevel?new Cast(a,t,i,k):null;
    }
    private static boolean funds(Cast f){
        var i=f.i;var a=f.a;var ep=TensuraStorages.getExistenceFrom(a);double cap=EnergyHelper.getMaxMagicule(a);
        return !a.hasInfiniteMaterials()&&ep!=null&&Double.isFinite(ep.getAura())&&Double.isFinite(ep.getMagicule())
            &&Double.isFinite(cap)&&cap>0&&ep.getMagicule()>=MP+Math.max(1,cap*.10D)
            &&((Magic)i.getSkill()).getCastingTime(i,a)==CHANT&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<=w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean wilderness(Cast f,AABB b){
        if(!loaded(f.w,b)||!XzsSovereignRays.clearWardState(f.w,f.a)||!XzsSovereignRays.clearWardState(f.w,f.t))return false;
        int x0=BlockPos.containing(b.minX,b.minY,b.minZ).getX()>>4,x1=BlockPos.containing(b.maxX,b.maxY,b.maxZ).getX()>>4,
            z0=BlockPos.containing(b.minX,b.minY,b.minZ).getZ()>>4,z1=BlockPos.containing(b.maxX,b.maxY,b.maxZ).getZ()>>4;
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)
            if(NationService.nationAt(f.w.getServer(),f.w.dimension(),new ChunkPos(x,z))!=null)return false;
        return true;
    }
    private static AABB envelope(Vec3 p){
        return new AABB(p.x-3D,p.y,p.z-3D,p.x+3D,p.y+4D,p.z+3D).inflate(6D);
    }
    private static boolean environmental(Cast f,Plot p){
        return p!=null&&wilderness(f,p.envelope)&&f.w.getEntitiesOfClass(Projectile.class,p.envelope,Entity::isAlive).isEmpty()
            &&f.w.getEntitiesOfClass(LivingEntity.class,p.envelope,e->e!=f.a&&e!=f.t&&e.isAlive()).isEmpty();
    }
    private static Plot plan(Cast f){
        if(!f.a.onGround()||!f.t.onGround()||!f.a.hasLineOfSight(f.t))return null;
        Vec3 normal=ScopedCrystalPillarAccess.facing(f.a);
        if(!finite(normal)||Math.abs(normal.lengthSqr()-1D)>EPS)return null;
        var reach=f.t.position().subtract(f.a.position());var side=new Vec3(-normal.z,0D,normal.x);
        var advance=reach.dot(normal);
        if(advance<3.25D||advance>RADIUS||Math.abs(reach.dot(side))>1.25D||Math.abs(reach.y)>.15D)return null;
        Vec3 center=f.a.position().add(normal.scale(3D));
        if(!loaded(f.w,envelope(center)))return null;
        Vec3 nativeBase=ScopedCrystalPillarAccess.ground(f.w,center,2D,6D);
        if(!finite(nativeBase)||Math.abs(nativeBase.y-center.y)>.04D)return null;
        var b=new BlockPos((int)Math.floor(nativeBase.x),(int)Math.floor(nativeBase.y-.08D),(int)Math.floor(nativeBase.z));
        if(!f.w.getBlockState(b).isFaceSturdy(f.w,b,net.minecraft.core.Direction.UP)||!f.w.getBlockState(b.above()).isAir())return null;
        var p=new Plot(nativeBase,normal,side,envelope(nativeBase));
        return environmental(f,p)?p:null;
    }
    private static boolean free(Cast f,Plot p){
        if(WALLS.size()>=24)return false;
        for(Object o:ScopedCrystalPillarAccess.walls())if(o instanceof Wall q&&q.aci$world()==f.w&&q.aci$until()>f.w.getGameTime()
            &&(q.aci$caster()==f.a||!finite(q.aci$base())||q.aci$base().distanceToSqr(p.base)<24D*24D))return false;
        return true;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=draft(a,a.getTarget(),i,-1);
        if(f==null||!pair(f)||!funds(f))return false;var p=plan(f);return p!=null&&free(f,p);
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    public double range(Mob a,ManasSkillInstance i){return RADIUS;}
    public double priority(){return 84D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slot(Cast f){
        var s=TensuraStorages.getAbilityFrom(f.a);return s!=null&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int age,BooleanSupplier stock){
        var f=draft(a,t,i,key);
        if(f==null||HOLD.get()!=null||age<0||age>=CHANT||!pair(f)||!funds(f)||!slot(f))return false;
        HOLD.set(f);try{return stock.getAsBoolean()&&pair(f)&&slot(f);}finally{HOLD.remove();}
    }
    public static boolean visual(LivingEntity a,ManasSkillInstance i,int m){
        var f=HOLD.get();return f==null||f.a!=a||f.i!=i||m!=0;
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        var f=draft(a,t,i,key);
        if(f==null||RELEASE.get()!=null||!pair(f)||!funds(f)||!slot(f))return false;
        f.plot=plan(f);if(f.plot==null||!free(f,f.plot))return false;
        RELEASE.set(f);try{
            stock.run();
            return f.armed=f.invoked&&f.paid&&f.cooled&&f.wall!=null&&pair(f)&&slot(f)&&environmental(f,f.plot)
                &&ScopedCrystalPillarAccess.walls().stream().anyMatch(q->q==f.wall);
        }catch(Declined rejected){return false;}
        finally{RELEASE.remove();if(!f.armed)f.revoked=true;}
    }
    public static void providerRelease(Object magic,ManasSkillInstance i,LivingEntity a,int age,int key,int mode,Runnable stock){
        var f=RELEASE.get();
        if(f==null||f.a!=a){stock.run();return;}
        if(f.invoked||magic!=f.i.getSkill()||i!=f.i||age!=CHANT||mode!=0||key!=f.key||!pair(f)||!slot(f))
            throw new Declined();
        f.invoked=true;stock.run();
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=RELEASE.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        var p=plan(f);
        if(!f.invoked||f.paid||i!=f.i||mode!=0||!pair(f)||!funds(f)||!slot(f)||p==null
            ||!same(p.base,f.plot.base)||!same(p.normal,f.plot.normal)||!free(f,p))throw new Declined();
        var ep=TensuraStorages.getExistenceFrom(a);
        double mp=ep.getMagicule(),ap=ep.getAura();
        if(stock.getAsBoolean())return true;
        if(TensuraStorages.getExistenceFrom(a)!=ep||Math.abs(ep.getMagicule()-(mp-MP))>EPS||ep.getAura()!=ap)
            throw new Declined();
        f.paid=true;return false;
    }
    public static void create(ServerLevel w,LivingEntity a,long seed,Runnable stock){
        var f=RELEASE.get();if(f==null||f.a!=a){stock.run();return;}
        var p=plan(f);
        if(f.inside||f.wall!=null||!f.paid||w!=f.w||!pair(f)||!slot(f)||p==null
            ||!same(p.base,f.plot.base)||!same(p.normal,f.plot.normal)||!free(f,p))throw new Declined();
        f.seed=seed;f.time=w.getGameTime();f.inside=true;
        try{stock.run();if(f.wall==null)throw new Declined();}finally{f.inside=false;}
    }
    public static boolean insert(List<?> list,Object row,BooleanSupplier stock){
        var f=RELEASE.get();if(f==null||!f.inside)return stock.getAsBoolean();
        if(!(row instanceof Wall r)||r.aci$caster()!=f.a){
            if(row instanceof Wall other&&other.aci$caster()!=f.a)return stock.getAsBoolean();
            throw new Declined();
        }
        if(f.wall!=null||list!=ScopedCrystalPillarAccess.walls()||!pair(f)||!slot(f)||!environmental(f,f.plot)
            ||r.aci$world()!=f.w||r.aci$until()!=f.time+LIFE||r.aci$seed()!=f.seed||!same(r.aci$base(),f.plot.base)
            ||!same(r.aci$normal(),f.plot.normal)||!same(r.aci$side(),f.plot.side)
            ||r.aci$half()!=2.5D||r.aci$height()!=4D||r.aci$thick()!=.4D)throw new Declined();
        if(!stock.getAsBoolean()||list.stream().noneMatch(q->q==r))throw new Declined();
        f.wall=r;WALLS.put(r,f);return true;
    }
    public static void cooldown(ManasSkillInstance i,int cd,int mode,Runnable stock){
        var f=RELEASE.get();if(f==null||i!=f.i){stock.run();return;}
        if(!f.paid||f.wall==null||f.cooled||cd!=COOLDOWN||mode!=0||!pair(f)||!slot(f))throw new Declined();
        stock.run();f.cooled=i.getCoolDown(0)==COOLDOWN;if(!f.cooled)throw new Declined();
    }
    private static boolean live(Cast f){
        return f.armed&&!f.revoked&&f.wall!=null&&WALLS.get(f.wall)==f&&f.wall.aci$until()>f.w.getGameTime()
            &&pair(f)&&environmental(f,f.plot);
    }
    public static void wallTick(MinecraftServer s,Runnable stock){
        var before=TICK.get();if(before!=null)return;
        var tick=new Tick();TICK.set(tick);
        try{stock.run();}finally{
            TICK.remove();
            var nativeRows=ScopedCrystalPillarAccess.walls();
            WALLS.keySet().removeIf(r->r.aci$world().getServer()==s&&nativeRows.stream().noneMatch(q->q==r));
        }
    }
    public static Object wallRow(Object nativeRow){
        var tick=TICK.get();if(tick!=null){tick.cast=nativeRow instanceof Wall r?WALLS.get(r):null;
            tick.shotScan=tick.bodyScan=tick.contains=false;}
        return nativeRow;
    }
    private static boolean inside(AABB a,AABB b){return b.minX>=a.minX&&b.minY>=a.minY&&b.minZ>=a.minZ&&b.maxX<=a.maxX&&b.maxY<=a.maxY&&b.maxZ<=a.maxZ;}
    public static <T extends Entity> List<T> scan(ServerLevel w,Class<T> type,AABB bounds,Supplier<List<T>> stock){
        var tick=TICK.get();var f=tick==null?null:tick.cast;
        if(f==null)return stock.get();
        if(f.revoked||!live(f)||f.w!=w||!inside(f.plot.envelope,bounds)||!loaded(w,bounds)){
            f.revoked=true;return List.of();
        }
        if(Projectile.class.equals(type)&&!tick.shotScan){
            tick.shotScan=true;var list=stock.get();if(!list.isEmpty())f.revoked=true;
            return f.revoked?List.of():list;
        }
        if(LivingEntity.class.equals(type)&&tick.shotScan&&!tick.bodyScan){
            tick.bodyScan=true;var list=stock.get();
            for(var e:list)if(e!=f.t){f.revoked=true;return List.of();}
            if(list.size()>1){f.revoked=true;return List.of();}
            tick.contains=!list.isEmpty();return list;
        }
        f.revoked=true;return List.of();
    }
    public static void repel(Object r,LivingEntity t,Runnable stock){
        var tick=TICK.get();var f=r instanceof Wall wall?WALLS.get(wall):null;
        if(f==null){stock.run();return;}
        if(tick==null||tick.cast!=f||!tick.bodyScan||!tick.contains||t!=f.t||!live(f)||MOVE.get()!=null)return;
        var m=new Move(f);MOVE.set(m);tick.contains=false;
        try{stock.run();}finally{MOVE.remove();}
    }
    private static boolean passage(Move m,Vec3 from,Vec3 to,boolean through){
        var f=m.cast;var t=f.t;if(!live(f)||!finite(from)||!finite(to)||!same(t.position(),from))return false;
        Vec3 delta=to.subtract(from);
        if(Math.abs(delta.y)>(through?EPS:.75D)||delta.horizontalDistanceSqr()>2.4D*2.4D)return false;
        var swept=t.getBoundingBox().expandTowards(delta).inflate(1e-5D);
        if(!loaded(f.w,swept)||!f.w.getEntities(t,swept,e->e.isAlive()&&(e.isPickable()||e.canBeCollidedWith())).isEmpty())return false;
        if(through&&(f.w.getBlockCollisions(t,swept.deflate(.025D)).iterator().hasNext()||!f.w.noCollision(t,t.getBoundingBox().move(delta))))return false;
        return true;
    }
    public static void teleport(LivingEntity t,double x,double y,double z,Runnable stock){
        var m=MOVE.get();if(m==null){stock.run();return;}
        var goal=new Vec3(x,y,z);
        if(m.cast.t!=t||m.moved||!same(m.velocity,t.getDeltaMovement())||!passage(m,m.origin,goal,true)){
            m.cast.revoked=true;return;
        }
        stock.run();m.destination=goal;m.moved=same(goal,t.position());
        if(!m.moved)m.cast.revoked=true;
    }
    public static void velocity(LivingEntity t,Vec3 value,Runnable stock){
        var m=MOVE.get();if(m==null){stock.run();return;}
        if(m.cast.t!=t||!m.moved||m.pushed||!finite(value)||!same(t.getDeltaMovement(),m.velocity)
            ||!passage(m,m.destination,m.destination.add(value),false)){m.cast.revoked=true;return;}
        stock.run();m.pushed=same(value,t.getDeltaMovement());if(!m.pushed)m.cast.revoked=true;
    }
    public static boolean sync(LivingEntity t,boolean b){
        var m=MOVE.get();if(m==null)return true;
        if(t!=m.cast.t||!b||!m.moved||!m.pushed||m.notified||!live(m.cast))return false;
        m.notified=true;return true;
    }
    static void stop(ServerStoppedEvent e){WALLS.keySet().removeIf(q->q.aci$world().getServer()==e.getServer());}
}
