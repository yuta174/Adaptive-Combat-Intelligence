package dev.tensura.aci.mixin;

import dev.tensura.aci.NightmaresLances;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets=NightmaresLances.MAKER+"$Lance",remap=false)
public interface NightmaresImpactAccess extends NightmaresLances.ImpactAccess {
    @Accessor("source") DamageSource aci$source();
    @Accessor("target") LivingEntity aci$target();
}
