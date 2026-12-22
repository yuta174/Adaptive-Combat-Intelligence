package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedDevilZerothDefenses;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.DevilSlayerArts$Wall",remap=false)
abstract class ScopedDevilZerothWallRecordMixin implements ScopedDevilZerothDefenses.Wall{
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private LivingEntity owner;
    @Shadow @Final private Vec3 center;
    @Shadow @Final private Vec3 normal;
    @Shadow @Final private Vec3 right;
    @Shadow @Final private double width;
    @Shadow @Final private double height;
    @Shadow @Final private long until;
    public ServerLevel aci$world(){return level;}
    public LivingEntity aci$actor(){return owner;}
    public Vec3 aci$center(){return center;}
    public Vec3 aci$normal(){return normal;}
    public Vec3 aci$right(){return right;}
    public double aci$width(){return width;}
    public double aci$height(){return height;}
    public long aci$until(){return until;}
}
