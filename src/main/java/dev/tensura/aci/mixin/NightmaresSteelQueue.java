package dev.tensura.aci.mixin;

import dev.tensura.aci.NightmaresQueuedFields;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets=NightmaresQueuedFields.STEEL,remap=false)
public interface NightmaresSteelQueue {
    @Accessor("FIELDS")
    static List<?> aci$fields(){throw new AssertionError();}
}
