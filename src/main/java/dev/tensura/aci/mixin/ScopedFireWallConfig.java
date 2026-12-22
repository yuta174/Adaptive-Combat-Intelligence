package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedFireWalls;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
public interface ScopedFireWallConfig {
    @Mixin(targets=ScopedFireWalls.FIRE_CLASS,remap=false)
    interface Fire {
        @Accessor("CONFIG") static AspectualMagicConfig.FireWall aci$config(){throw new AssertionError();}
    }
    @Mixin(targets=ScopedFireWalls.ILLUSION_CLASS,remap=false)
    interface Illusion {
        @Accessor("CONFIG") static AspectualMagicConfig.FlameWall aci$config(){throw new AssertionError();}
    }
}
