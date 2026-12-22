package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedCommandment;
import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.*;

@Pseudo @Mixin(targets=ScopedCommandment.PKG+"FaithDomain",remap=false)
public interface ScopedCommandmentFaithState {
    @Accessor("UNWAVERING") static Map<?,?> aci$windows(){throw new AssertionError();}
}