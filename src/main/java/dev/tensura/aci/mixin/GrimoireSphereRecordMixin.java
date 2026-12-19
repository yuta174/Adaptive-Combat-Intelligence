package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpheres$Sphere",remap=false)
public abstract class GrimoireSphereRecordMixin implements GrimoireBursts.SphereRecord {
    @Unique private GrimoireBursts.Frame aci$scope;
    public GrimoireBursts.Frame aci$sphereScope(){return aci$scope;}
    public void aci$sphereScope(GrimoireBursts.Frame value){aci$scope=value;}
    @Accessor("level") public abstract ServerLevel aci$sphereWorld();
    @Accessor("caster") public abstract LivingEntity aci$sphereCaster();
    @Accessor("center") public abstract Vec3 aci$sphereCenter();
    @Accessor("radius") public abstract double aci$sphereRadius();
    @Accessor("until") public abstract long aci$sphereUntil();
}
