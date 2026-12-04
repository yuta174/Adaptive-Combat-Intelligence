package dev.tensura.aci.mixin;

import dev.tensura.aci.NightmaresLances;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets=NightmaresLances.MAKER+"$Volley",remap=false)
public interface NightmaresVolleyAccess extends NightmaresLances.SourceAccess {
    @Accessor("source") DamageSource aci$source();
}
