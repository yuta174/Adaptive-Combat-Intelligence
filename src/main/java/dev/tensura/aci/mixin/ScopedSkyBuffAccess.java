package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedSkySupport;
import java.util.Map;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=ScopedSkySupport.SKY,remap=false)
public interface ScopedSkyBuffAccess {
    @Accessor("BUFFS") static Map<?,?> aci$buffs(){throw new AssertionError();}
}
