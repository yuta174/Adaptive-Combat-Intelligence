package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAspectualJails;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import io.github.manasmods.tensura.entity.magic.barrier.BarrierEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Unique;
@Mixin(value=BarrierEntity.class,remap=false)
abstract class ScopedAspectualJailFactoryMixin {
    @Unique private static final String ACI_FACTORY="getLastingBarrier(Lnet/minecraft/world/entity/EntityType;FFFIFLnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;Lcom/mojang/datafixers/util/Pair;I)Lio/github/manasmods/tensura/entity/magic/barrier/BarrierEntity;";
    @WrapOperation(method=ACI_FACTORY,require=2,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private static boolean aci$firstJailDebit(LivingEntity a,double ap,double mp,Operation<Boolean> original){
        return ScopedAspectualJails.firstDebit(a,ap,mp,()->original.call(a,ap,mp));
    }
    @WrapOperation(method=ACI_FACTORY,require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$leaseExactJail(Level w,Entity body,Operation<Boolean> original){
        return ScopedAspectualJails.physicalBody(w,body,()->original.call(w,body));
    }
}
