package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=GrimoireBursts.SHADOW+"ShadowMagic",remap=false)
public interface ScopedShadowChantsState {
    @Accessor("AMBUSHES") static Map<?,?> aci$ambushes(){throw new AssertionError();}
    @Accessor("MELDS") static Map<?,?> aci$melds(){throw new AssertionError();}
    @Invoker("stepBlocked") static boolean aci$stepBlocked(LivingEntity a){throw new AssertionError();}
    @Invoker("stepSpot") static Vec3 aci$stepSpot(ServerLevel w,LivingEntity a,LivingEntity t){throw new AssertionError();}
    @Accessor("TIDES") static List<?> aci$tides(){throw new AssertionError();}
}
