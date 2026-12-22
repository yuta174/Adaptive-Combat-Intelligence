package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedIronDragonSword;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedIronDragonSword.STEEL,remap=false)
public interface ScopedIronDragonSwordAccess {
    @Accessor("SWORDS") static Map<UUID,Object> aci$swords(){throw new AssertionError();}
}
