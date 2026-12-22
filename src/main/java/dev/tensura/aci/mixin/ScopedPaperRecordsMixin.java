package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedPaper;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets={ScopedPaper.SHURIKEN,ScopedPaper.BUTTERFLY,ScopedPaper.SEA},remap=false)
public abstract class ScopedPaperRecordsMixin implements ScopedPaper.Carrier {
    @Shadow @Final private LivingEntity caster;
    @Unique private ScopedPaper.Lease aci$paperLease;
    public LivingEntity aci$paperOwner(){return caster;}
    public ScopedPaper.Lease aci$paperLease(){return aci$paperLease;}
    public void aci$paperLease(ScopedPaper.Lease x){aci$paperLease=x;}
}
