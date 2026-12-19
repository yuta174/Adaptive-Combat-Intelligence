package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=GrimoireBursts.GRAVITY+"GravityMagic",remap=false)
public interface ScopedGravityChantsBulletState {
    @Accessor("BULLETS") static List<?> aci$bullets(){throw new AssertionError();}
    @Accessor("ZONES") static List<?> aci$zones(){throw new AssertionError();}
}
