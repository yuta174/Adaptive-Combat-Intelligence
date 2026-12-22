package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedGoldDevil;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedGoldDevil.PKG+"SlayerArts",remap=false)
abstract class ScopedGoldDevilSealMixin {
    @WrapOperation(method="sealHealing",at=@At(value="INVOKE",
        target="Ljava/util/Map;merge(Ljava/lang/Object;Ljava/lang/Object;Ljava/util/function/BiFunction;)Ljava/lang/Object;"),require=1)
    private static Object aci$scopeOnlyOwnSeal(Map<?,?> m,Object key,Object value,BiFunction<?,?,?> op,
                   Operation<Object> stock,LivingEntity t,int ticks){
        return ScopedGoldDevil.addSeal(m,key,value,(map,fn)->stock.call(map,key,value,fn),op,t,ticks);
    }
    @WrapOperation(method="frozen",at=@At(value="INVOKE",target="Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
    private static Object aci$nativeHealReadsOwnOrForeign(Map<?,?> m,Object key,Operation<Object> stock,LivingEntity t){
        return ScopedGoldDevil.readSeal(t,key,()->stock.call(m,key));
    }
}
