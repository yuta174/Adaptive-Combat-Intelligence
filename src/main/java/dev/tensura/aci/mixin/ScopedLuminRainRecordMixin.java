package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedLumin;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets={ScopedLumin.RAIN,ScopedLumin.DAWN},remap=false)
public abstract class ScopedLuminRainRecordMixin implements ScopedLumin.RainCarrier {
    @Shadow @Final private LivingEntity caster;
    @Unique private ScopedLumin.Lease aci$lease;
    public LivingEntity aci$luminOwner(){return caster;}
    public ScopedLumin.Lease aci$luminLease(){return aci$lease;}
    public void aci$luminLease(ScopedLumin.Lease lease){aci$lease=lease;}
}
