package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.XzsSovereignRays;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.maxime.infernoskills.server.FxManager",remap=false)
abstract class XzsSovereignRaysQueueMixin {
 @WrapOperation(method="start",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
 private static boolean aci$start(List<Object> q,Object fx,Operation<Boolean> original){
    return dev.tensura.aci.XzsHeatBlade.enqueue(fx,()->dev.tensura.aci.XzsIceHail.enqueue(fx,()->XzsSovereignRays.enqueue(fx,()->original.call(q,fx))));
 }
}
