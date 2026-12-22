package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedWoodFields;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedWoodFields.ROOT,remap=false)
public interface ScopedWoodFieldsState {
    @Accessor("LINES") static List<?> aci$roots(){throw new AssertionError();}
}