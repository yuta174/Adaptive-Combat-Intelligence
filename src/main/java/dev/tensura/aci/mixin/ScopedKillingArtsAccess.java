package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedKillingArts;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

public final class ScopedKillingArtsAccess {
    @Pseudo @Mixin(targets=ScopedKillingArts.BULLET_TYPE,remap=false)
    public interface Bullet {
        @Accessor("BARRAGES") static List<Object> aci$barrages(){throw new AssertionError();}
        @Accessor("BULLETS") static List<Object> aci$bullets(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedKillingArts.BURST_TYPE,remap=false)
    public interface Burst {
        @Accessor("CHARGES") static List<Object> aci$charges(){throw new AssertionError();}
    }
    private ScopedKillingArtsAccess(){}
}
