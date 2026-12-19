package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeBladeDashes;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(targets=ScopedNativeBladeDashes.PACKAGE+"ShadowStrikerSkill",remap=false)
abstract class ScopedNativeBladeDashShadowQueryMixin {
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$originalOnly(Level w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> call){
        return ScopedNativeBladeDashes.<T>pick(w,p,next->call.call(w,type,box,next));
    }
}
