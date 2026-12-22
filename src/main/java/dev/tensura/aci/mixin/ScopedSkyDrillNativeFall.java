package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSkyDrill;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit",remap=false)
abstract class ScopedSkyDrillNativeFall {
    @WrapOperation(method="noFall",at=@At(value="INVOKE",
        target="Ljava/util/Map;merge(Ljava/lang/Object;Ljava/lang/Object;Ljava/util/function/BiFunction;)Ljava/lang/Object;"),require=1)
    private static Object aci$scopedNativeMerge(Map<?,?> receiv,Object id,Object end,BiFunction<?,?,?> combine,Operation<Object> stock,LivingEntity t,int ticks) {
        return ScopedSkyDrill.mergeFall(receiv,id,end,combine,(map,fn)->stock.call(map,id,end,fn),t,ticks);
    }
    @WrapOperation(method="noFall",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;fallDistance:F",
        opcode=Opcodes.PUTFIELD),require=1)
    private static void aci$scopeNativeReset(LivingEntity t,float distance,Operation<Void> stock){
        if(ScopedSkyDrill.nativeFallReset(t,distance))stock.call(t,distance);
    }
    @WrapOperation(method="fallProtected",at=@At(value="INVOKE",target="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
    private static Object aci$scopedNativeRead(Map<?,?> map,Object id,Operation<Object> stock,LivingEntity t) {
        return ScopedSkyDrill.fallRead(t,id,()->stock.call(map,id));
    }
}
