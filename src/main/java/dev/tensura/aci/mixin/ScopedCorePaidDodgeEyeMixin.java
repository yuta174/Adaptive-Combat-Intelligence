package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCorePaidDodge;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets=ScopedCorePaidDodge.EYE,remap=false)
abstract class ScopedCorePaidDodgeEyeMixin {
    @WrapOperation(method={"onToggleOn","onToggleOff"},require=2,at=@At(value="INVOKE",
         target="Ljava/util/Map;entrySet()Ljava/util/Set;"))
    private Set<?> aci$leaveHeldModifiersAlone(Map<?,?> map,Operation<Set<?>> stock,ManasSkillInstance i,LivingEntity a){
        return ScopedCorePaidDodge.suppress(i,a)?Set.of():stock.call(map);
    }
}
