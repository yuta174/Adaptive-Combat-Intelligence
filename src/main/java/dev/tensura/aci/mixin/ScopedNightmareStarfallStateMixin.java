package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedStarfallRush;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedStarfallRush.STAR+"StellarMagic$Rush",remap=false)
abstract class ScopedNightmareStarfallStateMixin implements ScopedStarfallRush.Rush {
    @Accessor("caster") public abstract LivingEntity aci$starCaster();
    @Accessor("source") public abstract DamageSource aci$starSource();
    @Accessor("damage") public abstract float aci$starDamage();
    @Accessor("until") public abstract long aci$starUntil();
    @Accessor("last") public abstract Vec3 aci$starLast();
}
