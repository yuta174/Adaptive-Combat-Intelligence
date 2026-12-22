package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import dev.tensura.aci.ScopedDevilZeroth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;

@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.DevilSlayerArts$Burst",remap=false)
abstract class ScopedDevilZerothBurstMixin implements ScopedDevilZeroth.Body {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private SlayerArts.Striker striker;
    @Shadow @Final private Vec3 center;
    @Shadow @Final private long at;
    @Override public ServerLevel aci$level(){return level;}
    @Override public SlayerArts.Striker aci$striker(){return striker;}
    @Override public boolean aci$bow(){return false;}
    @Override public Vec3 aci$point(){return center;}
    @Override public long aci$at(){return at;}
}
