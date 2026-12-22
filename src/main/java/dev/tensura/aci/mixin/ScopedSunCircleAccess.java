package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedSunCircle;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedSunCircle.HELPER,remap=false)
public interface ScopedSunCircleAccess {
    @Accessor("TASKS")
    static List<?> aci$tasks(){throw new AssertionError();}
}
