package dev.tensura.aci;
import com.github.hvnbael.trnightmare.ability.magic.merlin.MerlinMagicHelper;
import com.github.hvnbael.trnightmare.ability.skill.ultimate.WorldMapSkill;
import com.github.hvnbael.trnightmare.config.ability.magic.MerlinMagicConfig;
import com.github.hvnbael.trnightmare.entity.merlin.MerlinProjectionEntity;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.SkillAPI;
import io.github.manasmods.tensura.ability.SkillUtils;
import io.github.manasmods.tensura.data.TensuraBlockTags;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Real position queries, safe read-only admission and scoped input; never writes position, mana, or provider tags. */
public final class NightmareSpatialInput {
    private static final ResourceLocation MERLIN=ResourceLocation.parse("trnightmare:merlin");
    private static boolean merlin(Mob a){
        var bag=SkillAPI.getSkillsFrom(a);
        if(bag==null||bag.getOwner()!=a)return false;
        var m=bag.getSkill(MERLIN).orElse(null);
        return m!=null&&!m.shouldRemove()&&!m.isSubInstance()&&!m.isTemporarySkill()&&
            "com.github.hvnbael.trnightmare.ability.skill.ultimate.MerlinSkill".equals(m.getSkill().getClass().getName())&&MerlinMagicHelper.holdsMerlin(a);
    }
    private static boolean canPay(Mob a,double q){
        var ep=TensuraStorages.getExistenceFrom(a);
        return ep!=null&&Double.isFinite(q)&&q>=0&&Double.isFinite(ep.getMagicule())&&ep.getMagicule()>=q;
    }
    private static boolean safe(ServerLevel w,Mob a,Vec3 at){
        if(!Double.isFinite(at.x)||!Double.isFinite(at.y)||!Double.isFinite(at.z))return false;
        var p=BlockPos.containing(at);var shape=a.getBoundingBox().move(at.subtract(a.position()));
        var lo=BlockPos.containing(shape.minX,shape.minY-1,shape.minZ);var hi=BlockPos.containing(shape.maxX,shape.maxY,shape.maxZ);
        return w.isInWorldBounds(lo)&&w.isInWorldBounds(hi)&&w.hasChunksAt(lo,hi)&&w.getWorldBorder().isWithinBounds(shape)
            &&w.getBlockState(p.below()).isFaceSturdy(w,p.below(),Direction.UP)&&w.getFluidState(p).isEmpty()
            &&w.noCollision(a,shape)&&w.getEntities(a,shape,e->!e.isSpectator()&&e.isAlive()).isEmpty();
    }
    static Vec3 motion(Mob a,LivingEntity t){
        if(!(a.level() instanceof ServerLevel w)||SkillUtils.shouldCancelTeleportation(a))return null;
        var c=WorldMapSkill.cfg();
        if(c==null||!Double.isFinite(c.motionRange)||c.motionRange<=0||c.motionRange>4096||c.motionCooldown<=0)return null;
        // Only inspect nearby already loaded chunks. A nearby collider must be the very first hit on the provider's same POV ray.
        var hit=ObjectSelectionHelper.getPlayerPOVHitResult(w,a,ClipContext.Fluid.NONE,Math.min(12,c.motionRange));
        if(hit.getType()!=HitResult.Type.BLOCK)return null;
        var block=hit.getBlockPos().relative(hit.getDirection());var dest=Vec3.atBottomCenterOf(block);
        if(!safe(w,a,dest)||w.getBlockState(block).is(TensuraBlockTags.SKILL_NOT_TELEPORTABLE)||a.position().distanceToSqr(dest)<4)return null;
        double now=a.distanceTo(t),then=t.position().distanceTo(dest);
        if(a.getHealth()<=a.getMaxHealth()*.5?then<now+1.5:then>now-1.5||then<1.8)return null;
        double actual=Math.sqrt(a.distanceToSqr(block.getX(),block.getY(),block.getZ()));
        return canPay(a,actual*c.magiculePerBlockMotion)?dest:null;
    }
    static Vec3 marked(ManasSkillInstance i,ServerLevel w){
        var n=i.getTag();if(n==null||!w.dimension().location().toString().equals(n.getString("MarkDim"))||
            !n.contains("MarkX",Tag.TAG_DOUBLE)||!n.contains("MarkY",Tag.TAG_DOUBLE)||!n.contains("MarkZ",Tag.TAG_DOUBLE))return null;
        return new Vec3(n.getDouble("MarkX"),n.getDouble("MarkY"),n.getDouble("MarkZ"));
    }
    static boolean firstMark(ManasSkillInstance i){return i.getTag()==null||!i.getTag().contains("MarkDim");}
    static boolean mass(Mob a,LivingEntity foe,ManasSkillInstance i){
        if(!(a.level() instanceof ServerLevel w)||!merlin(a)||SkillUtils.shouldCancelTeleportation(a))return false;
        var c=MerlinMagicConfig.get();if(c==null)return false;
        if(firstMark(i))return a.onGround()&&a.getHealth()>=a.getMaxHealth()*.65&&a.distanceTo(foe)>=4&&safe(w,a,a.position())&&canPay(a,c.teleportMarkCost);
        var mark=marked(i,w);if(mark==null||!safe(w,a,mark)||a.getHealth()>a.getMaxHealth()*.5)return false;
        double d=mark.distanceTo(a.position());
        return d>=4&&d<=32&&(c.teleportMaxDistance<=0||d<=c.teleportMaxDistance)&&
            mark.distanceTo(foe.position())>=a.distanceTo(foe)+2&&canPay(a,c.teleportMagiculeCost);
    }
    static boolean projection(Mob a,LivingEntity foe){
        var c=MerlinMagicConfig.get();
        return merlin(a)&&MerlinProjectionEntity.of(a)==null&&a.getHealth()<a.getMaxHealth()*.75&&c!=null&&c.projectionDurationTicks>=20&&
            c.projectionAggroRadius>0&&c.projectionAggroRadius<=48&&c.projectionHealthShare>0&&canPay(a,c.projectionMagiculeCost);
    }
    static boolean projected(Mob a,LivingEntity foe){
        var body=MerlinProjectionEntity.of(a);
        return body!=null&&body.getOwner()==a&&body.level()==a.level()&&body.isAlive()&&((ServerLevel)a.level()).getEntity(body.getUUID())==body&&
            foe instanceof Mob t&&t.getTarget()==body;
    }
    // Mark only authentic bodies generated within the scoped native cast; no global changes to player summons.
    public static UUID bindProjection(MerlinProjectionEntity body){
        return NightmareStatePress.spatialFoe(NightmareStatePress.PROJECTION,body.getOwner());
    }
    public static List<Mob> lure(List<Mob> nativeMobs,MerlinProjectionEntity body,UUID foe){
        if(foe==null)return nativeMobs;
        if(!(body.getOwner() instanceof Mob a)||!(body.level() instanceof ServerLevel w)||w.getEntity(a.getUUID())!=a||
            !NativeOwnership.confirmedUnowned(a)||StockCastOwnership.blocksAci(a)||!Settings.enabled||!Settings.nightmareStatePress)return List.of();
        for(var t:nativeMobs)if(t.getUUID().equals(foe)&&a.getTarget()==t&&t.getTarget()==a&&t.isAlive()&&
            NativeOwnership.confirmedUnowned(t)&&!a.isAlliedTo(t)&&!t.isAlliedTo(a)&&a.hasLineOfSight(t))return List.of(t);
        return List.of();
    }
}
