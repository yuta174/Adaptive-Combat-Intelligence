package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTempoField;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedTempoField.TIME,remap=false)
abstract class ScopedTempoFieldEffectsMixin {
    @WrapOperation(method="startField",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"),require=1)
    private static boolean aci$realField(List<?> rows,Object entry,Operation<Boolean> stock,ServerLevel w,LivingEntity a,Vec3 center,long seed){
        return ScopedTempoField.admission(rows,entry,w,a,center,()->stock.call(rows,entry));
    }
    @WrapMethod(method="tickFields")
    private static void aci$nativePulse(MinecraftServer server,Operation<Void> stock){ScopedTempoField.tick(server,()->stock.call(server));}
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=0),require=1)
    private static Object aci$outerField(Iterator<?> list,Operation<Object> stock,MinecraftServer s){return ScopedTempoField.field(stock.call(list),s);}
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target=
        "Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=2)
    private static <E extends Entity> List<E> aci$originalPair(ServerLevel w,Class<E> k,AABB box,Predicate<? super E> test,Operation<List<E>> stock){
        return ScopedTempoField.query(w,k,box,test,p->stock.call(w,k,box,p));
    }
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target="Ljava/util/Set;add(Ljava/lang/Object;)Z",ordinal=0),require=1)
    private static boolean aci$skipUnsupportedAttackSpeed(Set<?> set,Object entry,Operation<Boolean> stock){
        return ScopedTempoField.pace(()->stock.call(set,entry));
    }
    @WrapOperation(method="tickFields",at=@At(value="INVOKE",target=
        "Lcom/github/hvnbael/trnightmare/ability/magic/time/TimeMagic;effect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;II)V"),require=4)
    private static void aci$nativeEffect(LivingEntity a,Holder<MobEffect> k,int duration,int amp,Operation<Void> stock){
        ScopedTempoField.nativeEffect(a,k,duration,amp,()->stock.call(a,k,duration,amp));
    }
    @WrapOperation(method="effect",at=@At(value="INVOKE",target=
        "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),require=1)
    private static boolean aci$leasedEffect(LivingEntity a,MobEffectInstance e,Operation<Boolean> stock){
        return ScopedTempoField.install(a,e,()->stock.call(a,e));
    }
}
