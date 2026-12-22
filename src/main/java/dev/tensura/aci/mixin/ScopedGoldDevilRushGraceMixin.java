package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedGoldDevil;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit",remap=false)
abstract class ScopedGoldDevilRushGraceMixin {
    @WrapOperation(method="noFall",at=@At(value="INVOKE",
        target="Ljava/util/Map;merge(Ljava/lang/Object;Ljava/lang/Object;Ljava/util/function/BiFunction;)Ljava/lang/Object;"),require=1)
    private static Object aci$rushNativeGrace(Map<?,?> m,Object id,Object time,BiFunction<?,?,?> op,
             Operation<Object> stock,LivingEntity a,int ticks){
        return ScopedGoldDevil.addRushGrace(m,id,time,op,(map,f)->stock.call(map,id,time,f),a,ticks);
    }
    @WrapOperation(method="noFall",at=@At(value="FIELD",
        target="Lnet/minecraft/world/entity/LivingEntity;fallDistance:F",opcode=Opcodes.PUTFIELD),require=1)
    private static void aci$rushNativeFallWrite(LivingEntity a,float distance,Operation<Void> stock){
        if(ScopedGoldDevil.rushGraceFallWrite(a))stock.call(a,distance);
    }
    @WrapOperation(method="fallProtected",at=@At(value="INVOKE",
        target="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
    private static Object aci$rushNativeQuery(Map<?,?> m,Object id,Operation<Object> stock,LivingEntity a){
        return ScopedGoldDevil.readRushGrace(a,id,()->stock.call(m,id));
    }
}
