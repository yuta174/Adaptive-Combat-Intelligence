package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.ShotArt;
import dev.tensura.aci.ScopedGravitySingularity;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms$Shot",remap=false)
abstract class ScopedGravitySingularityShotMixin implements ScopedGravitySingularity.Shot {
    @Shadow @Final ServerLevel level;
    @Shadow @Final SlayerArts.Striker striker;
    @Shadow @Final ShotArt art;
    @Shadow @Final Vec3 dir;
    @Shadow @Final Set<Integer> pierced;
    @Shadow Vec3 pos;
    @Shadow double traveled;
    @Shadow int generation;
    @Shadow float power;
    @Override public ServerLevel aci$world(){return level;}
    @Override public SlayerArts.Striker aci$striker(){return striker;}
    @Override public ShotArt aci$art(){return art;}
    @Override public Vec3 aci$point(){return pos;}
    @Override public Vec3 aci$dir(){return dir;}
    @Override public double aci$travel(){return traveled;}
    @Override public int aci$generation(){return generation;}
    @Override public float aci$power(){return power;}
    @Override public boolean aci$unpierced(){return pierced.isEmpty();}
}
