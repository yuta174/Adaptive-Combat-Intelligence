package dev.tensura.aci.mixin;

import dev.tensura.aci.NightmaresLances;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets=NightmaresLances.MAKER+"$Floor",remap=false)
public interface NightmaresFloorAccess {
    @Accessor("source") DamageSource aci$floorSource();
    @Accessor("center") Vec3 aci$floorCenter();
}
