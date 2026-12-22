package dev.tensura.aci;

import io.github.manasmods.tensura.entity.magic.barrier.*;
import java.util.EnumSet;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Exact physical body and collision admission; staged after provisional mark and before addFreshEntity. */
public final class ScopedFlameJailBodyRules {
    public static boolean fire(Entity e) { return e!=null&&e.getClass()==FireJailEntity.class&&ScopedFlameJails.marked(e); }
    public static boolean flare(Entity e) { return e!=null&&e.getClass()==FlareCircleEntity.class&&ScopedFlameJails.marked(e); }
    public static boolean arm(Entity e) {
        if(!(e instanceof BarrierEntity b)||!(e instanceof ScopedFlameJails.BodyHook)
            ||!(e.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||e.isRemoved()
            ||(!flame(e))||b.isFollowOwner()||b.parts==null||b.parts.length!=6
            ||b.getBurnTicks()!=100||b.getMobEffect()!=null||b.getKnockForce()!=0f) return false;
        if(fire(e)&&b.shouldCreateParts()||flare(e)&&(!b.shouldCreateParts()||b.canWalkThrough()||b.shouldPush()))
            return false;
        var seen=EnumSet.noneOf(Direction.class);
        for(var p:b.parts)
            if(p==null||!((Object)p instanceof ScopedAspectualJails.PartHook)||p.getBarrier()!=b
                ||!seen.add(p.getBarrierDirection())) return false;
        if(seen.size()!=6) return false;
        e.blocksBuilding=false;
        for(var p:b.parts) p.blocksBuilding=false;
        return true;
    }
    public static boolean flame(Entity e) { return fire(e)||flare(e); }
    public static boolean physicalTarget(Entity body,Entity candidate) {
        return candidate instanceof LivingEntity&&flare(body)&&ScopedFlameJails.allow(body,candidate);
    }
    public static boolean pulse(Entity body,LivingEntity t) {
        return ScopedFlameJails.allow(body,t)&&body.getBoundingBox().intersects(t.getBoundingBox())
            &&ScopedFlameBurn.accepts(body,t);
    }
    private ScopedFlameJailBodyRules() {}
}
