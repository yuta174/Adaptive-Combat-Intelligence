package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedSwallowReturn;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedSwallowReturn.TICKER,remap=false)
public interface ScopedSwallowTickerAccess {
    @Accessor("BLADES") static List<?> aci$swallowBlades(){throw new AssertionError();}
}
