package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedChantedSteel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
@Pseudo
@Mixin(targets={ScopedChantedSteel.ROAR,ScopedChantedSteel.SPIKE},remap=false)
public abstract class ScopedSteelRecordsMixin implements ScopedChantedSteel.Carrier {
    @Shadow @Final private LivingEntity caster;
    @Unique private ScopedChantedSteel.Lease aci$lease;
    public LivingEntity aci$steelOwner(){return caster;}
    public ScopedChantedSteel.Lease aci$steelLease(){return aci$lease;}
    public void aci$steelLease(ScopedChantedSteel.Lease lease){aci$lease=lease;}
}
