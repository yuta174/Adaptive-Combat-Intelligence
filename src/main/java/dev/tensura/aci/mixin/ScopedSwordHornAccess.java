package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedSwordHorn;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedSwordHorn.CORE,remap=false)
public interface ScopedSwordHornAccess {
    @Accessor("HORNS") static List<Object> horns(){throw new AssertionError();}
}
