package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.merlin.MerlinElement;
import dev.tensura.aci.ScopedMerlinPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets=ScopedMerlinPress.P+"MerlinMagicHelper$Ball",remap=false)
public abstract class ScopedMerlinBallRecord implements ScopedMerlinPress.Ball {
    @Shadow @Final ServerLevel level;
    @Shadow @Final UUID caster;
    @Shadow @Final ManasSkillInstance instance;
    @Shadow @Final Magic magic;
    @Shadow @Final MerlinElement element;
    @Shadow @Final boolean fake;
    @Shadow @Final Vec3 vel;
    @Shadow @Final int life;
    @Shadow @Final float damage;
    @Shadow @Final float size;
    @Shadow Vec3 pos;
    @Unique private ScopedMerlinPress.Frame aci$scope;
    public ScopedMerlinPress.Frame aci$merlin(){return aci$scope;}
    public void aci$merlin(ScopedMerlinPress.Frame frame){aci$scope=frame;}
    public ServerLevel aci$level(){return level;}
    public UUID aci$caster(){return caster;}
    public ManasSkillInstance aci$slot(){return instance;}
    public Magic aci$magic(){return magic;}
    public MerlinElement aci$element(){return element;}
    public boolean aci$fake(){return fake;}
    public Vec3 aci$pos(){return pos;}
    public Vec3 aci$vel(){return vel;}
    public int aci$life(){return life;}
    public float aci$damage(){return damage;}
    public float aci$size(){return size;}
}
