package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.config.ability.BattlewillConfig;
import io.github.manasmods.tensura.data.TensuraBlockTags;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.EnergyHelper;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Exact native Instant Move art used defensively, without granting the mastered dodge toggle. */
public enum ScopedCoreInstantMove implements AciApi.Adapter {
    INPUT;
    public static final String IMPL="io.github.manasmods.tensura.ability.battlewill.utility.InstantMoveArt";
    private static final ResourceLocation ID=ResourceLocation.parse("tensura:instant_move");
    private static final double COST=50D,RANGE=6D;
    public interface Hook{}
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final WeakHashMap<Mob,Integer> INJURY=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> NEXT=new WeakHashMap<>();
    private record Landing(BlockHitResult ray,Vec3 from,Vec3 to,float yaw,float pitch){}
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final int key,injury;
        final Landing plan;final ServerLevel world;
        boolean entered,attempted,paying,paid,ray,reset,done,revoked;
        Frame(Mob a,Mob t,ManasSkillInstance i,int key,Landing plan){
            this.a=a;this.t=t;this.i=i;this.key=key;this.injury=a.getLastHurtByMobTimestamp();this.plan=plan;world=(ServerLevel)a.level();
        }
        boolean owns(){
            var slots=TensuraStorages.getAbilityFrom(a);
            return !revoked&&a.level()==world&&live(a,t,i)&&a.getLastHurtByMobTimestamp()==injury
                &&Combat.authorizesDirectPress(a,t,i,0)&&slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),0)
                &&a.position().equals(plan.from)&&a.getYRot()==plan.yaw&&a.getXRot()==plan.pitch;
        }
    }
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    static boolean matches(ManasSkillInstance i){
        return Settings.enabled&&Settings.verifiedDefaults&&Settings.coreInstantMove&&!Settings.legacyNativeAdapters
            &&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair()
            &&i!=null&&ID.equals(i.getSkillId())&&i.getModes()==1&&i.getSkill() instanceof Hook&&IMPL.equals(i.getSkill().getClass().getName());
    }
    private static boolean config(Mob a,ManasSkillInstance i){
        var b=ConfigRegistry.getConfig(BattlewillConfig.class);if(b==null)return false;var c=b.InstantMove;
        return c!=null&&c.auraCost==COST&&c.distance==RANGE&&i.getSkill() instanceof TensuraSkill skill
            &&skill.getAuraCost(a,i,0)==COST&&skill.getMagiculeCost(a,i,0)==0D;
    }
    private static boolean live(Mob a,Mob t,ManasSkillInstance i){
        if(!matches(i)||a.getClass()!=GoblinEntity.class||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||t.level()!=w
            ||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t||a.getTarget()!=t||t.getTarget()!=a
            ||!a.isAlive()||!t.isAlive()||a.isBaby()||t.isBaby()||a.isNoAi()||t.isNoAi()||t.isInvulnerable()
            ||a.distanceToSqr(t)<.8D||a.distanceToSqr(t)>20.25||!a.hasLineOfSight(t)||!DragonDashes.floorPose(a)||!DragonDashes.floorPose(t)
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||SerpentLance.summoned(a)||SerpentLance.summoned(t)||NativeOrigins.changing(a)||NativeOrigins.changing(t)||DragonForceModes.carrying(a)
            ||w.getNearestPlayer(a,40)!=null||w.getNearestPlayer(t,40)!=null||a.isUsingItem()||a.isSleeping()||a.isShiftKeyDown()
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)
            ||!i.canInteractSkill(a)||!config(a,i)||a.getHealth()<=0||a.getHealth()>a.getMaxHealth()*.60F)return false;
        var damage=a.getLastDamageSource();int age=a.tickCount-a.getLastHurtByMobTimestamp();
        if(damage==null||damage.getEntity()!=t||damage.getDirectEntity()!=t||!damage.is(DamageTypes.MOB_ATTACK)
            ||a.getLastHurtByMob()!=t||age<0||age>24)return false;
        var s=SkillAPI.getSkillsFrom(a);return s!=null&&s.getSkill(ID).orElse(null)==i;
    }
    private static boolean reserve(Mob a,ManasSkillInstance i){
        var ep=TensuraStorages.getExistenceFrom(a);double cap=EnergyHelper.getMaxAura(a);
        return ep!=null&&Double.isFinite(cap)&&cap>0&&Double.isFinite(ep.getMagicule())&&Double.isFinite(ep.getAura())
            &&ep.getAura()>=COST+Math.max(1D,cap*.10)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        return a.getTarget() instanceof Mob t&&live(a,t,i)&&reserve(a,i)&&a.level().getGameTime()>=NEXT.getOrDefault(a,0L)
            &&a.getLastHurtByMobTimestamp()!=INJURY.getOrDefault(a,Integer.MIN_VALUE);
    }
    private static boolean loaded(ServerLevel w,AABB b){
        return w.getWorldBorder().isWithinBounds(b)&&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean floor(ServerLevel w,Mob a,Vec3 point){
        var p=BlockPos.containing(point.add(0,.01,0));var soil=p.below();var body=a.getBoundingBox().move(point.subtract(a.position()));
        return loaded(w,body.inflate(.05))&&w.getFluidState(p).isEmpty()&&w.getFluidState(soil).isEmpty()
            &&!w.getBlockState(p).is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)&&!w.getBlockState(soil).is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)
            &&w.getBlockState(soil).isFaceSturdy(w,soil,Direction.UP)&&!w.getBlockCollisions(a,body.deflate(.001)).iterator().hasNext();
    }
    private static boolean safe(ServerLevel w,Mob a,Mob t,Landing p){
        double distance=p.from.distanceTo(p.to);
        if(!Double.isFinite(distance)||distance<2.5D||distance>6.5D||Math.abs(p.to.y-p.from.y)>.15
            ||Math.sqrt(t.distanceToSqr(p.to.x,p.to.y,p.to.z))-Math.sqrt(t.distanceToSqr(a))<2D
            ||!loaded(w,new AABB(p.from,p.to).inflate(1D,2D,1D)))return false;
        for(int n=1,max=(int)Math.ceil(distance*2);n<=max;n++)if(!floor(w,a,p.from.lerp(p.to,n/(double)max)))return false;
        var body=a.getBoundingBox().move(p.to.subtract(p.from));
        return w.noCollision(a,body)&&w.getEntitiesOfClass(LivingEntity.class,body.inflate(.25),e->e!=a&&e.isAlive()).isEmpty();
    }
    private static Landing ray(Mob a,Mob t){
        var w=(ServerLevel)a.level();var eye=a.getEyePosition();
        if(!loaded(w,new AABB(eye,eye.add(a.getLookAngle().scale(RANGE))).inflate(1D)))return null;
        var hit=ObjectSelectionHelper.getPlayerPOVHitResult(w,a,ClipContext.Fluid.NONE,RANGE);
        if(hit.getType()!=HitResult.Type.BLOCK||hit.getDirection()!=Direction.UP)return null;
        var to=ObjectSelectionHelper.getFloorPos(hit.getBlockPos().relative(hit.getDirection()));
        var p=new Landing(hit,a.position(),to,a.getYRot(),a.getXRot());return safe(w,a,t,p)?p:null;
    }
    private static Landing aimPlan(Mob a,Mob foe){
        var away=a.position().subtract(foe.position()).multiply(1,0,1);
        if(away.horizontalDistanceSqr()<.75D)return null;
        away=away.normalize();
        for(float side:new float[]{0F,.36F,-.36F,.7F,-.7F})
            for(double distance:new double[]{4.5D,3.6D,5D}){
                Vec3 point=a.position().add(away.yRot(side).scale(distance)).add(0,-.05,0);
                a.lookAt(Anchor.EYES,point);a.setYHeadRot(a.getYRot());
                var p=ray(a,foe);if(p!=null)return p;
            }
        return null;
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        return t==a.getTarget()&&t instanceof Mob foe&&candidate(a,i)&&aimPlan(a,foe)!=null;
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public boolean pressed(){return true;}
    public int castTicks(Mob a,ManasSkillInstance i){return 0;}
    public double priority(){return 95;}
    public boolean defensive(){return true;}
    public double range(Mob a,ManasSkillInstance i){return 4.5D;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return t==a.getTarget()&&candidate(a,i);}
    static boolean press(Mob a,LivingEntity t,ManasSkillInstance i,int key,BooleanSupplier nativeAction){
        if(ACTIVE.get()!=null||!(t instanceof Mob foe)||t!=a.getTarget()||!candidate(a,i))return false;
        var plan=aimPlan(a,foe);if(plan==null)return false;
        var f=new Frame(a,foe,i,key,plan);ACTIVE.set(f);
        try{return nativeAction.getAsBoolean()&&f.done&&f.paid;}
        catch(Declined refused){return false;}
        finally{
            if(f.attempted){INJURY.put(a,f.injury);NEXT.put(a,f.world.getGameTime()+80);}
            ACTIVE.remove();
        }
    }
    private static Frame frame(Entity a){var f=ACTIVE.get();return f!=null&&f.a==a?f:null;}
    public static boolean enter(LivingEntity a,ManasSkillInstance i,int key,int mode){
        var f=frame(a);if(f==null)return true;
        return !f.entered&&f.i==i&&f.key==key&&mode==0&&f.owns()&&(f.entered=true);
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier nativeDebit){
        var f=frame(a);if(f==null)return nativeDebit.getAsBoolean();
        if(!f.entered||f.attempted||f.paying||f.i!=i||mode!=0||!f.owns()||!reserve(f.a,i)||!same(ray(f.a,f.t),f.plan))return true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),aura=ep.getAura();f.attempted=true;f.paying=true;
        try{
            if(nativeDebit.getAsBoolean())return true;
            f.paid=TensuraStorages.getExistenceFrom(a)==ep&&ep.getMagicule()==mp&&Math.abs(aura-ep.getAura()-COST)<1e-5;
            return !f.paid||!f.owns();
        }finally{f.paying=false;}
    }
    private static boolean same(Landing a,Landing b){
        return a!=null&&a.from.equals(b.from)&&a.to.equals(b.to)&&a.yaw==b.yaw&&a.pitch==b.pitch&&sameHit(a.ray,b.ray);
    }
    private static boolean sameHit(BlockHitResult a,BlockHitResult b){
        return a!=null&&a.getType()==b.getType()&&a.getDirection()==b.getDirection()&&a.getBlockPos().equals(b.getBlockPos())&&a.getLocation().equals(b.getLocation());
    }
    public static BlockHitResult nativeRay(Level w,Entity a,ClipContext.Fluid fluid,double reach,Supplier<BlockHitResult> original){
        var f=frame(a);if(f==null)return original.get();
        if(!f.paid||f.ray||w!=f.world||fluid!=ClipContext.Fluid.NONE||reach!=RANGE||!f.owns()||!safe(f.world,f.a,f.t,f.plan))throw new Declined();
        var observed=original.get();if(!sameHit(observed,f.plan.ray))throw new Declined();
        f.ray=true;return observed;
    }
    public static void fallDistance(LivingEntity a,Runnable nativeReset){
        var f=frame(a);if(f==null){nativeReset.run();return;}
        if(!f.ray||f.reset||!f.owns()||!safe(f.world,f.a,f.t,f.plan))throw new Declined();
        f.reset=true;nativeReset.run();
    }
    public static void teleport(LivingEntity a,double x,double y,double z,Runnable nativeMove){
        var f=frame(a);if(f==null){nativeMove.run();return;}
        var to=new Vec3(x,y,z);
        if(!f.reset||f.done||!f.owns()||!to.equals(f.plan.to)||!safe(f.world,f.a,f.t,f.plan))throw new Declined();
        nativeMove.run();
        f.done=a.level()==f.world&&f.world.getEntity(a.getUUID())==a&&a.position().distanceToSqr(to)<1e-6D;
        if(!f.done)throw new Declined();
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        var f=ACTIVE.get();var a=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        if(f!=null&&!e.isCanceled()&&(a==f.a&&next!=f.t||a==f.t&&next!=f.a))f.revoked=true;
    }
}
