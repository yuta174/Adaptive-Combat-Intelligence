package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.light.dragon.WhiteDragonMagic;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets=GrimoireBursts.WHITE+"WhiteDragonMagic$Ray",remap=false)
public abstract class ScopedWhiteDragonRayRecord implements GrimoireBursts.WhiteRay {
    @Unique private GrimoireBursts.Frame aci$scope;
    @Shadow @Final ServerLevel level;
    @Shadow @Final WhiteDragonMagic.Cast cast;
    @Shadow @Final List<?> targets;
    @Shadow @Final List<?> lances;
    @Shadow @Final float lanceDamage;
    @Shadow @Final float cap;
    public GrimoireBursts.Frame aci$whiteRay(){return aci$scope;}
    public void aci$whiteRay(GrimoireBursts.Frame f){aci$scope=f;}
    public ServerLevel aci$level(){return level;}
    public WhiteDragonMagic.Cast aci$cast(){return cast;}
    public List<?> aci$targets(){return targets;}
    public List<?> aci$lances(){return lances;}
    public float aci$lanceDamage(){return lanceDamage;}
    public float aci$cap(){return cap;}
}
