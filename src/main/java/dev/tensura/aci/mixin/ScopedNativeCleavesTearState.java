package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedNativeCleaves;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedNativeCleaves.TOMB,remap=false)
public interface ScopedNativeCleavesTearState {
    @Accessor("clock") static long aci$clock(){throw new AssertionError();}
}
