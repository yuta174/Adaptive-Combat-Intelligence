package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.entity.shadow.ShadowCloneEntity;
import dev.tensura.aci.GrimoireBursts;
import java.util.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
public final class ScopedShadowSacredGriefNativeState {
    public static final String CLONE="com.github.hvnbael.trnightmare.entity.shadow.ShadowCloneEntity";
    private ScopedShadowSacredGriefNativeState(){}
    @Pseudo @Mixin(targets=GrimoireBursts.SHADOW_DRAGON+"ShadowDragonMagic",remap=false)
    public interface Queue {
        @Accessor("GRIEFS") static List<?> aci$griefs(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=CLONE,remap=false)
    public interface Active {
        @Accessor("ACTIVE") static Map<UUID,List<ShadowCloneEntity>> aci$clones(){throw new AssertionError();}
    }
}
