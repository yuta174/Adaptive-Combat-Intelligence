package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ArcaneSenseToggles;
import dev.tensura.aci.ScopedCorePaidDodge;
import io.github.manasmods.manascore.network.api.util.Changeable;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets="io.github.manasmods.tensura.handler.AttributeHandler",remap=false)
abstract class ScopedCoreDodgeReadMixin {
    @WrapOperation(method="lambda$init$3",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;getAttributeValue(Lnet/minecraft/core/Holder;)D",ordinal=2))
    private static double aci$guardMelee(LivingEntity entity,Holder<Attribute> attr,Operation<Double> original,
                                        LivingEntity defender,DamageSource source,float unused){
        return entity!=defender||ArcaneSenseToggles.dodgeRead(entity,attr,source,null)
            ?ScopedCorePaidDodge.read(entity,attr,source,null,()->original.call(entity,attr)):Double.NEGATIVE_INFINITY;
    }
    @WrapOperation(method="lambda$init$4",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;getAttributeValue(Lnet/minecraft/core/Holder;)D",ordinal=0))
    private static double aci$guardProjectile(LivingEntity entity,Holder<Attribute> attr,Operation<Double> original,
                                             HitResult result,Projectile projectile,Changeable<?> deflection,Changeable<?> resolution){
        return ArcaneSenseToggles.dodgeRead(entity,attr,null,projectile)
            ?ScopedCorePaidDodge.read(entity,attr,null,projectile,()->original.call(entity,attr)):Double.NEGATIVE_INFINITY;
    }
}
