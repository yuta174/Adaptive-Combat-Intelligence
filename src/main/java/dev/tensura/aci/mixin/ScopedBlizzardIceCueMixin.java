package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedBlizzardFields;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import io.github.manasmods.tensura.entity.magic.MagicCircle;
import org.spongepowered.asm.mixin.Unique;
@Mixin(value=MagicCircle.class,remap=false)
abstract class ScopedBlizzardIceCueMixin {
    @Unique private static final String FOLLOW="castMagicCircle(Ljava/lang/String;FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;ZLnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;FFLnet/minecraft/world/phys/Vec3;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;";
    @WrapOperation(method=FOLLOW,require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$ownedFollowingCue(Level w,Entity e,Operation<Boolean> original){
        return ScopedBlizzardFields.cue(w,e,()->original.call(w,e));
    }
}
