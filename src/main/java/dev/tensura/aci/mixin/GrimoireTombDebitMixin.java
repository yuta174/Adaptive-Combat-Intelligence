package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets=GrimoireBursts.TOMB+"AbstractGreatTombMagic",remap=false)
public abstract class GrimoireTombDebitMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$realTombPayment(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> paid){
        return GrimoireBursts.debit(a,i,m,()->paid.call(a,i,m));
    }
}
