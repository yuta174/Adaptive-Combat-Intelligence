package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedCommandment;
import java.util.Map;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo @Mixin(targets=ScopedCommandment.PKG+"FaithDomain",remap=false)
abstract class ScopedCommandmentFaithMixin {
    @WrapMethod(method="beginUnwavering")
    private static void aci$faith(LivingEntity a,Operation<Void> original){ScopedCommandment.effect(a,true,()->original.call(a));}
    @WrapOperation(method="beginUnwavering",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$own(Map<?,?> map,Object key,Object v,Operation<Object> original,LivingEntity a){
        return ScopedCommandment.window(a,map,key,v,()->original.call(map,key,v));
    }
    @WrapMethod(method="unwavering")
    private static boolean aci$window(LivingEntity a,Operation<Boolean> original){return ScopedCommandment.nativeWindow(a,()->original.call(a));}
}