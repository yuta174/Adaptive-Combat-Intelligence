package dev.tensura.aci;

import io.github.manasmods.tensura.entity.magic.barrier.AirJailEntity;
import io.github.manasmods.tensura.entity.magic.barrier.BarrierEntity;
import io.github.manasmods.tensura.entity.magic.barrier.WaterJailEntity;
import java.util.EnumSet;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Verified-shape staging only. The native ACI input must call arm before publishing its marked body. */
public final class AspectualJailBodyRules {
    public static boolean arm(Entity entity){
        if(entity==null||!(entity instanceof BarrierEntity body)||!(body.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||body.isRemoved()||!ScopedAspectualJails.marked(body)
            ||(body.getClass()!=AirJailEntity.class&&body.getClass()!=WaterJailEntity.class)
            ||body.parts==null||body.parts.length!=6||body.isFollowOwner())return false;
        var seen=EnumSet.noneOf(Direction.class);
        for(var p:body.parts)if(p==null||!((Object)p instanceof ScopedAspectualJails.PartHook)||p.getBarrier()!=body||!seen.add(p.getBarrierDirection()))return false;
        if(seen.size()!=6)return false;
        // Placement and target-independent hull queries must not treat this as a solid block.
        // Water retains the original actor-specific BarrierPart.canCollideWith shape.
        body.blocksBuilding=false;
        for(var p:body.parts)p.blocksBuilding=false;
        return true;
    }
    public static boolean physicalTarget(Entity body,Entity candidate){
        return candidate instanceof LivingEntity t&&body.getClass()==WaterJailEntity.class
            &&ScopedAspectualJails.allow(body,t);
    }
    private AspectualJailBodyRules(){}
}
