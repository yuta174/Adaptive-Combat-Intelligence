package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMoldings;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.earth.wood.WoodBinds",remap=false)
public interface MoldingThornState {
    @Accessor("BINDS") static Map<?,?> aci$binds(){throw new AssertionError();}
    @Accessor("ROOT_ID") static ResourceLocation aci$rootId(){throw new AssertionError();}
}
