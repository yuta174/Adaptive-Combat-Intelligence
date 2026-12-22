package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedFireWalls;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(targets=ScopedFireWalls.ILLUSION_CLASS,remap=false)
abstract class ScopedFireWallIllusionMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedFireWalls.payment(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="placePillars",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$body(Level where,Entity e,Operation<Boolean> stock,Level nativeWorld,BlockPos floor,LivingEntity a,ManasSkillInstance i,int height,int life){
        return ScopedFireWalls.insert(where,e,a,i,floor,()->stock.call(where,e));
    }
}
