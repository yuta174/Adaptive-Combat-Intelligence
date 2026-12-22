package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedBattlewillHolds;
import io.github.manasmods.tensura.config.ability.BattlewillConfig;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
public final class ScopedBattlewillHoldConfig {
    private ScopedBattlewillHoldConfig(){}
    public static BattlewillConfig.Battlewill aci$battlewill(){return Reserve.aci$get();}
    public static BattlewillConfig.Formhide aci$formhide(){return Form.aci$get();}
    public static BattlewillConfig.Haze aci$haze(){return Haze.aci$get();}
    @Pseudo @Mixin(targets=ScopedBattlewillHolds.PKG+"ViolentBreakArt",remap=false)
    public interface Break {
        @Accessor("CONFIG") static BattlewillConfig.ViolentBreak aci$get(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedBattlewillHolds.PKG+"BattlewillArt",remap=false)
    public interface Reserve {
        @Accessor("CONFIG") static BattlewillConfig.Battlewill aci$get(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedBattlewillHolds.PKG+"FormhideArt",remap=false)
    public interface Form {
        @Accessor("CONFIG") static BattlewillConfig.Formhide aci$get(){throw new AssertionError();}
    }
    @Pseudo @Mixin(targets=ScopedBattlewillHolds.PKG+"HazeArt",remap=false)
    public interface Haze {
        @Accessor("CONFIG") static BattlewillConfig.Haze aci$get(){throw new AssertionError();}
    }
}
