package dev.tensura.aci.mixin;
import dev.tensura.aci.ShadowImpCube;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="io.github.Memoires.mysticism.ability.skill.extra.DarknessManipulationSkill",remap=false)
abstract class ImpCubeCastMixin {
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> orig){
        return ShadowImpCube.bill(a,i,mode,()->orig.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$exactFoe(LivingEntity a,double reach,boolean allies,boolean see,Operation<LivingEntity> orig){
        return ShadowImpCube.aiming(a,reach,allies,see,()->orig.call(a,reach,allies,see));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$body(Level l,Entity e,Operation<Boolean> orig,ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ShadowImpCube.spawn(l,e,a,i,()->orig.call(l,e));
    }
}
