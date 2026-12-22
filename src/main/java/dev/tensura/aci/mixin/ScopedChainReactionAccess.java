package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedChainReaction;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=ScopedChainReaction.TYPE,remap=false)
public interface ScopedChainReactionAccess {
    @Accessor("CASTS") static List<?> casts(){throw new AssertionError();}
}
