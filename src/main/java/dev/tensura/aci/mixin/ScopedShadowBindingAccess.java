package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedShadowBinding;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets=ScopedShadowBinding.ENGINE,remap=false)
public interface ScopedShadowBindingAccess {
    @Accessor("BINDS") static Map<UUID,Object> aci$binds(){throw new AssertionError();}
}
