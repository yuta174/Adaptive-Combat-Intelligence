package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmareDefenseStances;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets=NightmareDefenseStances.POISON,remap=false)
abstract class ScopedNightmareDefenseHearingMixin implements NightmareDefenseStances.HearingHook {
    @Inject(method="listen",at=@At("HEAD"),cancellable=true,require=1)
    private static void aci$ownOriginalNativeListening(LivingEntity a,CallbackInfo ci){
        if(!NightmareDefenseStances.beforeListen(a))ci.cancel();
    }
    @WrapOperation(method="listen",require=1,at=@At(value="INVOKE",
        target="Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"))
    private static Object aci$exactListenerRecord(Map<?,?> m,Object key,Function<?,?> f,Operation<Object> original,LivingEntity a){
        return NightmareDefenseStances.hearingRecord(a,m,key,()->original.call(m,key,f));
    }
    @WrapOperation(method="listen",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<Mob> aci$onlyOriginalWindup(ServerLevel w,Class<Mob> type,AABB box,Predicate<Mob> eligible,
            Operation<List<Mob>> original,LivingEntity a){
        return original.call(w,type,box,(Predicate<Mob>)m->NightmareDefenseStances.originalRead(a,m)&&eligible.test(m));
    }
    @WrapOperation(method="stopListening",require=1,at=@At(value="INVOKE",
        target="Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$ownNativeRecordRemoval(Map<?,?> m,Object key,Operation<Object> original,LivingEntity a){
        return NightmareDefenseStances.existingMapRemoval(a,m,key)?original.call(m,key):null;
    }
}
