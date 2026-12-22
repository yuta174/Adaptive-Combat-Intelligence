package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.architectury.event.EventResult;
import dev.tensura.aci.ScopedNativeSummons;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.EntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.tslat.smartbrainlib.util.BrainUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.ai.behaviour.attack.RetaliateOrTarget",remap=false)
abstract class ScopedNativePegasusTargetMixin {
    @Unique private static final String START="start(Lnet/minecraft/world/entity/Mob;)V";
    @Unique private static final String ALERT="alertAllies(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Mob;)V";
    @Unique private static final String CHANGE="Lio/github/manasmods/manascore/skill/api/EntityEvents$LivingChangeTargetEvent;changeTarget(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/network/api/util/Changeable;)Ldev/architectury/event/EventResult;";
    @Unique private static final String WRITE="Lnet/tslat/smartbrainlib/util/BrainUtils;setTargetOfEntity(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V";

    @WrapOperation(method=START,at=@At(value="INVOKE",target=CHANGE),require=1)
    private EventResult aci$offerOnlyOnScope(EntityEvents.LivingChangeTargetEvent event,LivingEntity mob,
            Changeable<LivingEntity> target,Operation<EventResult> stock,
            @Share("aciPegasusCandidate") LocalRef<LivingEntity> original){
        if(!aci$privatePegasus(mob))return stock.call(event,mob,target);
        LivingEntity proposed=target.get();
        if(!aci$admissible(mob,proposed))return EventResult.interruptFalse();
        original.set(proposed);
        return stock.call(event,mob,target);
    }

    @WrapOperation(method=START,at=@At(value="INVOKE",target=WRITE),require=1)
    private void aci$publishOnlySameNativeTarget(LivingEntity mob,LivingEntity target,Operation<Void> stock,
            @Share("aciPegasusCandidate") LocalRef<LivingEntity> original,
            @Share("aciPegasusAccepted") LocalBooleanRef accepted){
        if(!aci$privatePegasus(mob)&&original.get()==null){stock.call(mob,target);return;}
        if(original.get()!=target||!aci$privatePegasus(mob)||!aci$admissible(mob,target))return;
        var previous=ScopedNativePegasusTargetFrame.CURRENT.get();
        if(previous!=null&&previous.body==mob)return;
        var scope=new ScopedNativePegasusTargetFrame(mob,target);
        ScopedNativePegasusTargetFrame.CURRENT.set(scope);
        try{
            stock.call(mob,target); // both native storage writes happen only after their own events
            accepted.set(scope.brainWritten&&BrainUtils.getTargetOfEntity(mob)==target);
        }finally{
            if(previous==null)ScopedNativePegasusTargetFrame.CURRENT.remove();
            else ScopedNativePegasusTargetFrame.CURRENT.set(previous);
        }
    }

    @WrapOperation(method=START,at=@At(value="INVOKE",
        target="Lnet/tslat/smartbrainlib/util/BrainUtils;clearMemory(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;)V"),require=1)
    private void aci$noStalePathClear(LivingEntity mob,MemoryModuleType<?> type,Operation<Void> stock,
            @Share("aciPegasusCandidate") LocalRef<LivingEntity> original,
            @Share("aciPegasusAccepted") LocalBooleanRef accepted){
        if((!aci$privatePegasus(mob)&&original.get()==null)||accepted.get())stock.call(mob,type);
    }

    @Inject(method=ALERT,at=@At("HEAD"),cancellable=true,require=1)
    private void aci$noOutgoingForeignAlert(ServerLevel world,Mob mob,CallbackInfo cb){
        if(aci$privatePegasus(mob)&&ScopedNativeSummons.suppressAlert(mob))cb.cancel();
    }

    @WrapOperation(method=ALERT,at=@At(value="INVOKE",target=CHANGE),require=1)
    private EventResult aci$noIncomingAlertEvent(EntityEvents.LivingChangeTargetEvent event,LivingEntity mob,
            Changeable<LivingEntity> target,Operation<EventResult> stock){
        return aci$privatePegasus(mob)?EventResult.interruptFalse():stock.call(event,mob,target);
    }

    @WrapOperation(method=ALERT,at=@At(value="INVOKE",target=WRITE),require=1)
    private void aci$noIncomingAlertWrite(LivingEntity mob,LivingEntity target,Operation<Void> stock){
        if(!aci$privatePegasus(mob))stock.call(mob,target);
    }

    @Unique private static boolean aci$privatePegasus(LivingEntity mob){
        return ScopedNativeSummons.marked(mob);
    }

    @Unique private static boolean aci$admissible(LivingEntity mob,LivingEntity target){
        if(target==null||!ScopedNativeSummons.allowTarget(mob,target))return false;
        var prior=BrainUtils.getTargetOfEntity(mob);
        return prior==null||(prior==target&&ScopedNativeSummons.ownsBrainTarget(mob));
    }
}
