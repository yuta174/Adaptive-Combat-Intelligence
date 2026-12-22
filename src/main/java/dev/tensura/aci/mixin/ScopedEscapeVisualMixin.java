package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedEscapeAnchor;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=MagicCircle.class,remap=false)
abstract class ScopedEscapeVisualMixin {
    @WrapOperation(method="castMagicCircle(Ljava/lang/String;FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;ZLnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;FFLnet/minecraft/world/phys/Vec3;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;",require=1,
        at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$onlyNewNativeAnchor(Level l,Entity e,Operation<Boolean> original,String key,float size,int life,
            MagicCircleVariant variant,boolean spin,LivingEntity actor,CompoundTag n){
        return ScopedEscapeAnchor.insert(actor,n,e,()->original.call(l,e));
    }
}
