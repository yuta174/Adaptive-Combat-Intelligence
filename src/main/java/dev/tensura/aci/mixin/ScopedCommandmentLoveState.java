package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCommandment;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedCommandment.PKG+"LoveDomain",remap=false)
public interface ScopedCommandmentLoveState {
    @Accessor("EMBRACES") static Map<UUID,?> aci$windows(){throw new AssertionError();}

    @Pseudo @Mixin(targets=ScopedCommandment.PKG+"LoveDomain$Embrace",remap=false)
    interface Window extends ScopedCommandment.EmbraceWindow {
        @Accessor("reduction") double aci$reduction();
        @Accessor("until") long aci$until();
    }

    @Pseudo @Mixin(targets=ScopedCommandment.PKG+"LoveDomain",remap=false)
    abstract class Cast {
        @WrapOperation(method="embrace",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private static List<LivingEntity> aci$onlyEnemy(ServerLevel w,Class<?> type,AABB area,Predicate<?> test,
            Operation<List<LivingEntity>> original,LivingEntity a){
            return ScopedCommandment.embraceRoster(a,w,()->original.call(w,type,area,test));
        }

        @WrapOperation(method="embrace",require=1,at=@At(value="INVOKE",
            target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
        private static Object aci$oneWindow(Map<?,?> windows,Object key,Object value,Operation<Object> original,LivingEntity a){
            return ScopedCommandment.embraceWrite(a,windows,key,value,()->original.call(windows,key,value));
        }
    }
}
