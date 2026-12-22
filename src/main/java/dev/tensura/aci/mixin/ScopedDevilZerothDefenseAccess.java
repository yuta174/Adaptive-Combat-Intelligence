package dev.tensura.aci.mixin;

import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts",remap=false)
public interface ScopedDevilZerothDefenseAccess{
    @Accessor("BLADES") static Map<?,?> aci$blades(){throw new IllegalStateException();}
    @Accessor("PENDING") static List<?> aci$pending(){throw new IllegalStateException();}
    @Accessor("BLADE_REACH") static ResourceLocation aci$reachId(){throw new IllegalStateException();}
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic",remap=false)
    interface Chant {
        @Invoker("chargeBit") long aci$nativeChargeBit();
    }
    @Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.DevilSlayerArts",remap=false)
    interface Walls {
        @Accessor("WALLS") static List<?> aci$walls(){throw new IllegalStateException();}
    }
}
