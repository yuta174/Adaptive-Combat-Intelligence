package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedTimeReactions;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedTimeReactions.TIME+"$PendingEcho",remap=false)
public interface ScopedTimePendingEchoRecord extends ScopedTimeReactions.EchoState {
    @Accessor("attacker") LivingEntity aci$echoAttacker();
    @Accessor("target") LivingEntity aci$echoTarget();
    @Accessor("source") DamageSource aci$echoSource();
    @Accessor("amount") float aci$echoAmount();
    @Accessor("left") int aci$echoLeft();
}
