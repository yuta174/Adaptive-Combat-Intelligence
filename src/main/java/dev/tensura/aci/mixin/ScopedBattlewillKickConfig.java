package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedBattlewill;
import io.github.manasmods.tensura.config.ability.BattlewillConfig;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=ScopedBattlewill.PKG+"EarthshatterKickArt",remap=false)
public interface ScopedBattlewillKickConfig {
    @Accessor("CONFIG") static BattlewillConfig.EarthshatterKick aci$config(){throw new AssertionError();}
}
