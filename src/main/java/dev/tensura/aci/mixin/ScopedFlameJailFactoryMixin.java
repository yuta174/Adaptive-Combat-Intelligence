package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedFlameJails;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import io.github.manasmods.tensura.entity.magic.barrier.BarrierEntity;
import org.spongepowered.asm.mixin.Unique;
@Mixin(value=BarrierEntity.class,remap=false)
abstract class ScopedFlameJailFactoryMixin {
    @Unique private static final String ACI_FACTORY="spawnLastingBarrier(Lnet/minecraft/world/entity/EntityType;FFFIFLnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;Lcom/mojang/datafixers/util/Pair;I)V";
    @WrapOperation(method=ACI_FACTORY,require=2,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private static boolean aci$onlyInitialFlareCost(LivingEntity a,double ap,double mp,Operation<Boolean> original){
        return ScopedFlameJails.flarePay(a,ap,mp,()->original.call(a,ap,mp));
    }
    @WrapOperation(method=ACI_FACTORY,require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$leasedFirstFlareBody(Level w,Entity e,Operation<Boolean> original){
        return ScopedFlameJails.physicalBody(w,e,false,()->original.call(w,e));
    }
    @WrapOperation(method=ACI_FACTORY,require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/magic/barrier/BarrierEntity;increaseLife(I)V"))
    private static void aci$oneOgreNativeExtension(BarrierEntity body,int ticks,Operation<Void> original){
        ScopedFlameJails.nativeFlareGrowth(body,ticks,()->original.call(body,ticks));
    }

}
