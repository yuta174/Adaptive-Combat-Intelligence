package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=GrimoireBursts.BUBBLE+"BubbleMagic",remap=false)
public interface ScopedBubbleFieldsState {
    @Accessor("FOAMS") static List<?> aci$foams(){throw new AssertionError();}
    @Accessor("ABYSSES") static List<?> aci$abysses(){throw new AssertionError();}
    @Accessor("SHOTS") static List<?> aci$shots(){throw new AssertionError();}
}
