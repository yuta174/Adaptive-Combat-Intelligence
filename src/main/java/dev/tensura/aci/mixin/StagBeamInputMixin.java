package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.SpiritStagSolarBeam;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.light.SolarBeamMagic;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.magic.beam.BeamProjectile;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=SolarBeamMagic.class,remap=false)
abstract class StagBeamInputMixin {
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/beam/BeamProjectile;spawnLastingBeam(Lnet/minecraft/world/entity/EntityType;FFFLnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;Lcom/mojang/datafixers/util/Pair;I)V"))
    private void aci$oneBeam(EntityType<? extends BeamProjectile> type,float damage,float size,float range,LivingEntity a,ManasSkillInstance i,int mode,
                            Pair<Double,Double> cost,Pair<Double,Double> upkeep,int tick,Operation<Void> original){
        if(SpiritStagSolarBeam.beamStart(a,i,mode,tick))original.call(type,damage,size,range,a,i,mode,cost,upkeep,tick);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;FLnet/minecraft/world/phys/Vec3;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;"))
    private MagicCircle aci$noExtraScopedCircle(float size,int life,MagicCircleVariant variant,LivingEntity a,CompoundTag nbt,float offset,Vec3 vec,
                            ManasSkillInstance i,int mode,Pair<Double,Double> cost,Operation<MagicCircle> original){
        return SpiritStagSolarBeam.scoped()?null:original.call(size,life,variant,a,nbt,offset,vec,i,mode,cost);
    }
}
