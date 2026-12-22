package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedBreakerMitigation;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedBreakerMitigation.ABADDON,remap=false)
abstract class ScopedBreakerMitigationRealityMixin {
    @WrapOperation(method="onDamageEntity",require=1,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/AbaddonSkill;isRealityBreakerActive(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;)Z"))
    private boolean aci$noBorrowedRealityOffense(ManasSkillInstance i,Operation<Boolean> stock){
        return ScopedBreakerMitigation.outgoingFlag(i,stock.call(i));
    }
}
