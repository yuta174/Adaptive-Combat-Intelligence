package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=GrimoireBursts.WHITE+"WhiteDragonMagic$Mark",remap=false)
abstract class ScopedWhiteDragonClawRecordMixin implements GrimoireBursts.WhiteClawMark{
    @Unique private GrimoireBursts.Frame aci$heldMark;
    @Override public GrimoireBursts.Frame aci$whiteClaw(){return aci$heldMark;}
    @Override public void aci$whiteClaw(GrimoireBursts.Frame f){if(aci$heldMark==null)aci$heldMark=f;}
    @Override @Accessor("caster") public abstract LivingEntity aci$caster();
    @Override @Accessor("target") public abstract LivingEntity aci$target();
    @Override @Accessor("until") public abstract long aci$until();
}
