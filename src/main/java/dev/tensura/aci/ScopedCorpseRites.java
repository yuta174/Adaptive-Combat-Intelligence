package dev.tensura.aci;

import io.github.manasmods.tensura.effect.template.TensuraMobEffectInstance;

import com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire;
import com.github.hvnbael.trnightmare.ability.magic.misc.MiscSpellTargets;
import com.github.hvnbael.trnightmare.ability.magic.nuclear.DeathStreakFate;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareGrimoireMagicConfig;
import dev.tensura.aci.mixin.ScopedCorpseRiteAccess;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.*;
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
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public enum ScopedCorpseRites implements AciApi.Adapter {
    BLOOM("corpse_bloom","CorpseBloom",10,15000D,8),
    RAISE("raise_the_fallen","RaiseTheFallen",20,20000D,30);
    public static final String PKG="com.github.hvnbael.trnightmare.ability.magic.grimoire.",
        BLOOM_CLASS=PKG+"GrimoireSpells$CorpseBloom", RAISE_CLASS=PKG+"GrimoireSpells$RaiseTheFallen", CORE=PKG+"Grimoire";
    private static final int WINDOW=1200,LIFE=600,LIMIT=32;
    private static final String OWNER="trnightmare_thrall_owner", UNTIL="trnightmare_thrall_until";
    private static final class Pin {
        static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    public interface Woven {}
    private final ResourceLocation id;private final String type;private final int chant,cool;private final double mp;
    ScopedCorpseRites(String id,String name,int chant,double mp,int cool){
        this.id=ResourceLocation.fromNamespaceAndPath("trnightmare",id);type="GrimoireSpells$"+name;
        this.chant=chant;this.mp=mp;this.cool=cool;
    }
    private record Receipt(GoblinEntity a,Endermite dead,ServerLevel w,Grimoire.Corpse row,LivingDeathEvent event,DamageSource source) {}
    private static final class Cast {
        final ScopedCorpseRites route;final Receipt receipt;final Zombie t;final ManasSkillInstance i;final int key;final long started;
        Endermite child;MobEffectInstance effect;DamageSource source,nativeMelee;long nativeMeleeAt=Long.MIN_VALUE;boolean attempted,paid,read,spawned,installed,spent,cooled,consumed,hit,reset,damaged,committed,contact;
        Cast(ScopedCorpseRites r,Receipt p,Zombie t,ManasSkillInstance i,int key){route=r;receipt=p;this.t=t;this.i=i;this.key=key;started=p.w.getGameTime();}
        GoblinEntity a(){return receipt.a;} ServerLevel w(){return receipt.w;} Vec3 pos(){return receipt.row.pos();}
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final Map<Endermite,Receipt> PENDING=new IdentityHashMap<>();
    private static final Map<GoblinEntity,Receipt> OWNED=new IdentityHashMap<>();
    private static final Map<Endermite,Cast> BODIES=new IdentityHashMap<>();
    private static final ThreadLocal<Cast> HOLD=new ThreadLocal<>(),INPUT_FRAME=new ThreadLocal<>(),STRIKE=new ThreadLocal<>(),BODY_TICK=new ThreadLocal<>(),MIND=new ThreadLocal<>();

    private static boolean flags(){return Settings.experimentalCorpseBloom||Settings.experimentalCorpseRaise;}
    static ScopedCorpseRites adapter(ManasSkillInstance i){
        if(!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic||!flags()||Settings.legacyNativeAdapters
            ||!Pin.OK||i==null||i.getModes()!=1||!(i.getSkill() instanceof Woven)||!(i.getSkill() instanceof Magic))return null;
        for(var r:values())
            if(r.id.equals(i.getSkillId())&&(PKG+r.type).equals(i.getSkill().getClass().getName())
                &&(r==BLOOM?Settings.experimentalCorpseBloom:Settings.experimentalCorpseRaise))return r;
        return null;
    }
    private static boolean config(ScopedCorpseRites r,GoblinEntity a,ManasSkillInstance i){
        var c=NightmareGrimoireMagicConfig.get();var m=(Magic)i.getSkill();var q=c.RaiseTheFallen;var b=c.CorpseBloom;
        return q.corpseSeconds==60&&q.lifeTicks==LIFE&&q.thralls==3&&q.maxThralls==6&&q.radius==14D
            &&(r==BLOOM?b.castTicks==r.chant&&b.cooldown==r.cool&&b.magiculeCost==r.mp&&b.radius==6D&&b.range==24D&&b.damage==450F
                :q.castTicks==r.chant&&q.cooldown==r.cool&&q.magiculeCost==r.mp)
            &&m.getMagiculeCost(a,i,0)==r.mp&&m.getAuraCost(a,i,0)==0D;
    }
    private static boolean dry(LivingEntity e){
        return !e.isInLiquid()&&!e.isPassenger()&&!e.isVehicle()&&!e.isNoGravity()&&!e.isFallFlying();
    }
    private static boolean actor(GoblinEntity a,ServerLevel w){
        return a.level()==w&&w.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()&&!a.isBaby()&&!a.isNoAi()
            &&!a.isSleeping()&&!a.isUsingItem()&&dry(a)&&!NativeOrigins.changing(a)&&NativeOwnership.confirmedUnowned(a)
            &&!StockCastOwnership.blocksAci(a)&&!SerpentLance.summoned(a)&&w.getNearestPlayer(a,52)==null;
    }
    private static boolean bound(ServerLevel w,AABB a){
        return w.getWorldBorder().isWithinBounds(a)&&w.hasChunksAt(BlockPos.containing(a.minX-1,a.minY-1,a.minZ-1),
            BlockPos.containing(a.maxX+1,a.maxY+1,a.maxZ+1));
    }
    private static boolean row(Receipt r){
        if(r==null||!flags()||!r.w.getServer().isSameThread()||r.event.isCanceled()||r.event.getEntity()!=r.dead
            ||r.dead.getRemovalReason()!=Entity.RemovalReason.KILLED||r.event.getSource()!=r.source||r.source.getEntity()!=r.a
            ||r.source.getDirectEntity()!=r.a||r.dead.level()!=r.w||!actor(r.a,r.w)||r.row.dimension()!=r.w.dimension()
            ||r.row.type()!=EntityType.ENDERMITE)return false;
        long age=ScopedCorpseRiteAccess.clock()-r.row.when();
        if(age<0||age>WINDOW||!bound(r.w,new AABB(r.row.pos(),r.row.pos()).inflate(2)))return false;
        int exact=0;
        for(var corpse:ScopedCorpseRiteAccess.corpses())
            if(corpse==r.row)exact++;else if(corpse.equals(r.row))return false;
        return exact==1;
    }
    public static void observed(ArrayDeque<?> list,Object moving,LivingDeathEvent e,Runnable stock){
        int before=list.size();stock.run(); // this is stock's receipt; never create, replace or reserve it from stock.
        if(!flags()||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Pin.OK||before>=512
            ||PENDING.size()>=LIMIT||list!=ScopedCorpseRiteAccess.corpses()||list.peekLast()!=moving||e.isCanceled()
            ||!(moving instanceof Grimoire.Corpse c)||e.getEntity().getClass()!=Endermite.class
            ||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||!(e.getSource().getEntity() instanceof GoblinEntity a)||a.getClass()!=GoblinEntity.class||!actor(a,w))return;
        var t=(Endermite)e.getEntity();var src=e.getSource();var ep=TensuraStorages.getExistenceFrom(t);
        if(BODIES.containsKey(t)||Grimoire.isThrall(t)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||NativeOrigins.changing(t)||SerpentLance.summoned(t)||ep==null||ep.getSummonedSecond()>0||ep.getSummoner()!=null
            ||a.getTarget()!=t||src.getDirectEntity()!=a||!src.is(DamageTypes.MOB_ATTACK)||t.getHealth()>0||t.isRemoved()
            ||w.getEntity(t.getUUID())!=t||c.dimension()!=w.dimension()||c.type()!=EntityType.ENDERMITE
            ||!c.pos().equals(t.position())||c.when()!=ScopedCorpseRiteAccess.clock()||w.getNearestPlayer(t,52)!=null)return;
        var book=SkillAPI.getSkillsFrom(a);
        if(book==null||Arrays.stream(values()).noneMatch(r->adapter(book.getSkill(r.id).orElse(null))==r))return;
        PENDING.putIfAbsent(t,new Receipt(a,t,w,c,e,src));
    }
    public static void finalized(LivingEntity t,Entity.RemovalReason reason,Runnable stock){
        var r=t instanceof Endermite e?PENDING.remove(e):null;
        stock.run();
        if(r!=null&&reason==Entity.RemovalReason.KILLED&&t.isDeadOrDying()&&t.getHealth()<=0F
            &&row(r)&&(OWNED.size()<LIMIT||OWNED.containsKey(r.a)))OWNED.put(r.a,r);
    }
    private static boolean pair(Cast f){
        var a=f.a();var t=f.t;var w=f.w();var i=f.i;
        if(adapter(i)!=f.route||!w.getServer().isSameThread()||w.getDifficulty()==Difficulty.PEACEFUL
            ||w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)||!actor(a,w)
            ||t.level()!=w||w.getEntity(t.getUUID())!=t||!t.isAlive()||t.isRemoved()||t.isBaby()||t.isNoAi()||!dry(t)
            ||a.getTarget()!=t||t.getTarget()!=a&&(!f.contact||t.getTarget()!=f.child)
            ||Grimoire.isThrall(t)||!t.isPickable()||t.isInvulnerable()||w.getNearestPlayer(t,52)!=null
            ||NativeOrigins.changing(t)||SerpentLance.summoned(t)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0||!i.canInteractSkill(a)||!config(f.route,a,i))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(f.route.id).orElse(null)==i;
    }
    private static boolean funds(Cast f){
        var a=f.a();var i=f.i;var e=TensuraStorages.getExistenceFrom(a);double cap=EnergyHelper.getMaxMagicule(a);
        return e!=null&&!a.hasInfiniteMaterials()&&((Magic)i.getSkill()).getCastingTime(i,a)==f.route.chant
            &&Double.isFinite(cap)&&cap>0D&&Double.isFinite(e.getMagicule())&&Double.isFinite(e.getAura())
            &&e.getMagicule()>=f.route.mp+Math.max(1D,cap*.1D)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static Vec3 center(Cast f){return f.pos().add(0,.6,0);}
    private static boolean cleanCorridor(Cast f,Vec3 start,Vec3 end){
        var box=new AABB(start,end).inflate(1.75,1,1.75);return bound(f.w(),box)
            &&f.w().getEntities(f.a(),box,e->e instanceof LivingEntity&&e.isAlive()&&e!=f.t&&e!=f.child).isEmpty();
    }
    private static boolean opportunity(Cast f,boolean aimed){
        if(!pair(f)||OWNED.get(f.a())!=f.receipt||!row(f.receipt)||Grimoire.souls(f.a())!=0
            ||f.a().distanceToSqr(f.t)>576D||!cleanCorridor(f,f.a().position(),f.pos())
            ||!cleanCorridor(f,f.pos(),f.t.position())
            ||!Grimoire.thrallsOf(f.w(),f.a(),f.route==RAISE?128D:24D).isEmpty())return false;
        if(f.route==BLOOM){
            if(DeathStreakFate.isUntouchable(f.t)||f.t.getBoundingBox().getCenter().distanceToSqr(center(f))>36D
                ||!bound(f.w(),new AABB(center(f),center(f)).inflate(7D)))return false;
            if(!aimed)return true;
            var eye=f.a().getEyePosition();var end=eye.add(f.a().getLookAngle().scale(24D));
            if(!bound(f.w(),new AABB(eye,end).inflate(1)))return false;
            var nativePoint=MiscSpellTargets.lookPoint(f.w(),f.a(),24D);
            return nativePoint.distanceToSqr(f.pos())<=4D&&nativeCandidates(f,nativePoint,6D)
                &&MiscSpellTargets.enemiesNear(f.w(),f.a(),center(f),6D,false).stream().anyMatch(x->x==f.t);
        }
        // One honest small-body corpse, loaded ground and native contact opportunity, without sibling spawning.
        var p=f.pos();double distance=f.t.position().distanceToSqr(p);
        var foot=new AABB(p.x-.245D,p.y,p.z-.245D,p.x+.245D,p.y+.375D,p.z+.245D);
        var down=BlockPos.containing(p.x,p.y-.01,p.z);
        return f.a().position().distanceToSqr(p)<=196D&&distance>=1D&&distance<=100D&&Math.abs(p.y-f.t.getY())<=.6D
            &&Math.abs(p.y-Math.rint(p.y))<.005D&&f.w().getBlockState(down).isCollisionShapeFullBlock(f.w(),down)
            &&!f.w().containsAnyLiquid(foot)&&f.w().noCollision(foot)&&nativeCandidates(f,f.a().position(),14D)
            &&f.w().clip(new ClipContext(p.add(0,.15D,0), f.t.position().add(0,.15D,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,f.a()))
                .getType()==HitResult.Type.MISS;
    }
    private static boolean nativeCandidates(Cast f,Vec3 p,double radius){
        return Grimoire.corpsesNear(f.w(),p,radius,60).stream().anyMatch(c->c==f.receipt.row);
    }
    private static Cast draft(ScopedCorpseRites route,Mob a,LivingEntity t,ManasSkillInstance i,int key){
        if(route==null||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class)return null;
        var r=OWNED.get(a);if(r==null)return null;
        var f=new Cast(route,r,(Zombie)t,i,key);return funds(f)&&opportunity(f,false)?f:null;
    }
    private static boolean aim(Cast f){
        if(f.route==BLOOM){f.a().lookAt(Anchor.EYES,f.pos().add(0,-.2D,0));f.a().setYHeadRot(f.a().getYRot());}
        return opportunity(f,true);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){var f=draft(adapter(i),a,t,i,-1);return f!=null&&aim(f);}
    static boolean candidate(Mob a,ManasSkillInstance i){return draft(adapter(i),a,a.getTarget(),i,-1)!=null;}
    public AciApi.Role role(){return this==BLOOM?AciApi.Role.DAMAGE:AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return chant;}
    public double range(Mob a,ManasSkillInstance i){return 24D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public double priority(){return this==BLOOM?84D:68D;}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean slot(Cast f){var s=TensuraStorages.getAbilityFrom(f.a());return s!=null&&f.key>=0&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0);}
    static boolean hold(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick,BooleanSupplier stock){
        var f=draft(adapter(i),a,t,i,key);
        if(f==null||HOLD.get()!=null||tick<0||tick>f.route.chant||!slot(f)||!aim(f))return false;
        HOLD.set(f);try{return stock.getAsBoolean()&&slot(f);}finally{HOLD.remove();}
    }
    public static boolean show(LivingEntity a,ManasSkillInstance i){var f=HOLD.get();return f==null||f.a()!=a||f.i!=i;}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        var f=draft(adapter(i),a,t,i,key);if(f==null||INPUT_FRAME.get()!=null||!slot(f)||!aim(f))return false;
        INPUT_FRAME.set(f);
        try{
            stock.run();
            return f.committed=f.paid&&f.spent&&f.cooled&&f.consumed&&(f.route==BLOOM?f.damaged:f.spawned&&f.installed);
        }catch(Declined no){return false;}
        finally{
            INPUT_FRAME.remove();
            if(!f.committed&&f.child!=null)retire(f,f.child);
        }
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int m,BooleanSupplier stock){
        var f=INPUT_FRAME.get();if(f==null||f.a()!=a)return stock.getAsBoolean();
        if(f.i!=i||m!=0||f.attempted||!f.read||!slot(f)||!funds(f)||!opportunity(f,true))return true;
        f.attempted=true;var e=TensuraStorages.getExistenceFrom(a);double x=e.getMagicule(),y=e.getAura();
        f.paid=!stock.getAsBoolean()&&e==TensuraStorages.getExistenceFrom(a)&&Math.abs(x-e.getMagicule()-f.route.mp)<1e-6&&y==e.getAura();
        return !f.paid;
    }
    public static List<Grimoire.Corpse> select(ServerLevel w,Vec3 p,double radius,int seconds,Supplier<List<Grimoire.Corpse>> stock){
        var f=INPUT_FRAME.get();if(f==null)return stock.get();
        if(w!=f.w()||seconds!=60||f.consumed||!slot(f)||!pair(f)||!row(f.receipt)
            ||(f.route==BLOOM?radius!=6D||p.distanceToSqr(f.pos())>4D:radius!=14D||!p.equals(f.a().position())))return List.of();
        var all=stock.get();
        if(all.stream().noneMatch(c->c==f.receipt.row))return List.of();
        f.read=true;return List.of(f.receipt.row);
    }
    public static void rejectThrallDiscard(Mob t,Runnable stock){if(INPUT_FRAME.get()!=null)throw new Declined();stock.run();}
    public static double souls(LivingEntity a,DoubleSupplier stock){
        var f=INPUT_FRAME.get();if(f==null||f.a()!=a)return stock.getAsDouble();
        if(!f.paid||!slot(f)||!pair(f)||f.spent||Grimoire.souls(a)!=0||f.route==BLOOM&&!f.consumed)throw new Declined();
        double power=stock.getAsDouble();if(power!=1D||Grimoire.souls(a)!=0)throw new Declined();
        f.spent=true;return power;
    }
    public static void cooldown(ManasSkillInstance i,int n,int m,Runnable stock){
        var f=INPUT_FRAME.get();if(f==null||f.i!=i){stock.run();return;}
        if(!f.paid||!slot(f)||!pair(f)||!f.spent||f.cooled||n!=f.route.cool||m!=0)throw new Declined();
        stock.run();f.cooled=i.onCoolDown(0);
    }
    public static void consume(Grimoire.Corpse c,Runnable stock){
        var f=INPUT_FRAME.get();if(f==null){stock.run();return;}
        if(!f.paid||!f.read||f.consumed||!slot(f)||!pair(f)||c!=f.receipt.row||!row(f.receipt)
            ||f.route==RAISE&&(!f.spawned||!f.installed||!f.spent||!f.cooled))throw new Declined();
        stock.run();
        if(ScopedCorpseRiteAccess.corpses().stream().anyMatch(x->x==c))throw new Declined();
        f.consumed=true;OWNED.remove(f.a(),f.receipt);
    }
    public static List<LivingEntity> bloomTargets(ServerLevel w,LivingEntity a,Vec3 p,double radius,boolean los,Supplier<List<LivingEntity>> stock){
        var f=INPUT_FRAME.get();if(f==null)return stock.get();
        if(f.route!=BLOOM||w!=f.w()||a!=f.a()||!p.equals(center(f))||radius!=6D||los||!f.consumed||!f.cooled||!slot(f)||!pair(f))return List.of();
        return stock.get().stream().filter(x->x==f.t).toList();
    }
    private static boolean source(Cast f,DamageSource d){
        return d!=null&&d.is(TensuraDamageTypes.DARKNESS_ELEMENTAL)&&d.getEntity()==f.a()&&d.getDirectEntity()==f.a()
            &&d instanceof TensuraDamageSource s&&s.tensura$getAbilityInstance()==f.i&&s.tensura$getAbilityMode()==0;
    }
    public static void bloomHit(LivingEntity t,DamageSource d,float n,Runnable stock){
        var f=INPUT_FRAME.get();if(f==null){stock.run();return;}
        if(f.route!=BLOOM||!f.consumed||!f.cooled||f.hit||!slot(f)||!pair(f)||t!=f.t||n!=450F||!source(f,d)||STRIKE.get()!=null)return;
        f.hit=true;f.source=d;STRIKE.set(f);try{stock.run();}finally{STRIKE.remove();}
    }
    public static boolean reset(LivingEntity t,int ticks,DamageSource d){
        var f=STRIKE.get();return f==null||d!=f.source||f.t==t&&ticks==0&&!f.reset&&pair(f)&&slot(f)&&(f.reset=true);
    }
    public static boolean bloomDamage(LivingEntity t,DamageSource d,float n,BooleanSupplier stock){
        var f=STRIKE.get();if(f==null||d!=f.source)return stock.getAsBoolean();
        if(t!=f.t||!f.reset||f.damaged||n!=450F||!slot(f)||!pair(f)||!source(f,d))return false;
        f.damaged=ScopedNativePegasusContactFrame.external(t,d,f.a(),n,
            ()->STRIKE.get()==f&&slot(f)&&pair(f)&&source(f,d),stock);
        return f.damaged;
    }
    public static boolean raise(ServerLevel w,LivingEntity a,Grimoire.Corpse c,int duration,ManasSkill magic,int mode,BooleanSupplier stock){
        var f=INPUT_FRAME.get();if(f==null||a!=f.a())return stock.getAsBoolean();
        if(f.route!=RAISE||w!=f.w()||c!=f.receipt.row||duration!=LIFE||magic!=f.i.getSkill()||mode!=0
            ||f.child!=null||!f.spent||!f.cooled||!slot(f)||!opportunity(f,false))throw new Declined();
        return stock.getAsBoolean();
    }
    private static boolean bodyTags(Cast f,Endermite child){
        var e=TensuraStorages.getExistenceFrom(child);var t=child.getPersistentData();
        return t.hasUUID(OWNER)&&f.a().getUUID().equals(t.getUUID(OWNER))&&t.getLong(UNTIL)==f.started+LIFE
            &&e!=null&&f.a().getUUID().equals(e.getSummoner())&&e.getSummonedSecond()>0&&e.getSummonedSecond()<=LIFE/20
            &&e.getSummonedAbility()!=null&&e.getSummonedAbility().getSkill()==f.i.getSkill()&&e.getSummonedAbility().getMode()==0
            &&e.isSkippingEPDrop()&&e.getPermanentOwner()==null&&(e.getTemporaryOwner()==null||e.getTemporaryOwner().equals(f.a().getUUID()));
    }
    public static void insert(ServerLevel w,Entity p,Runnable stock){
        var f=INPUT_FRAME.get();if(f==null){stock.run();return;}
        if(f.route!=RAISE||f.child!=null||w!=f.w()||p.getClass()!=Endermite.class||!f.spent||!f.cooled
            ||!slot(f)||!pair(f)||!row(f.receipt)||BODIES.size()>=LIMIT)throw new Declined();
        var child=(Endermite)p;
        if(child.level()!=w||child.isRemoved()||!dry(child)||!bodyTags(f,child)||!f.pos().equals(child.position())
            ||child.getTarget()!=null||child.getPassengers().size()!=0||!w.noCollision(child,child.getBoundingBox()))throw new Declined();
        f.child=child;BODIES.put(child,f);
        stock.run(); // provider's real addFreshEntityWithPassengers (known exactly one entity).
        f.spawned=w.getEntity(child.getUUID())==child&&w.getEntity(child.getId())==child&&child.isAlive()&&!child.isRemoved();
        if(!f.spawned)throw new Declined();
    }
    public static void mind(LivingEntity target,LivingEntity a,net.minecraft.core.Holder<MobEffect> effect,int n,int amp,Runnable stock){
        var f=INPUT_FRAME.get();if(f==null||a!=f.a()){stock.run();return;}
        if(!f.spawned||f.child!=target||n!=LIFE||amp!=0||!slot(f)||!pair(f)||!bodyTags(f,f.child)
            ||!effect.equals(TensuraMobEffects.getReference(TensuraMobEffects.MIND_CONTROL))||target.hasEffect(effect)||MIND.get()!=null)throw new Declined();
        MIND.set(f);try{stock.run();}finally{MIND.remove();}
        if(!f.installed||target.getEffect(effect)!=f.effect)throw new Declined();
    }
    public static boolean installMind(LivingEntity t,MobEffectInstance effect,Entity a,BooleanSupplier stock){
        var f=MIND.get();if(f==null)return stock.getAsBoolean();
        var h=TensuraMobEffects.getReference(TensuraMobEffects.MIND_CONTROL);
        if(t!=f.child||a!=f.a()||f.effect!=null||!f.spawned||!slot(f)||!pair(f)||!bodyTags(f,f.child)
            ||!effect.is(h)||effect.getDuration()!=LIFE||effect.getAmplifier()!=0||t.hasEffect(h))return false;
        if(!(effect instanceof TensuraMobEffectInstance source)||!stock.getAsBoolean()||t.getEffect(h)!=effect||source.tensura$hasSource()&&!a.getUUID().equals(source.tensura$getSource()))return false;
        f.effect=effect;f.installed=true;return true;
    }
    private static Cast find(Entity b){return b instanceof Endermite e?BODIES.get(e):null;}
    private static boolean body(Cast f){
        var c=f.child;
        return f.committed&&c!=null&&f.w().getGameTime()<f.started+LIFE&&f.w().getEntity(c.getUUID())==c
            &&c.level()==f.w()&&c.isAlive()&&!c.isRemoved()&&!c.isNoAi()&&dry(c)&&bodyTags(f,c)&&pair(f)
            &&c.getMainHandItem().isEmpty()&&c.getOffhandItem().isEmpty()&&c.distanceToSqr(f.t)<=256D&&cleanCorridor(f,c.position(),f.t.position())
            &&f.effect!=null&&c.getEffect(TensuraMobEffects.getReference(TensuraMobEffects.MIND_CONTROL))==f.effect;
    }
    public static boolean marked(Entity e){return find(e)!=null;}
    private static boolean ours(Cast f,Endermite e){
        var tag=e.getPersistentData();var ep=TensuraStorages.getExistenceFrom(e);var owner=f.a().getUUID();
        return tag.hasUUID(OWNER)&&owner.equals(tag.getUUID(OWNER))&&tag.getLong(UNTIL)==f.started+LIFE
            &&ep!=null&&ep.isSkippingEPDrop()&&ep.getPermanentOwner()==null
            &&(ep.getSummoner()==null||owner.equals(ep.getSummoner()))
            &&(ep.getTemporaryOwner()==null||owner.equals(ep.getTemporaryOwner()));
    }
    private static void retire(Cast f,Endermite e){
        if(e==null||BODIES.get(e)!=f)return;
        if(!e.isRemoved()&&e.level()==f.w()&&f.w().getEntity(e.getUUID())==e&&ours(f,e))e.discard();
        BODIES.remove(e,f);
    }
    public static void thrallTick(Entity e,Runnable stock){
        var f=find(e);if(f==null){stock.run();return;}
        if(!f.committed){return;}
        if(!body(f)){
            // At an actual deadline let the native five-tick expiry/discard execute first.
            if(f.w().getGameTime()>=f.started+LIFE&&f.w().getGameTime()<=f.started+LIFE+4L&&ours(f,f.child))stock.run();
            else retire(f,f.child);
            return;
        }
        if(BODY_TICK.get()!=null)return;
        BODY_TICK.set(f);try{stock.run();}finally{BODY_TICK.remove();}
    }
    public static List<LivingEntity> bodyTargets(ServerLevel w,LivingEntity a,Vec3 p,double n,boolean los,Supplier<List<LivingEntity>> stock){
        var f=BODY_TICK.get();if(f==null)return stock.get();
        if(w!=f.w()||a!=f.a()||!p.equals(f.child.position())||n!=16D||los||!body(f))return List.of();
        return stock.get().stream().filter(x->x==f.t).toList();
    }
    static void target(LivingChangeTargetEvent e){
        var f=find(e.getEntity());if(f==null||e.isCanceled()||e.getNewAboutToBeSetTarget()==null)return;
        if(e.getNewAboutToBeSetTarget()!=f.t||!body(f)||!f.child.hasLineOfSight(f.t))e.setCanceled(true);
    }
    private static boolean meleeAuthority(Cast f,Mob p){
        return BODIES.get(p)==f&&p.getTarget()==f.t&&body(f)&&p.hasLineOfSight(f.t)&&p.isWithinMeleeAttackRange(f.t);
    }
    public static LivingEntity targetCommit(Mob p,LivingEntity t){
        var f=find(p);
        return f==null||t==null||t==f.t&&body(f)&&p.hasLineOfSight(t)?t:null;
    }
    public static void meleeImpulse(Mob p,LivingEntity t,Runnable stock){
        var f=find(p);if(f==null){stock.run();return;}
        if(t!=f.t||!meleeAuthority(f,p)||f.nativeMelee==null||f.nativeMeleeAt!=f.w().getGameTime())return;
        var s=f.nativeMelee;f.nativeMelee=null;
        ScopedNativePegasusContactFrame.externalImpulse(p,t,s,()->meleeAuthority(f,p),stock);
    }
    public static boolean melee(Mob p,Entity victim,DamageSource s,float n,BooleanSupplier stock){
        var f=find(p);if(f==null)return stock.getAsBoolean();
        if(victim!=f.t||p.getTarget()!=f.t||!body(f)||!p.hasLineOfSight(f.t)||!p.isWithinMeleeAttackRange(f.t)
            ||s.getEntity()!=p||s.getDirectEntity()!=p||!s.is(DamageTypes.MOB_ATTACK)||!Float.isFinite(n)||n<=0F||n>2F)return false;
        boolean hit=ScopedNativePegasusContactFrame.external(f.t,s,p,n,()->meleeAuthority(f,p),stock);
        if(hit){f.nativeMelee=s;f.nativeMeleeAt=f.w().getGameTime();f.contact=true;}
        return hit;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getEntity() instanceof Endermite t){BODIES.remove(t);if(t.getRemovalReason()!=Entity.RemovalReason.KILLED)PENDING.remove(t);}
        if(e.getEntity() instanceof GoblinEntity a){OWNED.remove(a);PENDING.values().removeIf(r->r.a==a);}
    }
    static void cleanup(ServerTickEvent.Post e){
        var server=e.getServer();
        OWNED.values().removeIf(r->r.w.getServer()==server&&!row(r));
        PENDING.values().removeIf(r->r.w.getServer()==server&&(r.event.isCanceled()||r.dead.getHealth()>0F||r.dead.isRemoved()
            ||ScopedCorpseRiteAccess.clock()-r.row.when()>40));
    }
    static void stop(ServerStoppedEvent e){
        var s=e.getServer();
        OWNED.values().removeIf(r->r.w.getServer()==s);PENDING.values().removeIf(r->r.w.getServer()==s);BODIES.values().removeIf(f->f.w().getServer()==s);
    }
}
