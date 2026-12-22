package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.skill.AcceleratorConfig;
import com.github.hvnbael.trnightmare.feature.nation.NationService;
import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.TickingSkill;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.battlewill.projectile.*;
import io.github.manasmods.tensura.config.ability.BattlewillConfig;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.magic.barrier.BarrierPart;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.entity.projectile.magic.AuraBulletProjectile;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Native paid AuraBullet batches. True trajectories/explosions, one original foe and no terrain writes. */
public enum ScopedNativeAuraVolleys implements AciApi.Adapter {
    DARK("dark_eight_palms",2,41,400,100,3,1.5F,0xffd700,50,18),
    ELEPHANT("elephant_stampede",8,20,100,25,4,.75F,0x7635c8,100,7);
    public static final String DRK="io.github.manasmods.tensura.ability.battlewill.projectile.DarkEightPalmsArt";
    public static final String ELP="io.github.manasmods.tensura.ability.battlewill.projectile.ElephantStampedeArt";
    public interface DarkHook {}
    public interface ElephantHook {}
    public interface ExplosionView { DamageSource aci$auraDamageSource(); }
    private static final String POWER="PowerScale";
    private static final float DEG=0.017453292F;
    private static final int LIMIT=6;
    private final ResourceLocation id;private final int count,ticks,color,life;
    private final double aura,reach;private final float damage,radius,speed;
    ScopedNativeAuraVolleys(String name,int count,int ticks,double aura,float damage,float radius,float speed,int color,int life,double reach){
        id=ResourceLocation.parse("tensura:"+name);this.count=count;this.ticks=ticks;this.aura=aura;
        this.damage=damage;this.radius=radius;this.speed=speed;this.color=color;this.life=life;this.reach=reach;
    }
    private static final class Profile {static final boolean VALID=OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore();}
    private static final ThreadLocal<Frame> INPUT=new ThreadLocal<>();
    private static final ThreadLocal<Body> IMPACT=new ThreadLocal<>();
    private static final ThreadLocal<Blast> EXPLOSION=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Frame> HOLDS=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private static final WeakHashMap<AuraBulletProjectile,Body> BODIES=new WeakHashMap<>();
    private static final class Decline extends RuntimeException {Decline(){super(null,null,false,false);}}
    private static final class Frame {
        final ScopedNativeAuraVolleys lane;final Mob a,t;final ManasSkillInstance i;final ServerLevel w;final int key;
        final long start;final CompoundTag charge=new CompoundTag();final List<AuraBulletProjectile> spawned=new ArrayList<>();
        TickingSkill held;Vec3 eye,point;float pitch,yaw;long launched;int tick=-1;
        boolean attempted,paid,armed,revoked;
        Frame(ScopedNativeAuraVolleys l,Mob a,Mob t,ManasSkillInstance i,int key){
            lane=l;this.a=a;this.t=t;this.i=i;this.key=key;w=(ServerLevel)a.level();start=w.getGameTime();
        }
        Vec3 origin(int n){
            if(lane==DARK){
                float step=(float)(360/lane.count),z=(step*n-step/2F)*DEG;
                return eye.add(0,2,0).add(new Vec3(0,2,0).zRot(z).xRot(-pitch*DEG).yRot(-yaw*DEG));
            }
            return eye.add(new Vec3(0,2,0).zRot((45*n-22.5F)*DEG).xRot((float)Math.PI/2F));
        }
        boolean slot(){var s=TensuraStorages.getAbilityFrom(a);return s!=null&&s.isAbilityInActivePreset(key,i.getSkill(),0);}
    }
    private static final class Body {
        final Frame f;boolean spent,contact;Body(Frame f){this.f=f;}
    }
    private record Blast(Body b,Entity p,DamageSource source,Vec3 center,Mob shooter,Mob foe){
        Blast(Body b,AuraBulletProjectile p,DamageSource source,Vec3 center){this(b,p,source,center,b.f.a,b.f.t);}
    }
    private static boolean matterLive(Blast b){
        return b.p.level() instanceof ServerLevel w&&ScopedCutShots.roundRecipient(b.p,b.center)==b.foe
            &&b.p instanceof net.minecraft.world.entity.projectile.Projectile shot&&shot.getOwner()==b.shooter
            &&blastSite(w,b.shooter,b.foe,b.p,b.center,6F);
    }
    public static Explosion matterBlast(Entity p,Level w,Entity a,DamageSource source,Vec3 center,float radius,boolean fire,
                                        Function<Level.ExplosionInteraction,Explosion> original,Level.ExplosionInteraction type){
        if(!ScopedCutShots.round(p))return original.apply(type);
        var t=ScopedCutShots.roundRecipient(p,center);
        if(t==null||EXPLOSION.get()!=null||!(a instanceof Mob caster)||p.level()!=w||radius!=6F||fire||source==null
            ||source.getEntity()!=a||!(source instanceof io.github.manasmods.tensura.damage.TensuraDamageSource d)
            ||d.tensura$getAbilityMode()!=2||d.tensura$getAbilityInstance()==null
            ||d.tensura$getAbilityInstance().getSkill().getClass()!=io.github.manasmods.tensura.ability.skill.unique.FusionistSkill.class)return null;
        var b=new Blast(null,p,source,center,caster,t);
        if(!matterLive(b)||!ScopedCutShots.spendRound(p))return null;
        EXPLOSION.set(b);
        try{return original.apply(Level.ExplosionInteraction.NONE);}finally{EXPLOSION.remove();}
    }
    public static boolean nativeImpulse(Explosion e,Entity t){
        var b=blast(e);return b==null||b.b==null&&b.foe==t&&matterLive(b);
    }
    static ScopedNativeAuraVolleys adapter(ManasSkillInstance i){
        if(i==null||i.getModes()!=1||!Settings.enabled||!Settings.verifiedDefaults||Settings.legacyNativeAdapters||!Settings.scopedExplosiveAuraVolleys
            ||!Profile.VALID||!StockCastOwnership.pinnedPair())return null;
        if(DARK.id.equals(i.getSkillId())&&i.getSkill().getClass()==DarkEightPalmsArt.class&&i.getSkill() instanceof DarkHook)return DARK;
        if(ELEPHANT.id.equals(i.getSkillId())&&i.getSkill().getClass()==ElephantStampedeArt.class&&i.getSkill() instanceof ElephantHook)return ELEPHANT;
        return null;
    }
    private boolean config(Mob a,ManasSkillInstance i){
        var r=ConfigRegistry.getConfig(BattlewillConfig.class);if(r==null||!(i.getSkill() instanceof TensuraSkill s)
            ||s.getMagiculeCost(a,i,0)!=0D||s.getAuraCost(a,i,0)!=(this==DARK?200:100))return false;
        if(this==DARK){var c=r.DarkEightPalms;return c!=null&&c.holdTime==20&&c.holdTimeMastered==10&&c.maxMultiplier==8D&&c.baseDamage==100;}
        var c=r.ElephantStampede;return c!=null&&c.holdTime==20&&c.bulletNumber==8&&c.baseDamage==25;
    }
    private boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(adapter(i)!=this||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||!a.isAlive()||!t.isAlive()
            ||a.getTarget()!=t||t.getTarget()!=a||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||t.isInvulnerable()||!t.isPickable()||w.getDifficulty()==Difficulty.HARD
            ||a.isPassenger()||a.isVehicle()||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()||!Combat.ordinaryMovementMob(a)
            ||StockCastOwnership.blocksAci(a)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||w.getNearestPlayer(a,64)!=null||w.getNearestPlayer(t,64)!=null
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.isMastered(a)||!Double.isFinite(i.getMastery())
            ||i.getMastery()<0D||i.getMastery()+3D>=i.getMaxMastery()||!i.canInteractSkill(a)
            ||a.getAttributeValue(TensuraAttributes.WARP_SHOT)!=0D||!config(a,i))return false;
        var s=SkillAPI.getSkillsFrom(a);return s!=null&&s.getSkill(id).orElse(null)==i;
    }
    private boolean funds(Mob a,ManasSkillInstance i){
        var x=TensuraStorages.getExistenceFrom(a);double cap=EnergyHelper.getMaxAura(a);
        return x!=null&&Double.isFinite(x.getMagicule())&&Double.isFinite(x.getAura())&&Double.isFinite(cap)&&cap>0
            &&x.getAura()>=aura+Math.max(1,cap*.1)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private boolean position(Mob a,Mob t){
        double d=a.distanceToSqr(t);
        return d>=(this==DARK?16D:2.25D)&&d<=reach*reach&&a.hasLineOfSight(t);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var l=adapter(i);return l!=null&&a.getTarget() instanceof Mob t&&l.live(a,t,i)&&l.position(a,t)&&l.funds(a,i)
            &&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)&&!busy(a);
    }
    private static boolean busy(Mob a){
        for(var b:BODIES.values())if(b.f.a==a&&b.f.armed&&!b.f.revoked&&b.f.w.getGameTime()-b.f.launched<=b.f.lane.life&&!b.spent)return true;
        return false;
    }
    private static LivingEntity ray(Mob a){return ObjectSelectionHelper.getTargetingEntity(a,40D,false,true);}
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var l=adapter(i);if(l==null||a.getTarget()!=t||!candidate(a,i))return false;
        if(l==ELEPHANT)return true;
        a.lookAt(Anchor.EYES,t.getEyePosition());a.setYHeadRot(a.getYRot());return ray(a)==t;
    }
    @Override public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    @Override public int mode(){return 0;}
    @Override public int castTicks(Mob a,ManasSkillInstance i){return ticks;}
    @Override public double range(Mob a,ManasSkillInstance i){return reach;}
    @Override public double priority(){return 74;}
    @Override public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    @Override public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return this==adapter(i)&&a.getTarget()==t&&candidate(a,i);}
    double auraQuote(){return aura;}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier original){
        var l=adapter(i);var s=SkillAPI.getSkillsFrom(a);
        if(l==null||s==null||HOLDS.size()>=LIMIT||!s.getHeldSkills().isEmpty()||INPUT.get()!=null
            ||!(t instanceof Mob foe)||!aim(a,t,i)||l==DARK&&i.getOrCreateTag().getInt(POWER)!=0)return false;
        var f=new Frame(l,a,foe,i,key);
        if(!f.slot())return false;
        INPUT.set(f);
        try{
            if(!original.getAsBoolean())return false;
            var held=s.getHeldSkills().stream().filter(h->h.matches(i.getSkill(),0,key)).toList();if(held.size()!=1)return false;
            f.held=held.getFirst();HOLDS.put(a,f);return true;
        }finally{INPUT.remove();}
    }
    private static Frame prepared(Mob a,LivingEntity t,ManasSkillInstance i,int key,int tick){
        var f=HOLDS.get(a);var s=SkillAPI.getSkillsFrom(a);
        return f!=null&&!f.revoked&&f.t==t&&f.i==i&&f.key==key&&f.held!=null&&f.held.getDuration()==tick&&s!=null
            &&s.getHeldSkills().contains(f.held)&&f.slot()&&aim(a,t,i)&&f.w.getGameTime()-f.start<=f.lane.ticks+8?f:null;
    }
    static void finish(Mob a,ManasSkillInstance i){var f=HOLDS.get(a);if(f!=null&&f.i==i)HOLDS.remove(a,f);}
    static boolean hold(Mob a,LivingEntity target,ManasSkillInstance i,int key,int tick,BooleanSupplier original){
        var f=prepared(a,target,i,key,tick);
        if(f==null||INPUT.get()!=null||tick<0||tick>f.lane.ticks||f.lane==DARK&&tick>=f.lane.ticks)return false;
        f.tick=tick;INPUT.set(f);
        boolean terminal=f.lane==ELEPHANT&&tick==f.lane.ticks;
        try{
            if(terminal&&!setPlan(f))return false;
            boolean held=original.getAsBoolean();
            if(terminal){arm(f);return false;} // Native paid tick-20 pulse only; no extra release or second volley.
            return held;
        }catch(Decline refused){return false;}
        finally{INPUT.remove();if(terminal)cleanupLaunch(f);}
    }
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable original){
        var f=prepared(a,t,i,key,DARK.ticks);
        if(f==null||INPUT.get()!=null||f.lane!=DARK||f.charge.getInt(POWER)!=20||!setPlan(f))return false;
        f.tick=DARK.ticks;INPUT.set(f);
        try{original.run();return arm(f);}catch(Decline refused){return false;}
        finally{INPUT.remove();cleanupLaunch(f);}
    }
    private static boolean setPlan(Frame f){
        if(!XzsSovereignRays.clearWardState(f.w,f.a))return false;
        f.eye=f.a.getEyePosition();f.point=f.lane==DARK?f.t.getEyePosition():f.eye.add(0,6,0);
        f.pitch=f.a.getXRot();f.yaw=f.a.getYRot();
        if(!loaded(f.w,new AABB(f.eye,f.point).inflate(5))||f.lane==DARK&&ray(f.a)!=f.t)return false;
        // At least one original trajectory must plausibly hit the original foe or a nearby surface.
        boolean useful=false;
        for(int n=0;n<f.lane.count;n++){
            Vec3 p=f.origin(n),v=f.point.subtract(p).normalize().scale(f.lane.speed);
            if(!loaded(f.w,new AABB(p,p.add(v)).inflate(.5))||!f.w.noCollision(f.a,new AABB(p,p).inflate(.12)))return false;
            for(int step=0;step<(f.lane==DARK?16:44);step++){
                var next=p.add(v);
                if(!loaded(f.w,new AABB(p,next).inflate(.5)))return false;
                var hit=f.w.clip(new ClipContext(p,next,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,f.a));
                Vec3 edge=hit.getType()==HitResult.Type.BLOCK?hit.getLocation():next;
                if(f.t.getBoundingBox().inflate(.45).contains(edge)||f.t.getBoundingBox().inflate(.45).clip(p,edge).isPresent()){
                    useful=true;break;
                }
                if(hit.getType()==HitResult.Type.BLOCK){
                    if(f.t.position().distanceToSqr(edge)<f.lane.radius*f.lane.radius)useful=true;
                    break;
                }
                p=next;if(f.lane==ELEPHANT)v=v.add(0,-(double).05F,0);
            }
        }
        return useful;
    }
    private static boolean arm(Frame f){
        f.launched=f.w.getGameTime();f.armed=f.paid&&f.spawned.size()==f.lane.count&&!f.revoked
            &&f.spawned.stream().allMatch(p->!p.isRemoved()&&f.w.getEntity(p.getUUID())==p);
        return f.armed;
    }
    private static void cleanupLaunch(Frame f){
        HOLDS.remove(f.a,f);if(f.attempted)NEXT.put(f.a,f.w.getGameTime()+120);
        if(!f.armed)for(var p:f.spawned)p.discard();
        f.spawned.clear(); // Do not keep projectile keys strongly reachable.
    }
    private static Frame frame(LivingEntity a){var f=INPUT.get();return f!=null&&f.a==a?f:null;}
    public static CompoundTag charge(ManasSkillInstance i,Supplier<CompoundTag> original){
        var f=INPUT.get();return f!=null&&f.i==i&&f.lane==DARK?f.charge:original.get();
    }
    public static void nativeRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int m,Runnable original){
        var f=frame(a);if(f==null){original.run();return;}
        if(f.lane!=DARK||f.i!=i||ticks!=DARK.ticks||f.tick!=ticks||key!=f.key||m!=0)return;
        try{original.run();}catch(Decline refused){/* allow ManasCore to clear held modifiers */}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int m,float scale,BooleanSupplier original){
        var f=frame(a);if(f==null)return original.getAsBoolean();
        if(f.i!=i||m!=0||f.attempted||f.tick!=f.lane.ticks||scale!=(f.lane==DARK?2F:1F)||f.point==null
            ||f.revoked||!f.slot()||!f.lane.live(f.a,f.t,f.i)||!f.lane.funds(f.a,i)||f.lane==DARK&&ray(f.a)!=f.t)return true;
        f.attempted=true;
        var e=TensuraStorages.getExistenceFrom(a);double ap=e.getAura(),mp=e.getMagicule();
        if(original.getAsBoolean())return true;
        f.paid=TensuraStorages.getExistenceFrom(a)==e&&Double.isFinite(e.getAura())&&Double.isFinite(e.getMagicule())
            &&Math.abs(ap-e.getAura()-f.lane.aura)<1e-6&&e.getMagicule()==mp;return !f.paid;
    }
    private boolean nativeBody(AuraBulletProjectile p,Frame f){
        return p.getClass()==AuraBulletProjectile.class&&p.level()==f.w&&p.getOwner()==f.a&&!p.isRemoved()
            &&p.getMode()==0&&p.getSkill()!=null&&id.equals(p.getSkill().getSkillId())&&p.getApCost()==(this==DARK?200D:100D)&&p.getMpCost()==0D
            &&p.getSpeed()==speed&&p.getDamage()==damage&&p.getColor()==color&&p.getExplosionRadius()==radius&&p.getLife()==life
            &&p.isNoGravity()==(this==DARK)&&p.isIgnoreInvulnerabilityOnHit()==(this==DARK)&&p.getSize()==.5F
            &&!p.isPiercingBlock()&&!p.isPiercingEntity()&&!p.noPhysics&&p.getDelayTick()==0&&p.getLookDistance()==0F&&p.getHomingTarget()==null
            &&p.getBurnTicks()==0&&p.getHitRadius()==0F&&p.getEffectRange()==0F&&p.getMobEffect()==null&&p.getArmorHurt()==0
            &&p.getSecondaryDamage()==0F&&p.getKnockForce()==0F;
    }
    public static boolean place(Level w,Entity entity,ManasSkillInstance i,LivingEntity a,Vec3 point,int count,int mode,BooleanSupplier stock){
        var f=frame(a);if(f==null)return stock.getAsBoolean();
        int n=f.spawned.size();
        if(!f.paid||f.revoked||!f.slot()||!f.lane.live(f.a,f.t,f.i)||f.i!=i||f.w!=w||mode!=0||count!=f.lane.count
            ||n>=count||!f.point.equals(point)||!f.eye.equals(a.getEyePosition())||f.lane==DARK&&(ray(f.a)!=f.t||!point.equals(f.t.getEyePosition()))
            ||!(entity instanceof AuraBulletProjectile p)||!f.lane.nativeBody(p,f)||!p.position().equals(f.origin(n))
            ||p.getDeltaMovement().distanceToSqr(point.subtract(p.position()).normalize().scale(f.lane.speed))>1e-10
            ||BODIES.containsKey(p))throw new Decline();
        BODIES.put(p,new Body(f));f.spawned.add(p);
        if(!stock.getAsBoolean()||f.w.getEntity(p.getUUID())!=p||!f.lane.nativeBody(p,f))throw new Decline();
        return true;
    }
    private static Body body(Entity e){return e instanceof AuraBulletProjectile p?BODIES.get(p):null;}
    public static boolean marked(Entity e){return body(e)!=null;}
    private static boolean finite(Vec3 v){return Double.isFinite(v.x)&&Double.isFinite(v.y)&&Double.isFinite(v.z);}
    private static boolean loaded(ServerLevel w,AABB b){
        return finite(new Vec3(b.minX,b.minY,b.minZ))&&finite(new Vec3(b.maxX,b.maxY,b.maxZ))
            &&w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean active(Body b,Entity e){
        var f=b.f;long age=f.w.getGameTime()-f.launched;
        return f.armed&&!f.revoked&&!b.spent&&age>=0&&age<=Math.min(f.lane.life,46)&&f.lane.live(f.a,f.t,f.i)
            &&e instanceof AuraBulletProjectile p&&f.lane.nativeBody(p,f)&&f.w.getEntity(e.getUUID())==e;
    }
    public static boolean flight(Entity e){
        var b=body(e);if(b==null)return true;
        if(!active(b,e))return false;
        var p=e.position();var v=e.getDeltaMovement();var next=p.add(v);
        return finite(v)&&v.lengthSqr()>0&&v.lengthSqr()<=9D&&e.distanceToSqr(b.f.a)<=1800D
            &&loaded(b.f.w,new AABB(p,next).inflate(3D))
            &&b.f.w.getEntities(e,e.getBoundingBox().expandTowards(v).inflate(.1),
                other->other instanceof BarrierPart).isEmpty();
    }
    public static boolean contact(Entity e,Entity target){
        var b=body(e);if(b==null)return true;
        return target==b.f.t&&active(b,e)
            &&b.f.w.clip(new ClipContext(e.position(),b.f.t.getBoundingBox().getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,e)).getType()==HitResult.Type.MISS;
    }
    public static void impact(Entity e,Entity target,Runnable original){
        var b=body(e);if(b==null){original.run();return;}
        if(IMPACT.get()!=null||!(target==null?active(b,e):contact(e,target))||b.contact)return;
        b.contact=true;IMPACT.set(b);
        try{original.run();}finally{IMPACT.remove();b.spent=true;}
    }
    private static boolean provenance(Body b,Entity p,DamageSource d){
        return d!=null&&d.is(TensuraDamageTypes.AURA_BULLET)&&d.getDirectEntity()==p&&d.getEntity()==b.f.a;
    }
    public static Explosion detonate(AuraBulletProjectile p,Level w,Entity a,DamageSource source,Vec3 center,float radius,boolean fire,
                                      Function<Level.ExplosionInteraction,Explosion> original,Level.ExplosionInteraction type){
        var b=body(p);if(b==null)return original.apply(type);
        if(EXPLOSION.get()!=null||IMPACT.get()!=b||!active(b,p)||b.f.a!=a||b.f.w!=w||!provenance(b,p,source)
            ||!p.position().equals(center)||radius!=b.f.lane.radius||fire||b.f.t.distanceToSqr(center.x,center.y,center.z)>=4D*radius*radius
            ||!keepNativeBlast(p,center))return null;
        EXPLOSION.set(new Blast(b,p,source,center));
        try{return original.apply(Level.ExplosionInteraction.NONE);}finally{EXPLOSION.remove();}
    }
    public static boolean keepNativeBlast(Entity e,Vec3 center){
        var b=body(e);if(b==null)return true;
        if(!active(b,e)||IMPACT.get()!=b||!e.position().equals(center))return false;
        var w=b.f.w;float r=b.f.lane.radius;
        return blastSite(w,b.f.a,b.f.t,e,center,r);
    }
    static boolean blastSite(ServerLevel w,Mob caster,Mob target,Entity e,Vec3 center,float r){
        if(target.distanceToSqr(center.x,center.y,center.z)>=4D*r*r
           ||!XzsSovereignRays.clearWardState(w,caster)
           ||!loaded(w,new AABB(center,target.getBoundingBox().getCenter()).inflate(.75))
           ||!loaded(w,new AABB(center,center).inflate(2D*r+1))
           ||w.getEntities(e,new AABB(center,target.getBoundingBox().getCenter()).inflate(.75),
                other->other instanceof BarrierPart).size()!=0)return false;
        try{
            // NationSiege Start can harm a dome before canceling, even for interaction NONE.
            if(NationService.nationAt(w.getServer(),w.dimension(),new ChunkPos(BlockPos.containing(center)))!=null)return false;
            // Blastweaver scans a separate cubic player roster with 2*(radius*20)+rounding.
            // Accelerator's independent player lookup uses a configured Euclidean radius.
            var acc=AcceleratorConfig.get();
            if(acc==null||!Double.isFinite(acc.scrambleExplosionRange)||!Double.isFinite(acc.scrambleExplosionRadius))return false;
            double margin=Math.max(40D*r+3D,Math.max(64D,acc.scrambleExplosionRange+1D));
            return w.players().stream().noneMatch(p->Math.abs(p.getX()-center.x)<=margin
                &&Math.abs(p.getY()-center.y)<=margin&&Math.abs(p.getZ()-center.z)<=margin);
        }catch(RuntimeException|LinkageError unsupported){return false;}
    }
    public static boolean eventSafe(Explosion e){
        var b=blast(e);return b==null||(b.b==null?matterLive(b):keepNativeBlast(b.p,b.center));
    }
    private static Blast blast(Explosion e){
        var b=EXPLOSION.get();return b!=null&&(Object)e instanceof ExplosionView v&&v.aci$auraDamageSource()==b.source
            &&b.center.equals(e.center())?b:null;
    }
    public static boolean scoped(Explosion e){return blast(e)!=null;}
    private static boolean write(Blast b,Entity t){
        if(b.b==null)return t==b.foe&&matterLive(b);
        return t==b.b.f.t&&IMPACT.get()==b.b&&active(b.b,b.p)&&provenance(b.b,b.p,b.source)
            &&t.distanceToSqr(b.center.x,b.center.y,b.center.z)<4D*b.b.f.lane.radius*b.b.f.lane.radius;
    }
    public static boolean blastWrite(Explosion e,Entity t,DamageSource s){
        var b=blast(e);return b==null||b.source==s&&write(b,t);
    }
    public static boolean blastCallback(Explosion e,Entity t,Entity source){
        var b=blast(e);return b==null||source==b.shooter&&write(b,t);
    }
    public static boolean impactWrite(Entity p,Entity t){
        var b=body(p);return b==null||IMPACT.get()==b&&contact(p,t);
    }
    public static boolean directWrite(Entity p,Entity t,DamageSource s,float damage){
        var b=body(p);return b==null||p instanceof AuraBulletProjectile shot&&impactWrite(p,t)&&provenance(b,shot,s)
            &&Float.isFinite(damage)&&damage>0F&&damage<=b.f.lane.damage;
    }
    private static void roster(Blast b,List<Entity> list){
        list.removeIf(e->!write(b,e));
        while(list.size()>1)list.removeLast();
    }
    public static List<Entity> roster(Explosion e,List<Entity> nativeList){
        var b=blast(e);if(b==null)return nativeList;
        var out=new ArrayList<>(nativeList);roster(b,out);return out;
    }
    public static void isolateEvent(Explosion e,List<Entity> entities){
        var b=blast(e);if(b!=null){roster(b,entities);e.clearToBlow();}
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var a=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        for(var f:HOLDS.values())if(f.a==a&&next!=f.t||f.t==a&&next!=f.a)f.revoked=true;
        for(var b:BODIES.values())if(b.f.a==a&&next!=b.f.t||b.f.t==a&&next!=b.f.a)b.f.revoked=true;
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getEntity() instanceof Mob a))return;
        var f=HOLDS.remove(a);if(f!=null)f.revoked=true;
        for(var b:BODIES.values())if(b.f.a==a||b.f.t==a)b.f.revoked=true;
    }
}
