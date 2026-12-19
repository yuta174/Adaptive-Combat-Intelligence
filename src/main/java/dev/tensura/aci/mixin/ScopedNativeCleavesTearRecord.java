package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedNativeCleaves;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedNativeCleaves.TOMB+"$Tear",remap=false)
public interface ScopedNativeCleavesTearRecord extends ScopedNativeCleaves.Tear {
    @Accessor("level") ServerLevel aci$level();
    @Accessor("caster") LivingEntity aci$caster();
    @Accessor("start") Vec3 aci$start();
    @Accessor("end") Vec3 aci$end();
    @Accessor("source") DamageSource aci$source();
    @Accessor("damage") float aci$damage();
    @Accessor("hitDelay") int aci$delay();
}
