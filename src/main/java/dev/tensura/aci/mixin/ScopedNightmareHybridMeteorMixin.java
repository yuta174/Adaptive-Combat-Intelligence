package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedNightmareHybrids;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.dualdragon.HybridDragon$Meteor",remap=false)
abstract class ScopedNightmareHybridMeteorMixin implements ScopedNightmareHybrids.MeteorRecord {
    @Shadow @Final private Vec3 at;
    @Shadow @Final private long when;
    @Override public Vec3 aci$at(){return at;}
    @Override public long aci$when(){return when;}
}
