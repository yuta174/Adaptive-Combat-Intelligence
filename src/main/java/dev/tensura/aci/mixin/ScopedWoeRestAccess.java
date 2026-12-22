package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedWoeRest;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedWoeRest.POWERS,remap=false)
public interface ScopedWoeRestAccess {
    @Accessor("RESTING")
    static Map<UUID,Object> aci$resting(){throw new AssertionError();}
}
