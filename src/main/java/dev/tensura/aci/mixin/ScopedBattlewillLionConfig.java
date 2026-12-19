package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedBattlewill;
import io.github.manasmods.tensura.config.ability.BattlewillConfig;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=ScopedBattlewill.PKG+"RoaringLionPunchArt",remap=false)
public interface ScopedBattlewillLionConfig {
    @Accessor("CONFIG") static BattlewillConfig.RoaringLionPunch aci$config(){throw new AssertionError();}
}
