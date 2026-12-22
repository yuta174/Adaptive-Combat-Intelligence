package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSlayerHazards;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerHazards",remap=false)
abstract class ScopedSlayerHazardTickMixin{
    private static final String P="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerHazards;";
    private static final String E="Lnet/minecraft/world/entity/LivingEntity;";
    @WrapOperation(method="lingerAt",at=@At(value="INVOKE",target="Ljava/util/List;iterator()Ljava/util/Iterator;"),require=1)
    private static Iterator<?> aci$exactPatchMerge(List<?> q,Operation<Iterator<?>> stock){return ScopedSlayerHazards.compatiblePatches(q);}
    @WrapOperation(method="lingerAt",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$nativePatch(List<?> q,Object o,Operation<Boolean> stock){return ScopedSlayerHazards.patchAdd(q,o,()->stock.call(q,o));}
    @WrapMethod(method="onServerTick")
    private static void aci$pruneScoped(ServerTickEvent.Post e,Operation<Void> stock){
        ScopedSlayerHazards.tick(ScopedSlayerHazardQueue.aci$hazards(),e.getServer(),()->stock.call(e));
    }
    @WrapOperation(method="onServerTick",at=@At(value="INVOKE",ordinal=0,target="Ljava/util/Iterator;next()Ljava/lang/Object;"),require=1)
    private static Object aci$exactNativePatch(Iterator<?> x,Operation<Object> stock){return ScopedSlayerHazards.next(stock.call(x));}
    @WrapOperation(method="onServerTick",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static <T extends LivingEntity> List<T> aci$scopedPatchCandidates(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> q,Operation<List<T>> stock){
        return stock.call(w,type,box,(Predicate<T>)t->ScopedSlayerHazards.filter(t)&&q.test(t));
    }
    @WrapOperation(method="onServerTick",at=@At(value="INVOKE",target=P+"afflict("+E+E+"ZIZ)V"),require=1)
    private static void aci$boundNativeAfflict(LivingEntity t,LivingEntity a,boolean radiation,int ticks,boolean stack,Operation<Void> stock){
        ScopedSlayerHazards.patchAfflict(t,a,radiation,ticks,stack,()->stock.call(t,a,radiation,ticks,stack));
    }
    @WrapOperation(method="afflict("+E+E+"ZIZ)V",at=@At(value="INVOKE",target=E+"addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"),require=1)
    private static boolean aci$actualNativeStatus(LivingEntity t,MobEffectInstance e,Entity a,Operation<Boolean> stock){
        return ScopedSlayerHazards.burnInstall(t,e,a,()->stock.call(t,e,a));
    }
    @WrapOperation(method="onHeal",at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/event/entity/living/LivingHealEvent;setAmount(F)V"),require=1)
    private static void aci$healUnmarkedOrLiveOwned(LivingHealEvent e,float amount,Operation<Void> stock){
        if(ScopedSlayerHazards.healing(e.getEntity()))stock.call(e,amount);
    }
}
