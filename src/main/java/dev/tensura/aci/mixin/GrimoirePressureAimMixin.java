package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$Silence",remap=false)
public abstract class GrimoirePressureAimMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/misc/MiscSpellTargets;aimPoint(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 aci$ownCenter(ServerLevel w,LivingEntity a,double range,Operation<Vec3> nativeAim){
        return GrimoireBursts.pressureAim(w,a,range,()->nativeAim.call(w,a,range));
    }
}
