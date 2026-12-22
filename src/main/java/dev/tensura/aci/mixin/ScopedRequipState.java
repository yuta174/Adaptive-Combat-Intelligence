package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedRequip;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=ScopedRequip.ARMORY,remap=false)
public interface ScopedRequipState {
    @Accessor("WHEELS") static Map<?,?> aci$wheels(){throw new AssertionError();}
    @Accessor("STORMS") static List<?> aci$storms(){throw new AssertionError();}
}
