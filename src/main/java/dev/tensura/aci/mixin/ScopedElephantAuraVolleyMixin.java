package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeAuraVolleys;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(targets=ScopedNativeAuraVolleys.ELP,remap=false)
abstract class ScopedElephantAuraVolleyMixin implements ScopedNativeAuraVolleys.ElephantHook {
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$paySingleNativePulse(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedNativeAuraVolleys.debit(a,i,mode,1F,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="spawnAuraBullets",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$nativeOverheadRoster(Level w,Entity body,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,Vec3 point,int mode){
        return ScopedNativeAuraVolleys.place(w,body,i,a,point,8,mode,()->stock.call(w,body));
    }
}
