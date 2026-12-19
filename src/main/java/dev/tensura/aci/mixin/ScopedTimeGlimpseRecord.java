package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedTimeReactions;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedTimeReactions.JULIUS+"$Glimpse",remap=false)
public interface ScopedTimeGlimpseRecord extends ScopedTimeReactions.ReactionState {
    @Accessor("caster") LivingEntity aci$reactionActor();
    @Accessor("left") int aci$reactionLeft();
}
