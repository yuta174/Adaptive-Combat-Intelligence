package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedSkySupport;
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
@Pseudo
@Mixin(targets={ScopedSkySupport.PKG+"SkyDragonMagic$Breath",ScopedSkySupport.PKG+"SkyDragonMagic$Sweep"},remap=false)
public abstract class ScopedSkyStrikeRecords implements GrimoireBursts.SkyStrikeRecord {
    @Shadow @Final private DragonSlayerKit.Striker striker;
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private long start;
    @Unique private GrimoireBursts.Frame aci$lease;
    public GrimoireBursts.Frame aci$skyStrike(){return aci$lease;}
    public void aci$skyStrike(GrimoireBursts.Frame f){aci$lease=f;}
    public DragonSlayerKit.Striker aci$skyStriker(){return striker;}
    public ServerLevel aci$skyWorld(){return level;}
    public long aci$skyStart(){return start;}
}
