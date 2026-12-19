package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedWoodFields;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import net.minecraft.world.phys.Vec3;
@Pseudo @Mixin(targets=ScopedWoodFields.FOREST+"$Forest",remap=false)
public interface ScopedWoodForestLocation extends ScopedWoodFields.Center {
    @Accessor("center") Vec3 aci$center();
}