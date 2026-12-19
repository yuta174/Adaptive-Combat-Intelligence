package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedAuraBullet;
import io.github.manasmods.tensura.config.ability.BattlewillConfig;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
public final class ScopedAuraBulletConfig {
    private ScopedAuraBulletConfig(){}
    @Pseudo @Mixin(targets=ScopedAuraBullet.BASE,remap=false)
    public interface Magic {
        @Accessor("CONFIG") static BattlewillConfig.MagicBullet aci$get(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedAuraBullet.MAX,remap=false)
    public interface Maximum {
        @Accessor("CONFIG") static BattlewillConfig.MaximumMagicBullet aci$get(){throw new AssertionError();}
    }
}
