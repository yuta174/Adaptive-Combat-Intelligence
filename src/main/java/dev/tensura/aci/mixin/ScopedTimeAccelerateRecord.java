package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedTimeAccelerate;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=ScopedTimeAccelerate.ACCEL,remap=false)
public interface ScopedTimeAccelerateRecord extends ScopedTimeAccelerate.NativeAccel {
    @Override @Accessor("entity") LivingEntity aci$subject();
    @Override @Accessor("left") int aci$left();
    @Override @Accessor("left") void aci$left(int n);
}
