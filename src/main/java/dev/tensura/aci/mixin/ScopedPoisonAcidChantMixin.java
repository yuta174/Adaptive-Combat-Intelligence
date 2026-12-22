package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.ScopedAcidChant;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={ScopedAcidChant.NATIVE,ScopedAcidChant.STEEL,ScopedAcidChant.LAVA},remap=false)
abstract class ScopedPoisonAcidChantMixin {
    @WrapOperation(method="chantCircle",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;FLnet/minecraft/world/phys/Vec3;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;"))
    private MagicCircle aci$scopeBornChant(float size,int life,MagicCircleVariant variant,LivingEntity actor,CompoundTag supplied,
                                   float follow,Vec3 offset,ManasSkillInstance skill,int mode,Pair<Double,Double> costs,
                                   Operation<MagicCircle> nativeCall){
        final MagicCircle[] actual=new MagicCircle[1];
        ScopedAcidChant.nativeCircle(actor,skill,mode,supplied,size,life,variant,follow,offset,costs.getFirst(),costs.getSecond(),tag->
            actual[0]=nativeCall.call(size,life,variant,actor,tag,follow,offset,skill,mode,costs));
        return actual[0];
    }
}
