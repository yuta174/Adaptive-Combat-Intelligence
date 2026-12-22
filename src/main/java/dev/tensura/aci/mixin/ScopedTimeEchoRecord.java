package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedTimeReactions;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedTimeReactions.TIME+"$Echoing",remap=false)
public interface ScopedTimeEchoRecord extends ScopedTimeReactions.ReactionState {
    @Accessor("entity") LivingEntity aci$reactionActor();
    @Accessor("left") int aci$reactionLeft();
}
