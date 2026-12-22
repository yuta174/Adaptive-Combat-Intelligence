package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeCleaves;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets={ScopedNativeCleaves.DARK_BASE,GrimoireBursts.TOMB+"AbstractGreatTombMagic"},remap=false)
abstract class ScopedNativeCleavesDebitMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativePayment(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> op){
        return ScopedNativeCleaves.debit(a,i,mode,()->op.call(a,i,mode));
    }
}
