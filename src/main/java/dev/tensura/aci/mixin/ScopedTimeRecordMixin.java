package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedTime;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets=ScopedTime.AGING,remap=false)
public abstract class ScopedTimeRecordMixin implements ScopedTime.AgingCarrier {
    @Shadow @Final private LivingEntity target;
    @Unique private ScopedTime.Frame aci$timeFrame;
    public LivingEntity aci$agingTarget(){return target;}
    public ScopedTime.Frame aci$timeFrame(){return aci$timeFrame;}
    public void aci$timeFrame(ScopedTime.Frame x){aci$timeFrame=x;}
}
