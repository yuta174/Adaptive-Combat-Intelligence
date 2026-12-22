package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedMerlinPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets=ScopedMerlinPress.P+"MerlinMagicHelper$Storm",remap=false)
public abstract class ScopedMerlinStormRecord implements ScopedMerlinPress.Storm {
    @Shadow @Final ServerLevel level;
    @Shadow @Final UUID caster;
    @Shadow @Final ManasSkillInstance instance;
    @Shadow @Final Magic magic;
    @Shadow @Final Vec3 center;
    @Shadow @Final double radius;
    @Shadow @Final double height;
    @Shadow @Final long start;
    @Shadow @Final long until;
    @Shadow @Final float damage;
    @Unique private ScopedMerlinPress.Frame aci$scope;
    public ScopedMerlinPress.Frame aci$merlin(){return aci$scope;}
    public void aci$merlin(ScopedMerlinPress.Frame f){aci$scope=f;}
    public ServerLevel aci$level(){return level;}
    public UUID aci$caster(){return caster;}
    public ManasSkillInstance aci$slot(){return instance;}
    public Magic aci$magic(){return magic;}
    public Vec3 aci$center(){return center;}
    public double aci$radius(){return radius;}
    public double aci$height(){return height;}
    public long aci$start(){return start;}
    public long aci$until(){return until;}
    public float aci$damage(){return damage;}
}
