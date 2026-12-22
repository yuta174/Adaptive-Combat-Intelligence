package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCoreRadial;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedCoreRadialConfigs {
    @Pseudo @Mixin(targets=ScopedCoreRadial.PREFIX+"spiritual.wind.AerialBladeMagic",remap=false)
    public interface Aerial {@Accessor("CONFIG") static SpiritualMagicConfig.AerialBlade aci$config(){throw new AssertionError();}}
    @Pseudo @Mixin(targets=ScopedCoreRadial.PREFIX+"spiritual.light.SolarFlareMagic",remap=false)
    public interface Flare {@Accessor("CONFIG") static SpiritualMagicConfig.SolarFlare aci$config(){throw new AssertionError();}}
    @Pseudo @Mixin(targets=ScopedCoreRadial.PREFIX+"aspectual.illusion.ConfusionMagic",remap=false)
    public interface Confuse {@Accessor("CONFIG") static AspectualMagicConfig.Confusion aci$config(){throw new AssertionError();}}
    @Pseudo @Mixin(targets=ScopedCoreRadial.PREFIX+"spiritual.darkness.DarknessMagic",remap=false)
    public interface Dark {@Accessor("CONFIG") static SpiritualMagicConfig.Darkness aci$config(){throw new AssertionError();}}
    private ScopedCoreRadialConfigs(){}
}
