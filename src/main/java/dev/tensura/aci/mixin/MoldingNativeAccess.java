package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.entity.maker.MoldBeastEntity;
import java.util.List;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.entity.maker.MoldBeastEntity",remap=false)
public interface MoldingNativeAccess {
    @Accessor("ACTIVE") static Map<String,List<MoldBeastEntity>> aci$nativeMolds(){throw new IllegalStateException("Mold provider accessor not installed");}
}
