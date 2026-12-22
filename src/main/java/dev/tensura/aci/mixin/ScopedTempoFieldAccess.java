package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedTempoField;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=ScopedTempoField.TIME,remap=false)
public interface ScopedTempoFieldAccess {
    @Accessor("FIELDS") static List<?> aci$tempoFields(){throw new AssertionError();}
}
