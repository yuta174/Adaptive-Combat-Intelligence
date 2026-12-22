package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire;
import dev.tensura.aci.ScopedCorpseRites;
import java.util.ArrayDeque;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedCorpseRites.CORE,remap=false)
public interface ScopedCorpseRiteAccess {
    @Accessor("CORPSES") static ArrayDeque<Grimoire.Corpse> corpses(){throw new AssertionError();}
    @Accessor("clock") static long clock(){throw new AssertionError();}
}
