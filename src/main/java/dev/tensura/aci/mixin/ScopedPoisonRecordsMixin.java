package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedPoisonSweeps;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
@Pseudo
@Mixin(targets={ScopedPoisonSweeps.ROAR,ScopedPoisonSweeps.WING},remap=false)
public abstract class ScopedPoisonRecordsMixin implements ScopedPoisonSweeps.Carrier {
    @Shadow @Final private LivingEntity caster;
    @Unique private ScopedPoisonSweeps.Lease aci$lease;
    public LivingEntity aci$poisonOwner(){return caster;}
    public ScopedPoisonSweeps.Lease aci$poisonLease(){return aci$lease;}
    public void aci$poisonLease(ScopedPoisonSweeps.Lease lease){aci$lease=lease;}
}
