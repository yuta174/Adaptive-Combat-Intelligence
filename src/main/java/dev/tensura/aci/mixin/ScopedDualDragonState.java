package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.dualdragon.DualDragon;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=DualDragon.class,remap=false)
public interface ScopedDualDragonState {
    @Accessor(value="ACTIVE",remap=false)
    static Map<UUID,Object> aci$records(){throw new AssertionError();}
    @Accessor(value="SHADOW_REACH",remap=false)
    static ResourceLocation aci$reachId(){throw new AssertionError();}
}
