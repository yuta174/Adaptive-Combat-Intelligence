package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedCommandment;
import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.*;

@Pseudo @Mixin(targets=ScopedCommandment.PKG+"CommandmentCommon",remap=false)
public interface ScopedCommandmentCommon {
    @Invoker("isTenCommandment") static boolean aci$ten(LivingEntity a){throw new AssertionError();}
}