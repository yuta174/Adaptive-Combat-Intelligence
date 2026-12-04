package dev.tensura.aci.mixin;
import dev.tensura.aci.NightmaresLances;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets=NightmaresLances.MAKER+"$Cannon",remap=false)
public interface NightmaresCannonAccess {
    @Accessor("caster") LivingEntity aci$cannonCaster();
}
