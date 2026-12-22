package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.architectury.event.EventResult;
import dev.tensura.aci.DaemonWindGuard;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.SkillHelper;
import io.github.manasmods.tensura.event.TensuraEntityEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=SkillHelper.class,remap=false)
abstract class DaemonWindGuardMovementMixin {
    private static final String PUSH="pushBackFromPos(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;FD)V";
    @WrapOperation(method=PUSH,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/event/TensuraEntityEvents$ForceMovementEvent;move(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lio/github/manasmods/manascore/network/api/util/Changeable;)Ldev/architectury/event/EventResult;"))
    private static EventResult aci$vetoChangedVector(TensuraEntityEvents.ForceMovementEvent event,Entity target,Entity caster,
                       ManasSkillInstance source,Changeable<Vec3> vector,Operation<EventResult> original){
        return DaemonWindGuard.movement(target,caster,source,vector,()->original.call(event,target,caster,source,vector));
    }
    @WrapOperation(method=PUSH,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private static void aci$guardNativeMotion(LivingEntity target,Vec3 vector,Operation<Void> original){
        if(DaemonWindGuard.mayMove(target,vector))original.call(target,vector);
    }
}
