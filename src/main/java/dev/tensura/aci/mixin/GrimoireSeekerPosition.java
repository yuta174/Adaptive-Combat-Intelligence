package dev.tensura.aci.mixin;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSeekers$Seeker",remap=false)
public interface GrimoireSeekerPosition {
    @Accessor("pos") Vec3 aci$pos();
}
