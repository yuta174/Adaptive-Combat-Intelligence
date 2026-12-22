package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedCutShots;
import io.github.manasmods.tensura.config.ability.BattlewillConfig;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
public interface ScopedCutConfigs {
    @Mixin(targets=ScopedCutShots.SLASH,remap=false)
    interface Slash {
        @Accessor("CONFIG") static BattlewillConfig.AuraSlash aci$config(){throw new AssertionError();}
    }
    @Mixin(targets=ScopedCutShots.CUT,remap=false)
    interface Cut {
        @Accessor("CONFIG") static AspectualMagicConfig.DimensionCutter aci$config(){throw new AssertionError();}
    }
    @Mixin(targets=ScopedCutShots.CANNON,remap=false)
    interface Cannon {
        @Accessor("CONFIG") static BattlewillConfig.OgreSwordCannon aci$config(){throw new AssertionError();}
    }
    @Mixin(targets=ScopedCutShots.BURDEN,remap=false)
    interface Burden {
        @Accessor("CONFIG") static AspectualMagicConfig.Burden aci$config(){throw new AssertionError();}
    }
    @Mixin(targets=ScopedCutShots.FLOAT,remap=false)
    interface FloatSphere {
        @Accessor("CONFIG") static AspectualMagicConfig.Float aci$config(){throw new AssertionError();}
    }
    @Mixin(targets=ScopedCutShots.FIRE,remap=false)
    interface Fire {
        @Accessor("CONFIG") static AspectualMagicConfig.FireBall aci$config(){throw new AssertionError();}
    }
}
