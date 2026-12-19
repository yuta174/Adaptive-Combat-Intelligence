package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedRequip;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets={ScopedRequip.ARMORY+"$Wheel",ScopedRequip.ARMORY+"$Storm"},remap=false)
public interface ScopedRequipRecordMixin extends ScopedRequip.Carrier {
    @Accessor("caster") LivingEntity aci$actor();
    @Accessor("level") ServerLevel aci$world();
    @Accessor("source") DamageSource aci$source();
}
