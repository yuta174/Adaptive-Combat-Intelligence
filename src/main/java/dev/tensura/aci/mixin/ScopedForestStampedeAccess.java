package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedForestStampede;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo @Mixin(targets=ScopedForestStampede.COMBAT,remap=false)
public interface ScopedForestStampedeAccess {
    @Invoker("valid") static boolean aci$valid(LivingEntity a,Entity target){throw new AssertionError();}
}
