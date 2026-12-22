package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedHeavenDrop;
import java.util.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedHeavenDrop.NATIVE,remap=false)
public interface ScopedHeavenDropAccess {
    @Accessor("DROPS") static List<Object> drops(){throw new AssertionError();}
    @Accessor("FALL_GUARD") static Map<UUID,Long> fallGuard(){throw new AssertionError();}
}
