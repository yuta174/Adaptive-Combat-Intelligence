package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.wind.SkyDashMagic;
import dev.tensura.aci.mixin.ScopedNativePegasusContactFrame;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.world.TensuraGameRules;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Exact paid native dash and reversal of one genuinely incoming ordinary Skeleton arrow. */
public enum ScopedSkyDash implements AciApi.Adapter {
    INPUT;
    public static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.wind.SkyDashMagic";
    static final ResourceLocation ID=ResourceLocation.parse("trnightmare:sky_dash");
    private static final int CHANT=40,MAX=80,RETURN=6,COOL=2;
    private static final double COST=1500D,DRAG=(double).99F,GRAVITY=.05D;
    private static final class Pin {static final boolean OK=VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
        &&OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);}
    private static final class Denied extends RuntimeException {Denied(){super(null,null,false,false);}}
    public interface Woven {}
    public interface ProjectileState {boolean aci$leftOwner();}
    public interface ArrowState {boolean aci$inGround();}
    private record Shot(Run owner,long born) {}
    private static final class Run {
        final GoblinEntity a;final Skeleton t;final ManasSkillInstance i;final ServerLevel w;final int key;final long born;
        TickingSkill held;int age=-1;boolean revoked;Arrow reversed;
        Run(GoblinEntity a,Skeleton t,ManasSkillInstance i,int k){
            this.a=a;this.t=t;this.i=i;key=k;w=(ServerLevel)a.level();born=w.getGameTime();
        }
    }
    private static final class Input {
        final Run f;final Arrow b;final long at;final Vec3 bodyPos,oldArrow,expected;
        boolean real,paid,push,scan,reverse;
        Input(Run f,Arrow b){this.f=f;this.b=b;at=f.w.getGameTime();bodyPos=f.a.position();oldArrow=b.getDeltaMovement();expected=motion(f.a);}
    }
    private static final class Return {
        final Run f;final Arrow b;final long at;final Vec3 bodyPos,arrowStart,velocity;
        int ticks;boolean hit,damage;DamageSource raw;
        Return(Input i){f=i.f;b=i.b;at=i.at;bodyPos=i.bodyPos;arrowStart=b.position();velocity=b.getDeltaMovement();}
    }
    private static final Map<Mob,Run> ACTIVE=new IdentityHashMap<>();
    private static final Map<Arrow,Shot> SHOTS=new WeakHashMap<>();
    private static final Map<Arrow,Return> RET=new IdentityHashMap<>();
    private static final ThreadLocal<Input> INPUT_SCOPE=new ThreadLocal<>();
    private static final ThreadLocal<Return> FLIGHT=new ThreadLocal<>();
    static ScopedSkyDash adapter(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.experimentalSkyDash&&!Settings.legacyNativeAdapters
            &&Pin.OK&&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof SkyDashMagic
            &&i.getSkill() instanceof Woven&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static boolean exact(ServerLevel w,Entity e){
        return !e.isRemoved()&&e.isAlive()&&e.level()==w&&w.getEntity(e.getUUID())==e&&w.getEntity(e.getId())==e;
    }
    private static boolean finite(Vec3 x){return x!=null&&Double.isFinite(x.x)&&Double.isFinite(x.y)&&Double.isFinite(x.z);}
    private static boolean same(Vec3 x,Vec3 y){return finite(x)&&finite(y)&&x.distanceToSqr(y)<1e-10;}
    private static boolean loaded(ServerLevel w,AABB b){
        return b.minY>=w.getMinBuildHeight()&&b.maxY<w.getMaxBuildHeight()&&w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean pair(Run f){
        var a=f.a;var t=f.t;var w=f.w;var b=SkillAPI.getSkillsFrom(a);
        return !f.revoked&&adapter(f.i)!=null&&w.getServer().isSameThread()&&!w.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
            &&!TensuraGameRules.canSkillGrief(w)&&a.getClass()==GoblinEntity.class&&t.getClass()==Skeleton.class&&t.getType()==EntityType.SKELETON
            &&exact(w,a)&&exact(w,t)&&a.getTarget()==t&&t.getTarget()==a&&a.canAttack(t)
            &&!a.isNoAi()&&!a.isBaby()&&!t.isNoAi()&&!a.isPassenger()&&!t.isPassenger()&&!a.isVehicle()&&!t.isVehicle()
            &&!a.isInLiquid()&&!t.isInLiquid()&&!a.isSleeping()&&!a.isUsingItem()&&!a.isShiftKeyDown()&&!a.onClimbable()&&!a.isFallFlying()
            &&!t.isInvulnerable()&&t.isPickable()&&!t.isOnFire()&&t.getMainHandItem().is(Items.BOW)&&!t.getMainHandItem().isEnchanted()
            &&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&Combat.eligibleBaseDelayedAttack(a,t)&&Combat.ordinaryMovementMob(a)
            &&!StockCastOwnership.blocksAci(a)&&!StockCastOwnership.blocksAci(t)&&!NativeOrigins.changing(a)&&!NativeOrigins.changing(t)
            &&NativeOwnership.confirmedUnowned(a)&&NativeOwnership.confirmedUnowned(t)&&NativeOwnership.singleOwnerLane(a,t,null)
            &&!SerpentLance.summoned(a)&&!SerpentLance.summoned(t)&&w.players().stream().noneMatch(p->p.distanceToSqr(a)<4096D||p.distanceToSqr(t)<4096D)
            &&a.distanceToSqr(t)>9D&&a.distanceToSqr(t)<=81D&&b!=null&&b.getSkill(ID).orElse(null)==f.i
            &&!f.i.isTemporarySkill()&&!f.i.isSubInstance()&&!f.i.shouldRemove()&&!f.i.isToggled()&&f.i.canInteractSkill(a)&&ScopedNuclearProtection.clear(t);
    }
    private static boolean funds(Run f){
        if(!(f.i.getSkill() instanceof SkyDashMagic s))return false;
        var x=TensuraStorages.getExistenceFrom(f.a);double cap=EnergyHelper.getMaxMagicule(f.a);
        return x!=null&&!f.a.hasInfiniteMaterials()&&Double.isFinite(cap)&&cap>0D&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())
            &&x.getMagicule()>=COST+Math.max(1D,cap*.1D)&&!f.i.onCoolDown(0)&&f.i.canActivateSkill(f.a,0)
            &&!s.isCastingBlocked(f.i,f.a)&&s.getCastingTime(f.i,f.a)==CHANT&&s.getMagiculeCost(f.a,f.i,0)==COST&&s.getAuraCost(f.a,f.i,0)==0D;
    }
    private static boolean slot(Run f){
        var b=TensuraStorages.getAbilityFrom(f.a);return b!=null&&b.isAbilityInActivePreset(f.key,f.i.getSkill(),0);
    }
    private static boolean held(Run f,TickingSkill row,int age){
        var b=SkillAPI.getSkillsFrom(f.a);return row!=null&&row==f.held&&row.getDuration()==age&&b!=null
            &&b.getHeldSkills().size()==1&&b.getHeldSkills().getFirst()==row&&row.matches(f.i.getSkill(),0,f.key);
    }
    private static boolean plain(Arrow b){
        var weapon=b.getWeaponItem();
        return b.getClass()==Arrow.class&&b.getPickupItemStackOrigin().is(Items.ARROW)&&b.getColor()==-1&&!b.isCritArrow()
            &&b.getPierceLevel()==0&&!b.isOnFire()&&!b.isNoGravity()&&!b.isInWaterOrRain()
            &&(weapon==null||weapon.is(Items.BOW)&&!weapon.isEnchanted())&&b.getBaseDamage()>0D&&b.getBaseDamage()<=4D
            &&(Object)b instanceof ArrowState x&&!x.aci$inGround();
    }
    private static boolean incoming(Run f,Arrow b){
        var shot=SHOTS.get(b);var v=b.getDeltaMovement();var a=b.position();
        if(shot==null||shot.owner!=f||f.w.getGameTime()-shot.born>12||!plain(b)||!exact(f.w,b)||b.getOwner()!=f.t
            ||!((Object)b instanceof ProjectileState p)||!p.aci$leftOwner()||!finite(v)||v.lengthSqr()<.25D||v.lengthSqr()>4D)return false;
        var end=a.add(v.scale(2D));
        return f.t.getHealth()>8F&&!f.a.getBoundingBox().contains(a)&&f.a.getBoundingBox().inflate(.27D).clip(a,end).isPresent()
            &&clear(f,b,a,end,true)&&path(f,b,a,v.scale(-1D),RETURN);
    }
    private static boolean clear(Run f,Arrow arrow,Vec3 a,Vec3 end,boolean towards){
        if(!finite(a)||!finite(end))return false;var b=new AABB(a,end).inflate(.65D);
        if(!loaded(f.w,b)||f.w.clip(new ClipContext(a,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,arrow)).getType()!=HitResult.Type.MISS)return false;
        return f.w.getEntities(arrow,b,e->e.isAlive()&&!e.isSpectator()&&e.isPickable()&&e!=(towards?f.a:f.t)).isEmpty();
    }
    private static boolean path(Run f,Arrow arrow,Vec3 at,Vec3 v,int limit){
        if(!finite(v)||v.lengthSqr()<.2D||v.lengthSqr()>4D)return false;
        for(int tick=0;tick<limit;tick++){
            Vec3 end=at.add(v);
            if(!clear(f,arrow,at,end,false))return false;
            if(f.t.getBoundingBox().inflate(.2D).contains(at)||f.t.getBoundingBox().inflate(.2D).clip(at,end).isPresent())return true;
            at=end;v=v.scale(DRAG).subtract(0D,GRAVITY,0D);
        }
        return false;
    }
    private static Arrow choose(Run f){
        var box=f.a.getBoundingBox().inflate(6D);
        if(!loaded(f.w,box))return null;
        // Do not strip additional native projectile outputs to make a partial cast look complete.
        var stock=f.w.getEntitiesOfClass(Projectile.class,box,b->!b.isRemoved());
        return stock.size()==1&&stock.getFirst() instanceof Arrow b&&incoming(f,b)?b:null;
    }
    private static Vec3 motion(LivingEntity a){
        var q=a.getLookAngle().normalize();q=new Vec3(q.x,Math.max(.2D,q.y),q.z).normalize();
        var v=a.getDeltaMovement();var h=a.onGround()?1.35D:1.1D;var y=a.onGround()?.75D:.45D;
        return new Vec3(v.x*.25D+q.x*h,Math.max(0D,v.y)*.35D+q.y*y,v.z*.25D+q.z*h);
    }
    private static boolean safe(Run f,Vec3 v){
        if(!finite(v)||v.horizontalDistanceSqr()<=.5D||v.horizontalDistanceSqr()>3D||v.y<=0||v.y>.55D)return false;
        var a=f.a;var start=a.getBoundingBox();var m=new Vec3(v.x,0D,v.z);
        var room=start.minmax(start.move(m.scale(4D))).inflate(1.2D,1.9D,1.2D);
        if(!loaded(f.w,room)||!f.w.getEntities(a,room,e->e.isAlive()&&e.isPickable()&&!e.isSpectator()&&!(e instanceof Projectile)).isEmpty())return false;
        for(int n=1;n<=8;n++){
            double part=n*.5D;var b=start.move(m.scale(part));var sample=BlockPos.containing(b.getCenter().x,b.minY-.125D,b.getCenter().z);
            if(f.w.getBlockState(sample).getCollisionShape(f.w,sample).isEmpty()
                ||!f.w.noCollision(a,b)||!f.w.noCollision(a,b.move(0D,.8D,0D)))return false;
        }
        return true;
    }
    private static boolean aim(Run f){
        if(!f.a.onGround()||!f.t.onGround()||Math.abs(f.a.getY()-f.t.getY())>.25D)return false;
        var d=f.t.position().subtract(f.a.position()).multiply(1D,0D,1D);
        if(d.lengthSqr()<8D)return false;
        var side=new Vec3(-d.z,0D,d.x).normalize();
        for(var s:List.of(side,side.scale(-1D))){
            f.a.lookAt(Anchor.EYES,f.a.getEyePosition().add(s));f.a.setYHeadRot(f.a.getYRot());
            if(safe(f,motion(f.a)))return true;
        }
        return false;
    }
    private static Run draft(Mob a,LivingEntity t,ManasSkillInstance i,int k){
        return a instanceof GoblinEntity g&&t instanceof Skeleton s&&a.level() instanceof ServerLevel?new Run(g,s,i,k):null;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=ACTIVE.get(a);if(f==null)f=draft(a,a.getTarget(),i,-1);
        return f!=null&&f.i==i&&pair(f)&&funds(f)&&f.a.hasLineOfSight(f.t);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var f=ACTIVE.get(a);if(f==null)f=draft(a,t,i,-1);
        return f!=null&&f.i==i&&f.t==t&&pair(f)&&funds(f)&&aim(f);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){return CHANT;}
    public double range(Mob a,ManasSkillInstance i){return 9D;}
    public double priority(){return 77D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int k,BooleanSupplier stock){
        var f=draft(a,t,i,k);var book=SkillAPI.getSkillsFrom(a);
        if(f==null||book==null||!book.getHeldSkills().isEmpty()||ACTIVE.size()>=16||ACTIVE.containsKey(a)
            ||!pair(f)||!slot(f)||!funds(f)||!aim(f))return false;
        if(!stock.getAsBoolean()||book.getHeldSkills().size()!=1)return false;
        f.held=book.getHeldSkills().getFirst();if(!held(f,f.held,0))return false;
        ACTIVE.put(a,f);return true;
    }
    static boolean drive(Mob a,LivingEntity t,ManasSkillInstance i,TickingSkill row,int k,
                         BooleanSupplier stock,Runnable release){
        var f=ACTIVE.get(a);int n=row.getDuration();
        if(f==null||f.key!=k||f.t!=t||f.i!=i||!held(f,row,n)||!pair(f)||!funds(f)
            ||n!=f.age+1||n>MAX||f.w.getGameTime()-f.born>MAX+2)return false;
        f.age=n;
        if(n>CHANT&&aim(f)&&choose(f)!=null){
            release.run();return false;
        }
        return n<MAX&&stock.getAsBoolean();
    }
    static void finish(Mob a,ManasSkillInstance i){var f=ACTIVE.get(a);if(f!=null&&f.i==i){ACTIVE.remove(a,f);if(f.reversed==null)f.revoked=true;}}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int k,Runnable stock){
        var f=ACTIVE.get(a);
        if(f==null||t!=f.t||i!=f.i||k!=f.key||f.age<=CHANT||!slot(f)||!held(f,f.held,f.age)||!pair(f)||!funds(f)
            ||!aim(f)||INPUT_SCOPE.get()!=null||RET.size()>=16)return false;
        var b=choose(f);if(b==null)return false;var n=new Input(f,b);INPUT_SCOPE.set(n);
        try{
            stock.run();
            if(!n.real||!n.paid||!n.push||!n.scan||!n.reverse||f.i.getCoolDown(0)!=COOL
                ||!same(b.getDeltaMovement(),n.oldArrow.scale(-1D))||!same(a.getDeltaMovement(),n.expected)||b.getOwner()!=f.t)return false;
            f.reversed=b;RET.put(b,new Return(n));SHOTS.remove(b);return true;
        }catch(Denied no){return false;}
        finally{
            // If native intake was vetoed after its velocity write, the arrow has not moved yet.
            if(n.reverse&&f.reversed!=b&&exact(f.w,b)&&b.getOwner()==f.t&&same(b.getDeltaMovement(),n.oldArrow.scale(-1D)))b.setDeltaMovement(n.oldArrow);
            INPUT_SCOPE.remove();
        }
    }
    public static void onRelease(ManasSkillInstance i,LivingEntity a,int age,int key,int mode,Runnable stock){
        var n=INPUT_SCOPE.get();
        if(n==null||n.f.a!=a||n.f.i!=i){
            if(a instanceof Mob m){var f=ACTIVE.get(m);if(f!=null&&f.i==i)return;}
            stock.run();return;
        }
        if(n.real||mode!=0||key!=n.f.key||age!=n.f.age||!authority(n)||choose(n.f)!=n.b)throw new Denied();
        n.real=true;stock.run();
    }
    private static boolean authority(Input n){
        var f=n.f;return f.w.getGameTime()==n.at&&pair(f)&&slot(f)&&same(f.a.position(),n.bodyPos)&&exact(f.w,n.b)&&n.b.getOwner()==f.t;
    }
    public static boolean pay(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var n=INPUT_SCOPE.get();if(n==null||n.f.a!=a||n.f.i!=i)return stock.getAsBoolean();var f=n.f;
        if(mode!=0||n.paid||!n.real||!authority(n)||!funds(f)||!safe(f,n.expected)||choose(f)!=n.b)return true;
        var x=TensuraStorages.getExistenceFrom(a);double mp=x.getMagicule(),ap=x.getAura();
        if(stock.getAsBoolean())return true;
        n.paid=x==TensuraStorages.getExistenceFrom(a)&&Math.abs(mp-x.getMagicule()-COST)<1e-7&&x.getAura()==ap;
        return !n.paid||!authority(n);
    }
    public static void motion(LivingEntity a,double x,double y,double z,Runnable stock){
        var n=INPUT_SCOPE.get();if(n==null||n.f.a!=a){stock.run();return;}
        if(!n.paid||n.push||!authority(n)||!same(n.expected,new Vec3(x,y,z))||!safe(n.f,n.expected)||choose(n.f)!=n.b)throw new Denied();
        stock.run();n.push=same(a.getDeltaMovement(),n.expected);
    }
    public static <T extends Entity> List<T> scope(Level w,Class<T> t,AABB b,Supplier<List<T>> stock){
        var n=INPUT_SCOPE.get();if(n==null)return stock.get();var f=n.f;
        if(!authority(n)||!n.push||n.scan||w!=f.w||(Class<?>)t!=Projectile.class||!b.equals(f.a.getBoundingBox().inflate(6D))||choose(f)!=n.b)throw new Denied();
        var result=stock.get();if(result.size()!=1||result.getFirst()!=n.b)throw new Denied();
        n.scan=true;return result;
    }
    public static void reverse(Projectile p,Vec3 v,Runnable stock){
        var n=INPUT_SCOPE.get();if(n==null){stock.run();return;}
        if(!n.scan||n.reverse||p!=n.b||!authority(n)||!same(p.getDeltaMovement(),n.oldArrow)||!same(v,n.oldArrow.scale(-1D))
            ||!path(n.f,n.b,n.b.position(),v,RETURN))throw new Denied();
        stock.run();n.reverse=same(p.getDeltaMovement(),v);
    }
    public static boolean launched(Level w,Entity e,LivingEntity shooter,LivingEntity victim,BooleanSupplier stock){
        var f=victim instanceof Mob m?ACTIVE.get(m):null;
        if(f==null||shooter!=f.t||w!=f.w||!(e instanceof Arrow b)||b.getOwner()!=shooter||!pair(f)||!plain(b)||SHOTS.size()>=128)return stock.getAsBoolean();
        boolean done=stock.getAsBoolean();if(done&&exact(f.w,b)&&b.getOwner()==f.t&&pair(f))SHOTS.put(b,new Shot(f,f.w.getGameTime()));return done;
    }
    public static boolean marked(Entity e){return e instanceof Arrow b&&RET.containsKey(b);}
    private static boolean flying(Return r){
        var f=r.f;return pair(f)&&exact(f.w,r.b)&&plain(r.b)&&r.b.getOwner()==f.t&&f.reversed==r.b
            &&f.w.getGameTime()-r.at<=RETURN+1&&RET.get(r.b)==r;
    }
    public static void flight(AbstractArrow a,Runnable stock){
        var r=a instanceof Arrow b?RET.get(b):null;
        if(r==null){stock.run();return;}
        if(FLIGHT.get()!=null||!flying(r)||r.ticks>=RETURN||!path(r.f,r.b,r.b.position(),r.b.getDeltaMovement(),RETURN-r.ticks)){
            r.b.discard();RET.remove(r.b,r);return;
        }
        r.ticks++;FLIGHT.set(r);
        try{stock.run();}
        finally{
            FLIGHT.remove();
            if(r.hit||r.b.isRemoved()||r.ticks>=RETURN||!flying(r)){
                if(!r.b.isRemoved())r.b.discard();RET.remove(r.b,r);
            }
            if(r.damage&&r.f.a.position().distanceToSqr(r.bodyPos)>.04D)Combat.directOutcome(r.f.a,r.f.t,ID,true);
        }
    }
    public static boolean contact(AbstractArrow b,HitResult hit){
        var r=FLIGHT.get();return r==null||r.b!=b||!r.hit&&flying(r)&&hit instanceof EntityHitResult e&&e.getEntity()==r.f.t;
    }
    public static void onHit(AbstractArrow b,EntityHitResult h,Runnable stock){
        var r=FLIGHT.get();if(r==null||r.b!=b){if(!marked(b))stock.run();return;}
        if(!contact(b,h))return;r.hit=true;stock.run();
    }
    public static boolean rawHurt(Entity t,DamageSource d,float n,BooleanSupplier stock){
        var r=FLIGHT.get();if(r==null||d.getDirectEntity()!=r.b)return stock.getAsBoolean();
        if(!r.hit||r.raw!=null||t!=r.f.t||d.getEntity()!=t||!d.is(net.minecraft.world.damagesource.DamageTypes.ARROW)
            ||n<=0F||n>8F||r.f.t.getHealth()<=n||!flying(r))return false;
        r.raw=d;
        r.damage=ScopedNativePegasusContactFrame.externalSkyArrow(r.f.t,d,r.f.t,r.b,n,()->flying(r)&&r.raw==d,stock);
        return r.damage;
    }
    public static boolean blocked(DamageSource d){
        var r=FLIGHT.get();return r!=null&&r.raw==d&&!flying(r);
    }
    static void tick(ServerTickEvent.Post e){
        SHOTS.entrySet().removeIf(s->s.getValue().owner.w.getServer()==e.getServer()&&
            (s.getKey()==null||s.getKey().isRemoved()||s.getValue().owner.w.getGameTime()-s.getValue().born>12));
        for(var r:List.copyOf(RET.values()))if(r.f.w.getServer()==e.getServer()&&!flying(r)){
            if(!r.b.isRemoved())r.b.discard();RET.remove(r.b,r);
        }
        ACTIVE.values().removeIf(f->f.w.getServer()==e.getServer()&&(f.revoked||f.w.getGameTime()-f.born>MAX+3));
    }
    static void out(EntityLeaveLevelEvent e){
        if(!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:ACTIVE.values())if(e.getEntity()==f.a||e.getEntity()==f.t)f.revoked=true;
        for(var r:RET.values())if(e.getEntity()==r.f.a||e.getEntity()==r.f.t)r.f.revoked=true;
        if(e.getEntity() instanceof Arrow b){var r=RET.get(b);if(r!=null&&FLIGHT.get()!=r)RET.remove(b,r);}
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var f:ACTIVE.values())if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;
        for(var r:RET.values()){var f=r.f;if(e.getEntity()==f.a&&e.getNewAboutToBeSetTarget()!=f.t||e.getEntity()==f.t&&e.getNewAboutToBeSetTarget()!=f.a)f.revoked=true;}
    }
    static void stop(ServerStoppedEvent e){
        ACTIVE.values().removeIf(f->f.w.getServer()==e.getServer());SHOTS.values().removeIf(s->s.owner.w.getServer()==e.getServer());
        RET.values().removeIf(r->r.f.w.getServer()==e.getServer());
    }
}
