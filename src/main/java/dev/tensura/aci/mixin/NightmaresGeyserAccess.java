package dev.tensura.aci.mixin;

import dev.tensura.aci.NightmaresGeysers;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets=NightmaresGeysers.FORMS+"$Geyser",remap=false)
public interface NightmaresGeyserAccess {
    @Accessor("source") DamageSource aci$geyserSource();
}
