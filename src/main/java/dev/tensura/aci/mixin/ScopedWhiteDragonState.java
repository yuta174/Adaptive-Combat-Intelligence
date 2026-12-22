package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=GrimoireBursts.WHITE+"WhiteDragonMagic",remap=false)
public interface ScopedWhiteDragonState {
    @Accessor("MARKS") static Map<UUID,List<?>> aci$marks(){throw new AssertionError();}
    @Accessor("RAYS") static List<?> aci$rays(){throw new AssertionError();}
    @Accessor("BREATHS") static List<?> aci$breaths(){throw new AssertionError();}
}
