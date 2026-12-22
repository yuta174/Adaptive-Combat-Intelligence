package dev.tensura.aci.mixin;

import dev.tensura.aci.SpellcraftPriority;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=SpellcraftPriority.PROVIDER,remap=false)
public interface ScopedSpellcraftPriorityAccess {
    @Accessor("CHANTS")
    static Map<UUID,?> aci$getChants(){throw new AssertionError("Pinned stock Spellcraft ledger not woven");}
}
