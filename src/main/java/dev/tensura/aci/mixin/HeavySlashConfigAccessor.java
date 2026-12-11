package dev.tensura.aci.mixin;

import io.github.manasmods.tensura.ability.battlewill.melee.HeavySlashArt;
import io.github.manasmods.tensura.config.ability.BattlewillConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=HeavySlashArt.class,remap=false)
public interface HeavySlashConfigAccessor {
    @Accessor("CONFIG")
    static BattlewillConfig.HeavySlash aci$config(){throw new AssertionError();}
}
