package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.ScopedCoreBeams;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.beam.BeamProjectile;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(targets={ScopedCoreBeams.DARK_TYPE,ScopedCoreBeams.BLOOD_TYPE},remap=false)
abstract class ScopedCoreBeamInputMixin {
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/beam/BeamProjectile;spawnLastingBeam(Lnet/minecraft/world/entity/EntityType;FFIFFLnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;Lcom/mojang/datafixers/util/Pair;I)V"))
    private void aci$start(EntityType<? extends BeamProjectile> type,float damage,float size,int life,float range,float explosion,
                          Vec3 eye,LivingEntity a,ManasSkillInstance i,int mode,Pair<Double,Double> pay,Pair<Double,Double> upkeep,int tick,
                          Operation<Void> original){
        if(ScopedCoreBeams.begin(a,i,mode,tick))original.call(type,damage,size,life,range,explosion,eye,a,i,mode,pay,upkeep,tick);
    }
}
