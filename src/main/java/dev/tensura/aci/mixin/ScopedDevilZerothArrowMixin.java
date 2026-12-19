package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import dev.tensura.aci.ScopedDevilZeroth;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;

@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.DevilSlayerArts$Arrow",remap=false)
abstract class ScopedDevilZerothArrowMixin implements ScopedDevilZeroth.Body {
    @Shadow @Final ServerLevel level;
    @Shadow @Final SlayerArts.Striker striker;
    @Shadow @Final Vec3 dir;
    @Shadow @Final Set<Integer> pierced;
    @Shadow Vec3 pos;
    @Shadow double traveled;
    @Override public ServerLevel aci$level(){return level;}
    @Override public SlayerArts.Striker aci$striker(){return striker;}
    @Override public boolean aci$bow(){return true;}
    @Override public Vec3 aci$point(){return pos;}
    @Override public Vec3 aci$dir(){return dir;}
    @Override public double aci$traveled(){return traveled;}
    @Override public boolean aci$emptyPierced(){return pierced.isEmpty();}
}
