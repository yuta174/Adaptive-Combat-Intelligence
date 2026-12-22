package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.battlewill.ArtSupport;
import com.github.hvnbael.trnightmare.ability.battlewill.killingarts.BurningBulletArt;
import com.github.hvnbael.trnightmare.ability.battlewill.killingarts.DraconicBurstArt;
import com.github.hvnbael.trnightmare.ability.skill.ultimate.TrueDragonGrief;
import dev.tensura.aci.mixin.ScopedKillingArtsAccess;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.battlewill.Battlewill;
import io.github.manasmods.tensura.damage.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Real already-learned standalone Killing Arts, not Killing Arts Style grants or boss calls. */
public enum ScopedKillingArts implements AciApi.Adapter {
    BULLET("burning_bullet","BurningBulletArt",17500D,17500D,4),
    BURST("draconic_burst","DraconicBurstArt",0D,20000D,8);
    public static final String PREFIX="com.github.hvnbael.trnightmare.ability.battlewill.killingarts.",
        BULLET_TYPE=PREFIX+"BurningBulletArt", BURST_TYPE=PREFIX+"DraconicBurstArt";
    private static final ResourceLocation STYLE=ResourceLocation.parse("trnightmare:killing_arts_style");
    private static final class Pin {static final boolean OK=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11)
        &&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();}
    public interface Woven {}
    public interface NativeRow {LivingEntity aci$user();ServerLevel aci$level();}
    public interface Barrage extends NativeRow {
        ManasSkillInstance aci$cooldown();int aci$cooldownMode();int aci$punches();int aci$wait();
        LivingEntity aci$target();DamageSource aci$source();
    }
    public interface Shot extends NativeRow {
        DamageSource aci$source();float aci$damage();Vec3 aci$velocity();Vec3 aci$position();int aci$life();
    }
    public interface Charge extends NativeRow {
        ManasSkillInstance aci$art();ManasSkillInstance aci$style();int aci$artMode();int aci$styleMode();int aci$charge();
    }
    private final ResourceLocation id;private final String type;private final double mp,ap;private final int cd;
    ScopedKillingArts(String path,String type,double mp,double ap,int cd){
        id=ResourceLocation.parse("trnightmare:"+path);this.type=type;this.mp=mp;this.ap=ap;this.cd=cd;
    }
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    private static final class Cast {
        final ScopedKillingArts lane;final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key,shots;
        final long start;NativeRow windup;DamageSource fireSource;
        int launched;
        boolean entered,attempted,paid,armed,revoked,cooled;
        Cast(ScopedKillingArts lane,Mob a,Mob t,ManasSkillInstance i,int key){
            this.lane=lane;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();start=w.getGameTime();
            shots=i.isMastered(a)?24:8;
        }
    }
    private record Flight(Cast cast,Shot shot,long started){}
    private static final class Step {
        final Cast f;final Flight flight;final Vec3 from,to;final float expected;
        Vec3 end; boolean queried,reset,hit,accepted,ignited,impulse,motion;
        Step(Cast f,Flight flight,Vec3 from,Vec3 to,float expected){
            this.f=f;this.flight=flight;this.from=from;this.to=to;this.expected=expected;
        }
    }
    private static final ThreadLocal<Cast> START=new ThreadLocal<>(), WINDUP=new ThreadLocal<>();
    private static final ThreadLocal<Step> STEP=new ThreadLocal<>();
    private static final Map<NativeRow,Cast> ROOTS=new IdentityHashMap<>();
    private static final Map<Shot,Flight> FLIGHTS=new IdentityHashMap<>();
    private static final Map<Mob,Cast> LIFE=new IdentityHashMap<>();
    static ScopedKillingArts adapter(ManasSkillInstance i){
        if(i==null||!Settings.experimentalKillingArts||!Settings.enabled||!Settings.verifiedDefaults||!Settings.nightmaresMagic
            ||Settings.legacyNativeAdapters||!Pin.OK||i.getModes()!=1||!(i.getSkill() instanceof Battlewill)
            ||!(i.getSkill() instanceof Woven))return null;
        for(var r:values())if(r.id.equals(i.getSkillId())&&i.getSkill().getClass().getName().equals(PREFIX+r.type))return r;
        return null;
    }
    private static boolean config(ScopedKillingArts r,Mob a,ManasSkillInstance i){
        var all=io.github.manasmods.manascore.config.ConfigRegistry.getConfig(com.github.hvnbael.trnightmare.config.ability.battlewill.NightmareBattlewillConfig.class);var c=all==null?null:all.KillingArts;var s=(Battlewill)i.getSkill();
        if(c==null||s.getMagiculeCost(a,i,0)!=r.mp||s.getAuraCost(a,i,0)!=r.ap)return false;
        if(r==BULLET)return c.burningBulletMagiculeCost==17500D&&c.burningBulletAuraCost==17500D&&c.burningBulletDamage==125F
            &&c.burningBulletPunches==8&&c.burningBulletPunchesMastered==24&&c.burningBulletInterval==2
            &&c.burningBulletSpeed==1.8D&&c.burningBulletRange==32D&&c.burningBulletCooldown==4;
        return c.draconicBurstAuraCost==20000D&&c.draconicBurstChargeTicks==12&&c.draconicBurstRadius==6D
            &&c.draconicBurstReach==4.5D&&c.draconicBurstKnockback==2.5D&&c.draconicBurstCooldown==8
            &&c.draconicBurstMultiplier==5D&&c.draconicBurstMultiplierMastered==8D;
    }
    private static boolean terrain(ScopedKillingArts r,ServerLevel w){
        return r==BULLET?!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING):!TrueDragonGrief.allowed(w);
    }
    private static boolean pair(ScopedKillingArts r,Mob a,Mob t,ManasSkillInstance i){
        if(r==null||adapter(i)!=r||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()||a.isRemoved()||t.isRemoved()
            ||a.getTarget()!=t||t.getTarget()!=a||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()
            ||t.isInvulnerable()||!t.isPickable()||a.isVehicle()||t.isVehicle()||a.isPassenger()||t.isPassenger()
            ||a.isSleeping()||a.isUsingItem()||a.isInLiquid()||t.isInLiquid()||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!a.canAttack(t)||a.isAlliedTo(t)||StockCastOwnership.blocksAci(a)||StockCastOwnership.blocksAci(t)
            ||NativeOrigins.changing(a)||NativeOrigins.changing(t)||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)
            ||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned(t)||DragonForceModes.carrying(a)
            ||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null||!terrain(r,w)
            ||i.isSubInstance()||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||!i.canInteractSkill(a)
            ||!Double.isFinite(i.getMastery())||i.getMastery()<0D||!config(r,a,i))return false;
        if(r==BURST&&(!a.getMainHandItem().isEmpty()||ArtSupport.noForcedMove(t)||!validAttack(a)))return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(r.id).orElse(null)==i&&b.getSkill(STYLE).isEmpty();
    }
    private static boolean validAttack(Mob a){
        double n=a.getAttributeValue(Attributes.ATTACK_DAMAGE);return Double.isFinite(n)&&n>0D&&n<=96D;
    }
    private static boolean funds(ScopedKillingArts r,Mob a,ManasSkillInstance i){
        var e=TensuraStorages.getExistenceFrom(a);double m=EnergyHelper.getMaxMagicule(a),p=EnergyHelper.getMaxAura(a);
        return !a.hasInfiniteMaterials()&&e!=null&&Double.isFinite(p)&&p>0D&&Double.isFinite(m)&&m>0D
            &&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())&&e.getAura()>=r.ap+Math.max(1D,p*.1D)
            &&(r.mp==0D||e.getMagicule()>=r.mp+Math.max(1D,m*.1D))&&i.canActivateSkill(a,0)&&!i.onCoolDown(0);
    }
    private static boolean busy(Mob a){
        var f=LIFE.get(a);
        return f!=null&&live(f)||BurningBulletArt.isPunching(a)||DraconicBurstArt.isCharging(a);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=adapter(i);if(!(a.getTarget() instanceof Mob t)||!pair(r,a,t,i)||!funds(r,a,i)||busy(a)||!a.onGround()
            ||!a.hasLineOfSight(t)||a.distanceToSqr(t)<(r==BULLET?9D:0D)||a.distanceToSqr(t)>r.range(a,i)*r.range(a,i))return false;
        return r!=BULLET||ScopedFlameBurn.vacant(t)&&!t.fireImmune()&&t instanceof ScopedFlameBurn.CounterHook
            &&t instanceof ScopedFlameBurn.RelayHook;
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public boolean pressed(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double range(Mob a,ManasSkillInstance i){return this==BULLET?24D:8D;}
    public double priority(){return this==BULLET?75D:72D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    private static boolean loaded(ServerLevel w,AABB box){
        return w.getWorldBorder().isWithinBounds(box)&&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
            BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean clear(ServerLevel w,LivingEntity a,Vec3 from,Vec3 to){
        return w.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()==HitResult.Type.MISS;
    }
    private static Vec3 center(Mob a){return a.getEyePosition().add(a.getLookAngle().normalize().scale(4.5D));}
    private static boolean opportunity(ScopedKillingArts r,Mob a,Mob t){
        var w=(ServerLevel)a.level();var start=a.getEyePosition();
        if(r==BURST){
            var pos=center(a);var aim=t.getBoundingBox().getCenter();
            return pos.distanceToSqr(aim)<=36D&&loaded(w,new AABB(start,pos).inflate(6D))
                &&a.hasLineOfSight(t)&&clear(w,a,start,aim);
        }
        return loaded(w,new AABB(start,start.add(a.getViewVector(1F).scale(32D))).inflate(1.5D))
            &&ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,32D,1.5D,true,true,true)==t;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob foe)||t!=a.getTarget()||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,foe.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return opportunity(adapter(i),a,foe);
    }
    private static boolean input(Cast f){
        var s=TensuraStorages.getAbilityFrom(f.a);
        return !f.revoked&&pair(f.lane,f.a,f.t,f.i)&&s!=null&&s.isAbilityInActivePreset(f.key,f.i.getSkill(),0)
            &&Combat.authorizesDirectPress(f.a,f.t,f.i,0)&&opportunity(f.lane,f.a,f.t);
    }
    private static boolean live(Cast f){
        long age=f.w.getGameTime()-f.start;
        return f.armed&&!f.revoked&&LIFE.get(f.a)==f&&age>=0&&age<=(f.lane==BULLET?120L:13L)
            &&pair(f.lane,f.a,f.t,f.i);
    }
    private static boolean settle(Cast f){
        if(!f.armed||!f.paid||LIFE.get(f.a)!=f||f.a.level()!=f.w||!f.w.getServer().isSameThread()
            ||f.w.getEntity(f.a.getUUID())!=f.a||!f.a.isAlive()||f.a.isRemoved()
            ||adapter(f.i)!=f.lane||f.i.shouldRemove()||f.i.isSubInstance()||!f.i.canInteractSkill(f.a)
            ||!NativeOwnership.confirmedUnowned(f.a)||StockCastOwnership.blocksAci(f.a)
            ||f.w.getGameTime()-f.start>(f.lane==BULLET?30L:13L))return false;
        var b=SkillAPI.getSkillsFrom(f.a);return b!=null&&b.getSkill(f.lane.id).orElse(null)==f.i
            &&b.getSkill(STYLE).isEmpty()&&config(f.lane,f.a,f.i);
    }
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier stock){
        if(START.get()!=null||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var f=new Cast(adapter(i),a,foe,i,key);START.set(f);
        try{
            f.armed=stock.getAsBoolean()&&f.paid&&f.windup!=null&&input(f);
            if(f.armed)LIFE.put(a,f);
            return f.armed;
        }catch(Declined no){return false;}finally{
            START.remove();if(!f.armed){f.revoked=true;if(f.windup!=null){roots(f.lane).remove(f.windup);ROOTS.remove(f.windup);}}
        }
    }
    public static void perform(ScopedKillingArts lane,ManasSkillInstance i,LivingEntity a,int mode,
            ManasSkillInstance style,int styleMode,Runnable stock){
        var f=START.get();
        if(f==null||f.a!=a){stock.run();return;}
        if(f.lane==lane&&f.i==i&&i==style&&mode==0&&styleMode==0&&!f.entered&&input(f)){
            f.entered=true;stock.run();
        }
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var f=START.get();if(f==null||f.a!=a)return stock.getAsBoolean();
        if(f.i!=i||mode!=0||!f.entered||f.attempted||!input(f)||!funds(f.lane,f.a,i)||busy(f.a))return true;
        f.attempted=true;var e=TensuraStorages.getExistenceFrom(a);double m=e.getMagicule(),p=e.getAura();
        f.paid=!stock.getAsBoolean()&&TensuraStorages.getExistenceFrom(a)==e
            &&Math.abs(m-e.getMagicule()-f.lane.mp)<1e-6&&Math.abs(p-e.getAura()-f.lane.ap)<1e-6;
        return !f.paid||!input(f);
    }
    public static Object selected(LivingEntity a,Supplier<Object> stock){
        var f=START.get();if(f==null||f.a!=a)return stock.get();
        var t=stock.get();if(!f.paid||f.lane!=BULLET||!input(f)||t!=f.t)throw new Declined();
        return t;
    }
    private static boolean source(Cast f,DamageSource d){
        return d!=null&&d.getEntity()==f.a&&d.getDirectEntity()==f.a
            &&d.is(f.lane==BULLET?TensuraDamageTypes.FIRE_ELEMENTAL:DamageTypes.MOB_ATTACK)
            &&d instanceof TensuraDamageSource s&&s.tensura$getAbilityInstance()==f.i&&s.tensura$getAbilityMode()==0;
    }
    private static List<Object> roots(ScopedKillingArts lane){
        return lane==BULLET?ScopedKillingArtsAccess.Bullet.aci$barrages():ScopedKillingArtsAccess.Burst.aci$charges();
    }
    public static boolean root(List<?> list,Object row,BooleanSupplier stock){
        var f=START.get();if(f==null)return stock.getAsBoolean();
        if(!(row instanceof NativeRow n)||n.aci$user()!=f.a)return stock.getAsBoolean();
        if(!f.paid||!f.entered||f.windup!=null||!input(f)||n.aci$level()!=f.w||list!=roots(f.lane))throw new Declined();
        if(f.lane==BULLET){
            if(!(n instanceof Barrage b)||b.aci$cooldown()!=f.i||b.aci$cooldownMode()!=0||b.aci$target()!=f.t
                ||b.aci$punches()!=f.shots||b.aci$wait()!=0||!source(f,b.aci$source()))throw new Declined();
            f.fireSource=b.aci$source();
        }else if(!(n instanceof Charge c)||c.aci$art()!=f.i||c.aci$style()!=f.i||c.aci$artMode()!=0
            ||c.aci$styleMode()!=0||c.aci$charge()!=12)throw new Declined();
        if(!stock.getAsBoolean()||!list.contains(row))throw new Declined();
        f.windup=n;ROOTS.put(n,f);return true;
    }
    public static void scanner(MinecraftServer server,boolean shots,Runnable stock){
        if(shots)ScopedKillingArtsAccess.Bullet.aci$bullets().removeIf(x->x instanceof Shot b&&b.aci$level().getServer()==server
            &&FLIGHTS.containsKey(b)&&(!live(FLIGHTS.get(b).cast)||!segment(b,FLIGHTS.get(b).cast)));
        else for(var r:values())roots(r).removeIf(x->x instanceof NativeRow n&&n.aci$level().getServer()==server
            &&ROOTS.containsKey(n)&&!live(ROOTS.get(n))
            &&(!(n instanceof Barrage)||!settle(ROOTS.get(n))));
        var q=STEP.get();var f=WINDUP.get();STEP.remove();WINDUP.remove();
        try{stock.run();}finally{
            if(q!=null)STEP.set(q);else STEP.remove();if(f!=null)WINDUP.set(f);else WINDUP.remove();
            ROOTS.keySet().removeIf(x->!roots(ROOTS.get(x).lane).contains(x));
            FLIGHTS.keySet().removeIf(x->!ScopedKillingArtsAccess.Bullet.aci$bullets().contains(x));
            LIFE.entrySet().removeIf(e->!live(e.getValue())
                &&(!ROOTS.containsKey(e.getValue().windup)||!settle(e.getValue())));
        }
    }
    public static Object nextRoot(Object row){
        WINDUP.remove();if(row instanceof NativeRow n){var f=ROOTS.get(n);if(f!=null)WINDUP.set(f);}
        return row;
    }
    public static void fire(Object row,Runnable stock){
        var f=WINDUP.get();if(f==null){stock.run();return;}
        if(row!=f.windup||!(row instanceof Barrage b)||!live(f)||b.aci$target()!=f.t||b.aci$source()!=f.fireSource
            ||b.aci$punches()!=f.shots-f.launched||!f.a.hasLineOfSight(f.t)){f.revoked=true;return;}
        try{stock.run();}catch(Declined blocked){f.revoked=true;}
    }
    private static boolean segment(Shot b,Cast f){
        var loc=b.aci$position();var vel=b.aci$velocity();
        return loc!=null&&vel!=null&&Double.isFinite(loc.x)&&Double.isFinite(loc.y)&&Double.isFinite(loc.z)
            &&Math.abs(vel.length()-1.8D)<1e-6&&b.aci$life()>0&&b.aci$life()<=18
            &&loaded(f.w,new AABB(loc,loc.add(vel)).inflate(.7D));
    }
    public static boolean bullet(List<?> list,Object row,BooleanSupplier stock){
        var f=WINDUP.get();if(f==null)return stock.getAsBoolean();
        if(!live(f)||f.lane!=BULLET||f.launched>=f.shots||list!=ScopedKillingArtsAccess.Bullet.aci$bullets()
            ||!(row instanceof Shot b)||b.aci$user()!=f.a||b.aci$level()!=f.w||b.aci$source()!=f.fireSource
            ||b.aci$damage()!=125F||b.aci$life()!=18||!segment(b,f))throw new Declined();
        if(!stock.getAsBoolean()||!list.contains(row))throw new Declined();
        f.launched++;FLIGHTS.put(b,new Flight(f,b,f.w.getGameTime()));return true;
    }
    public static Object nextBullet(Object row){
        STEP.remove();
        if(row instanceof Shot b){var f=FLIGHTS.get(b);if(f!=null){
            Vec3 from=b.aci$position();STEP.set(new Step(f.cast,f,from,from.add(b.aci$velocity()),125F));
        }}
        return row;
    }
    public static BlockHitResult clip(ServerLevel w,ClipContext c,Supplier<BlockHitResult> stock){
        var q=STEP.get();if(q==null)return stock.get();
        if(!live(q.f)||w!=q.f.w||q.flight==null||!segment(q.flight.shot,q.f)){
            q.f.revoked=true;
            return BlockHitResult.miss(q.from,net.minecraft.core.Direction.UP,BlockPos.containing(q.from));
        }
        var hit=stock.get();q.end=hit.getType()==HitResult.Type.MISS?q.to:hit.getLocation();return hit;
    }
    public static void release(Object row,Runnable stock){
        var f=row instanceof NativeRow n?ROOTS.get(n):null;
        if(f==null){stock.run();return;}
        if(f.lane!=BURST||!(row instanceof Charge c)||c.aci$charge()!=0||row!=f.windup||!live(f)||!opportunity(BURST,f.a,f.t))return;
        float amount=(float)(f.a.getAttributeValue(Attributes.ATTACK_DAMAGE)*(f.i.isMastered(f.a)?8D:5D));
        var prev=STEP.get();var pos=center(f.a);STEP.set(new Step(f,null,pos,pos,amount));
        try{stock.run();}finally{if(prev!=null)STEP.set(prev);else STEP.remove();}
    }
    public static <T extends LivingEntity> List<T> query(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,Supplier<List<T>> stock){
        var q=STEP.get();if(q==null)return stock.get();
        if(!live(q.f)||q.queried||w!=q.f.w||!type.equals(LivingEntity.class)||!loaded(w,box))return List.of();
        if(q.f.lane==BULLET){
            if(q.end==null||q.flight==null||w.getGameTime()-q.flight.started<0L||w.getGameTime()-q.flight.started>=18L
                ||!box.equals(new AABB(q.from,q.end).inflate(.6D)))return List.of();
            q.queried=true;
            // Keep native nearest hit selection. A foreign winner still terminates the bullet without writes.
            return stock.get();
        }
        if(!box.equals(new AABB(q.from,q.from).inflate(6D))||!opportunity(BURST,q.f.a,q.f.t))return List.of();
        q.queried=true;return stock.get().stream().filter(e->e==q.f.t).toList();
    }
    private static boolean target(Step q,LivingEntity t){
        if(t!=q.f.t||!q.queried||!live(q.f))return false;
        if(q.f.lane==BURST)return t.getBoundingBox().getCenter().distanceToSqr(q.from)<=36D
            &&clear(q.f.w,q.f.a,q.f.a.getEyePosition(),t.getBoundingBox().getCenter());
        return q.end!=null&&q.flight!=null&&q.flight.shot.aci$source()==q.f.fireSource
            &&t.getBoundingBox().inflate(.3D).clip(q.from,q.end).isPresent();
    }
    public static boolean reset(LivingEntity t,int n){
        var q=STEP.get();return q==null||n==0&&!q.reset&&target(q,t)&&(q.reset=true);
    }
    public static boolean hit(LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var q=STEP.get();if(q==null)return stock.getAsBoolean();
        if(!q.reset||q.hit||!target(q,t)||amount!=q.expected||!source(q.f,d)
            ||q.f.lane==BULLET&&d!=q.f.fireSource)return false;
        q.hit=true;STEP.remove();
        try{q.accepted=stock.getAsBoolean();}finally{STEP.set(q);}
        Combat.directOutcome(q.f.a,q.f.t,q.f.lane.id,q.accepted);return q.accepted;
    }
    public static void ignite(LivingEntity t,float v,Runnable stock){
        var q=STEP.get();if(q==null){stock.run();return;}
        if(q.f.lane!=BULLET||v!=3F||!q.hit||q.ignited||!target(q,t))return;
        q.ignited=true;ScopedFlameBurn.nativeIgnition(q.f,t,60,()->live(q.f),stock);
    }
    public static void movement(LivingEntity t,Vec3 move,Runnable stock){
        var q=STEP.get();if(q==null){stock.run();return;}
        if(q.f.lane!=BURST||!q.hit||q.motion||!target(q,t)||ArtSupport.noForcedMove(t))return;
        var to=t.getBoundingBox().getCenter().subtract(q.from);
        var forward=q.f.a.getLookAngle().normalize();
        var force=to.add(forward.scale(6D*.5D)).normalize().scale(2.5D);
        var expected=t.getDeltaMovement().add(force.x,.35D+2.5D*.12D,force.z);
        if(!move.equals(expected)||!loaded(q.f.w,t.getBoundingBox().expandTowards(move)))return;
        q.motion=true;stock.run();
    }
    public static boolean impulse(LivingEntity t,boolean value){
        var q=STEP.get();return q==null||q.f.lane==BURST&&q.motion&&value&&!q.impulse&&target(q,t)&&(q.impulse=true);
    }
    public static boolean grief(BooleanSupplier stock){return STEP.get()==null&&stock.getAsBoolean();}
    public static void cooldown(ManasSkillInstance i,int cd,int mode,Runnable stock){
        var q=STEP.get();var f=q==null?WINDUP.get():q.f;
        if(f==null){stock.run();return;}
        if(!settle(f)||f.cooled||i!=f.i||mode!=0||cd!=f.lane.cd
            ||(q==null?!(f.windup instanceof Barrage b)||b.aci$punches()>0:!q.hit))return;
        stock.run();f.cooled=i.getCoolDown(0)==cd;
    }
    public static boolean mastery(LivingEntity a,ManasSkillInstance i){
        var f=START.get();if(f!=null&&f.a==a)return f.lane==BULLET&&f.i==i&&f.paid&&f.windup!=null&&input(f);
        var q=STEP.get();return q==null||q.f.lane==BURST&&q.f.i==i&&q.f.a==a&&q.f.cooled&&settle(q.f);
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        revoke(w,f->e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread())revoke(w,f->e.getEntity()==f.a||e.getEntity()==f.t);
    }
    private static void revoke(ServerLevel w,Predicate<Cast> p){
        var active=START.get();if(active!=null&&w==active.w&&p.test(active))active.revoked=true;
        for(var f:List.copyOf(LIFE.values()))if(f.w==w&&p.test(f)){f.revoked=true;ScopedFlameBurn.revokeByBody(f);}
    }
    static void stop(ServerStoppedEvent e){
        var server=e.getServer();
        for(var r:values())roots(r).removeIf(x->x instanceof NativeRow n&&n.aci$level().getServer()==server&&ROOTS.containsKey(n));
        ScopedKillingArtsAccess.Bullet.aci$bullets().removeIf(x->x instanceof Shot b&&b.aci$level().getServer()==server&&FLIGHTS.containsKey(b));
        ROOTS.entrySet().removeIf(x->x.getValue().w.getServer()==server);
        FLIGHTS.entrySet().removeIf(x->x.getValue().cast.w.getServer()==server);
        LIFE.entrySet().removeIf(x->x.getValue().w.getServer()==server);
    }
}
