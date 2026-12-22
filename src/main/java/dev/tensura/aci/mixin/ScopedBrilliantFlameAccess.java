package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedBrilliantFlame;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=ScopedBrilliantFlame.TYPE,remap=false)
public interface ScopedBrilliantFlameAccess {
    @Accessor("FLAMES") static List<Object> aci$flames(){throw new AssertionError();}
}
