package dev.tensura.aci.mixin;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(value=MobEffectInstance.class,remap=false)
public interface ScopedTimedControlEffectState {
    @Accessor("hiddenEffect") MobEffectInstance aci$hidden();
    @Accessor("duration") void aci$duration(int duration);
}