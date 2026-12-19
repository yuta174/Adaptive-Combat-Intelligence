package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedCommandment;
import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.*;

@Pseudo @Mixin(targets=ScopedCommandment.PKG+"PurityDomain",remap=false)
public interface ScopedCommandmentPurityState {
    @Accessor("DOMAINS") static Set<?> aci$domains(){throw new AssertionError();}
    @Accessor("BASE") static Map<?,?> aci$baseline(){throw new AssertionError();}
}