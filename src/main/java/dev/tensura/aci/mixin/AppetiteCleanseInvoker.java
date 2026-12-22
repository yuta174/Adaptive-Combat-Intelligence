package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerAppetiteMagic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Call the pinned provider's original non-feeding phase without altering its usual callers. */
@Mixin(value=ArcaneSlayerAppetiteMagic.class,remap=false)
public interface AppetiteCleanseInvoker {
    @Invoker("feedTick")
    void aci$selfMaintenance(ServerLevel level,LivingEntity actor,double multiplier,boolean periodicFeed);
}
