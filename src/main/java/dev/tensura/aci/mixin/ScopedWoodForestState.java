package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedWoodFields;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedWoodFields.FOREST,remap=false)
public interface ScopedWoodForestState {
    @Accessor("FORESTS") static List<?> aci$forests(){throw new AssertionError();}
}