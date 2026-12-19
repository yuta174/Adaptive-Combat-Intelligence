package dev.tensura.aci;

import io.github.manasmods.manascore.config.ConfigRegistry;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.skill.common.RangedBarrierSkill;
import io.github.manasmods.tensura.config.ability.skill.CommonSkillConfig;
import io.github.manasmods.tensura.entity.human.ShizuEntity;
import io.github.manasmods.tensura.entity.magic.barrier.*;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import java.util.WeakHashMap;
import java.util.function.*;

/** Only the original ordinary arrow sees a native barrier face; all other rays are untouched. */
public final class ShizuArrowBarrier {
    static final ResourceLocation ID=ResourceLocation.parse("tensura:ranged_barrier");
    private static final String MARK="aci_shizu_arrow_barrier_v1";
    private static final double COST=10,RANGE=30,HALF=2,THICK=.15;
    private static final int LIFE=1200,SPACING=100;
    private static final ThreadLocal<Frame> OPEN=new ThreadLocal<>();
    private static final ThreadLocal<Arrow> HIT=new ThreadLocal<>();
    private static final WeakHashMap<RangedBarrierEntity,Frame> LEASES=new WeakHashMap<>();
    private static final WeakHashMap<Mob,Long> PAID=new WeakHashMap<>();
    private static final class Reject extends RuntimeException {Reject(){super(null,null,false,false);}}
    private static final class Frame{
        final Mob a;final Skeleton t;final Arrow q;final SkillStorage book;final ManasSkillInstance i;
        final int key;final Vec3 from,to,base;final BlockPos ground;final double before;final long time;final Supplier<EntityHitResult> forecast;
        boolean entered,paid,storing,used;RangedBarrierEntity b;EntityHitResult hit;
        Frame(Mob a,Skeleton t,Arrow q,SkillStorage book,ManasSkillInstance i,int key,Vec3 from,Vec3 to,
              Vec3 base,BlockPos ground,double before,Supplier<EntityHitResult> forecast){
            this.a=a;this.t=t;this.q=q;this.book=book;this.i=i;this.key=key;this.from=from;this.to=to;this.base=base;
            this.ground=ground;this.before=before;this.forecast=forecast;time=a.level().getGameTime();
        }
    }
    private ShizuArrowBarrier(){}
    private static boolean live(Mob a,ServerLevel l){
        return a.level()==l&&l.getEntity(a.getUUID())==a&&a.isAlive()&&!a.isRemoved()&&!a.isNoAi()&&!a.isBaby()
            &&!a.isPassenger()&&!a.isVehicle()&&!a.isSleeping()&&!Combat.operatorDisabled(a)&&NativeOwnership.confirmedUnowned(a)
            &&!StockCastOwnership.blocksAci(a)&&!SerpentLance.summoned(a)
            &&!Settings.blocked.contains(BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString());
    }
    private static boolean actorAllowed(Mob a){
        if(a.getClass()==ShizuEntity.class)return Settings.shizuRangedBarrier
            &&BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).toString().equals("tensura:shizu")
            &&a.onGround()&&Math.abs(a.getY()-Math.rint(a.getY()))<.025;
        return GreaterSpiritArrowGuard.pose(a);
    }
    private static boolean allows(Mob a,Skeleton t,Arrow q){
        return Settings.enabled&&Settings.verifiedDefaults&&!Settings.legacyNativeAdapters
            &&actorAllowed(a)
            &&a.level() instanceof ServerLevel l&&l.getServer().isSameThread()&&l.getEntity(q.getUUID())==q
            &&q.isAlive()&&q.getClass()==Arrow.class&&q.getType()==EntityType.ARROW&&q.getPierceLevel()==0&&!q.isOnFire()
            &&q.getOwner()==t&&t.getClass()==Skeleton.class&&t.getType()==EntityType.SKELETON&&t.isHolding(Items.BOW)
            &&!a.isUsingItem()&&!a.isShiftKeyDown()&&a.getTarget()==t&&a.distanceToSqr(t)>=25
            &&a.distanceToSqr(t)<=225&&a.hasLineOfSight(t)&&!ArchMagicSense.owned(a)&&!Combat.progressionBusy(a)
            &&VerifiedLanes.fieldOpponent(a,t)&&live(a,l)&&live(t,l)&&OfflinePackProjectileProfile.matches()&&VerifiedLanes.pinnedCore()
            &&l.players().stream().noneMatch(p->p.distanceToSqr(a)<576||p.distanceToSqr(t)<576);
    }
    private static BlockHitResult ground(Mob a){
        return ObjectSelectionHelper.getPlayerPOVHitResult(a.level(),a,ClipContext.Fluid.NONE,ClipContext.Block.OUTLINE,RANGE);
    }
    private static boolean point(Frame f){
        var hit=ground(f.a);var seen=f.forecast.get();
        return hit.getType()==HitResult.Type.BLOCK&&hit.getDirection()==Direction.UP&&hit.getBlockPos().equals(f.ground)
            &&hit.getLocation().distanceToSqr(f.base)<1e-8&&seen!=null&&seen.getEntity()==f.a
            &&ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,f.a,RANGE,.1,false,false,false)==null;
    }
    private static boolean ready(Frame f){
        if(!allows(f.a,f.t,f.q))return false;
        var a=f.a;var i=f.i;var d=TensuraStorages.getExistenceFrom(a);
        var c=ConfigRegistry.getConfig(CommonSkillConfig.class).RangedBarrier;
        return c!=null&&c.magiculeCost==5&&c.barrierRange==RANGE&&c.barrierRadius==HALF&&c.barrierDuration==LIFE
            &&f.book==SkillAPI.getSkillsFrom(a)&&f.book.getSkill(ID).orElse(null)==i&&i.getSkill().getClass()==RangedBarrierSkill.class
            &&i.getModes()==3&&!i.isTemporarySkill()&&!i.shouldRemove()&&!i.isToggled()&&!i.isMastered(a)&&i.canInteractSkill(a)
            &&i.getMastery()>=0&&Double.isFinite(i.getMastery())&&i.getMastery()+4<i.getMaxMastery()
            &&i.canActivateSkill(a,0)&&!i.onCoolDown(0)&&f.book.getHeldSkills().isEmpty()&&d!=null
            &&d.getHarvestTick()<=0&&d.getHarvestGiftTick()<=0&&Double.isFinite(d.getMagicule())&&d.getMagicule()>=COST+40
            &&((RangedBarrierSkill)i.getSkill()).getMagiculeCost(a,i,0)==COST&&((RangedBarrierSkill)i.getSkill()).getAuraCost(a,i,0)==0&&point(f);
    }
    public static EntityHitResult intercept(AbstractArrow ar,Vec3 from,Vec3 to,BiFunction<Vec3,Vec3,EntityHitResult> orig,Predicate<Entity> canHit){
        var direct=orig.apply(from,to);
        if(!Settings.shizuRangedBarrier&&!Settings.greaterSpiritBarrier||OPEN.get()!=null||HIT.get()!=null||!(ar instanceof Arrow q)
            ||!(q.getOwner() instanceof Skeleton foe)||!(foe.getTarget() instanceof Mob a)
            ||direct!=null&&direct.getEntity()!=a||!allows(a,foe,q))return direct;
        long now=a.level().getGameTime();if(now-PAID.getOrDefault(a,-1000L)<SPACING)return direct;
        var l=(ServerLevel)a.level();double distance=from.distanceTo(a.getBoundingBox().getCenter());var step=to.subtract(from);
        if(distance<2.1||distance>6.2||step.lengthSqr()<.35||step.lengthSqr()>16)return direct;
        var longer=from.add(step.normalize().scale(distance+.55));
        if(!DirectVoiceCannon.loaded(l,from,longer)||!DirectVoiceCannon.clear(l,a,from,longer))return direct;
        Supplier<EntityHitResult> predict=()->ProjectileUtil.getEntityHitResult(l,q,from,longer,new AABB(from,longer).inflate(1),canHit);
        var first=predict.get();if(first==null||first.getEntity()!=a)return direct;
        var book=SkillAPI.getSkillsFrom(a);var i=book==null?null:book.getSkill(ID).orElse(null);
        if(i==null||i.onCoolDown(0))return direct;var slot=NativeSlot.choose(a,i,0,true);if(slot==null||!slot.temporary())return direct;
        Vec3 dir=new Vec3(from.x-a.getX(),0,from.z-a.getZ()).normalize();
        if(dir.lengthSqr()<.99)return direct;
        var loc=a.position().add(dir.scale(.31));boolean spirit=GreaterSpiritArrowGuard.identified(a);
        var spot=spirit?GreaterSpiritArrowGuard.footing(l,loc):BlockPos.containing(loc.add(0,-.02,0));
        if(spot==null||!l.hasChunkAt(spot))return direct;
        var support=l.getBlockState(spot);
        if(support.getBlock() instanceof SlabBlock||!Block.isShapeFullBlock(support.getCollisionShape(l,spot)))return direct;
        var aim=new Vec3(loc.x,spot.getY()+.97,loc.z);
        float yaw=a.getYRot(),pitch=a.getXRot(),head=a.getYHeadRot();
        a.lookAt(EntityAnchorArgument.Anchor.EYES,aim);a.setYHeadRot(a.getYRot());
        float cy=a.getYRot(),cp=a.getXRot(),ch=a.getYHeadRot();Frame f=null;
        try{
            var hit=ground(a);
            if(!hit.getBlockPos().equals(spot)||hit.getType()!=HitResult.Type.BLOCK||hit.getDirection()!=Direction.UP)return direct;
            var v=hit.getLocation();
            var shell=new AABB(v.x-HALF-THICK,v.y+.2,v.z-HALF-THICK,v.x+HALF+THICK,v.y+3.8,v.z+HALF+THICK);
            if(from.y<v.y+.2||from.y>v.y+3.8||shell.contains(from)||shell.clip(from,to).isEmpty()||Math.abs(v.y-a.getY())>(spirit?1.07:.1)
                ||Math.abs(v.x-a.getX())>=1.85||Math.abs(v.z-a.getZ())>=1.85)return direct;
            var frame=new Frame(a,foe,q,book,i,slot.index(),from,to,v,spot,
                direct==null?from.distanceToSqr(to)+.001:from.distanceToSqr(direct.getLocation()),predict);f=frame;
            if(!ready(frame))return direct;
            OPEN.set(frame);
            return slot.perform(a,i,0,()->ready(frame)&&book.startHoldSkill(i,slot.index(),0))&&frame.hit!=null&&allows(a,foe,q)?frame.hit:direct;
        }finally{
            OPEN.remove();if(f!=null&&f.paid)PAID.put(a,now);
            if(a.getYRot()==cy&&a.getXRot()==cp&&a.getYHeadRot()==ch){a.setYRot(yaw);a.setXRot(pitch);a.setYHeadRot(head);}
            if(f!=null&&f.entered){
                var it=book.getHeldSkills().iterator();
                while(it.hasNext())if(it.next().matches(i.getSkill(),0,slot.index())){
                    it.remove();i.getSkill().removeAttributeModifiers(i,a,0);
                }
            }
        }
    }
    public static boolean scoped(LivingEntity a){var f=OPEN.get();return f!=null&&f.a==a;}
    public static boolean store(LivingEntity a,ManasSkillInstance i,int key,int mode,BooleanSupplier call){
        var f=OPEN.get();if(f==null||f.a!=a||f.i!=i||f.key!=key||mode!=0||f.storing)return false;f.storing=true;
        try{return call.getAsBoolean()&&f.entered&&f.paid&&f.hit!=null;}
        catch(Reject expected){if(f.b!=null)f.b.discard();return false;}
    }
    public static void press(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable orig){
        var f=OPEN.get();if(f==null||f.a!=a||f.i!=i||f.key!=key||mode!=0||!f.storing||f.entered||!ready(f))throw new Reject();
        f.entered=true;orig.run();
    }
    public static boolean bill(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier orig){
        var f=OPEN.get();if(f==null||f.a!=a)return orig.getAsBoolean();
        if(!f.entered||f.paid||f.i!=i||mode!=0||!ready(f))throw new Reject();
        var x=TensuraStorages.getExistenceFrom(a);double before=x.getMagicule();boolean out=orig.getAsBoolean();double used=before-x.getMagicule();
        if(!out&&Math.abs(used-COST)<.001)f.paid=true;else if(used>0)throw new Reject();
        return out||!f.paid;
    }
    public static boolean spawn(Level l,Entity e,LivingEntity a,ManasSkillInstance i,BooleanSupplier orig){
        var f=OPEN.get();if(f==null||f.a!=a)return orig.getAsBoolean();
        if(!f.paid||f.b!=null||f.i!=i||!allows(f.a,f.t,f.q)||!point(f)||!(e instanceof RangedBarrierEntity b)||b.getOwner()!=a
            ||l!=a.level()||b.getSize()!=HALF||b.getHeight()!=0||b.getLife()!=LIFE||b.getMode()!=0||b.getAge()!=0||b.getDamage()!=0||b.isFollowOwner()
            ||b.getSkill()==null||b.getSkill().getSkill()!=i.getSkill()||b.position().distanceToSqr(f.base)>1e-8
            ||b.parts.length!=6||b.getHealth()!=a.getMaxHealth()/2)throw new Reject();
        b.getPersistentData().putBoolean(MARK,true);b.blocksBuilding=false;
        double best=f.before;
        for(var part:b.parts){
            part.blocksBuilding=false;part.setPositionOnDirection();
            if(part.getBarrierDirection().getAxis()==Direction.Axis.Y)continue;
            var pos=part.getDirectionalBoundingBox().clip(f.from,f.to);
            if(pos.isPresent()&&f.from.distanceToSqr(pos.get())<best){
                best=f.from.distanceToSqr(pos.get());f.hit=new EntityHitResult(part,pos.get());
            }
        }
        if(f.hit==null)throw new Reject();
        f.b=b;LEASES.put(b,f);if(!orig.getAsBoolean())throw new Reject();return true;
    }
    public static void impact(AbstractArrow a,EntityHitResult r,Runnable orig){
        if(!(a instanceof Arrow ar)||!(r.getEntity() instanceof BarrierPart part)||!(part.getBarrier() instanceof RangedBarrierEntity b)||!marked(b)){orig.run();return;}
        var f=LEASES.get(b);
        if(f==null||f.q!=ar||f.hit!=r||b.isRemoved()||f.used||!allows(f.a,f.t,ar))return;
        HIT.set(ar);try{orig.run();}finally{HIT.remove();b.discard();LEASES.remove(b);}
    }
    public static boolean hurt(RangedBarrierEntity b,DamageSource d,float power,BooleanSupplier orig){
        if(!marked(b))return orig.getAsBoolean();
        var f=LEASES.get(b);var ar=HIT.get();
        if(f==null||f.used||ar==null||ar!=f.q||d.getDirectEntity()!=ar||d.getEntity()!=f.t||power<=0||!allows(f.a,f.t,ar))return false;
        f.used=true;return orig.getAsBoolean();
    }
    public static boolean marked(Entity e){return e instanceof RangedBarrierEntity&&e.level() instanceof ServerLevel&&e.getPersistentData().getBoolean(MARK);}
    public static boolean valid(RangedBarrierEntity b){
        if(!marked(b))return true;
        var f=LEASES.get(b);boolean good=f!=null&&!f.used&&b.level().getGameTime()==f.time&&allows(f.a,f.t,f.q);
        if(!good)LEASES.remove(b);return good;
    }
    static void leave(EntityLeaveLevelEvent e){if(e.getEntity() instanceof RangedBarrierEntity b&&marked(b))LEASES.remove(b);}
    static void join(EntityJoinLevelEvent e){if(e.loadedFromDisk()&&marked(e.getEntity()))e.setCanceled(true);}
}
