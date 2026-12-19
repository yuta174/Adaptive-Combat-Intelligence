package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
@Pseudo
@Mixin(targets=GrimoireBursts.WHITE+"WhiteDragonMagic$Lance",remap=false)
public abstract class ScopedWhiteDragonLanceRecord implements GrimoireBursts.WhiteLance {
    @Shadow LivingEntity target;
    @Shadow Vec3 pos;
    @Shadow Vec3 vel;
    @Shadow @Final long born;
    @Shadow boolean done;
    public LivingEntity aci$target(){return target;}
    public Vec3 aci$pos(){return pos;}
    public Vec3 aci$vel(){return vel;}
    public long aci$born(){return born;}
    public void aci$cancel(){done=true;}
}
