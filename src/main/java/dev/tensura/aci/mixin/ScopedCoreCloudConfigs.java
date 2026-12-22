package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedCoreClouds;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
public interface ScopedCoreCloudConfigs {
    @Pseudo @Mixin(targets=ScopedCoreClouds.ANTIMAGIC,remap=false)
    interface AntiMagic {
        @Accessor(value="CONFIG",remap=false)
        static AspectualMagicConfig.AntiMagicArea aci$config(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedCoreClouds.ANTISHOCK,remap=false)
    interface AntiShock {
        @Accessor(value="CONFIG",remap=false)
        static AspectualMagicConfig.AntiShockArea aci$config(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedCoreClouds.RAIN,remap=false)
    interface Rain {
        @Accessor(value="CONFIG",remap=false)
        static AspectualMagicConfig.HealingRain aci$config(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedCoreClouds.SLEEP_MIST,remap=false)
    interface Sleep {
        @Accessor(value="CONFIG",remap=false)
        static AspectualMagicConfig.SleepMist aci$config(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedCoreClouds.MIST,remap=false)
    interface Mist {
        @Accessor(value="CONFIG",remap=false)
        static SpiritualMagicConfig.Curse aci$config(){throw new AssertionError();}
    }
}
