package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public final class ScopedElementalSpecialState {
    @Pseudo @Mixin(targets=GrimoireBursts.FIRE_DRAGON+"FireDragonMagic",remap=false)
    public interface Whips {@Accessor("WHIPS") static List<?> aci$whips(){throw new AssertionError();}}
    @Pseudo @Mixin(targets=GrimoireBursts.LIGHTNING_DRAGON+"LightningDragonMagic",remap=false)
    public interface Bolts {@Accessor("STRIKES") static List<?> aci$strikes(){throw new AssertionError();}}
    private ScopedElementalSpecialState(){}
}
