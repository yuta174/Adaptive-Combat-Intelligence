package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmareDefenseStances;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={NightmareDefenseStances.HEARING_SKILL,NightmareDefenseStances.SCALES_SKILL},remap=false)
abstract class ScopedNightmareDefenseSkillMixin implements NightmareDefenseStances.Hook {
    @WrapMethod(method="tickEveryTick")
    private void aci$ownNativeUpkeep(ManasSkillInstance i,LivingEntity a,Operation<Void> original){
        NightmareDefenseStances.tickUpkeep(a,i,()->original.call(i,a));
    }
    @WrapOperation(method="tickEveryTick",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$billNativeUpkeep(LivingEntity a,double aura,double magicules,Operation<Boolean> original){
        return NightmareDefenseStances.bill(a,aura,magicules,()->original.call(a,aura,magicules));
    }
}
