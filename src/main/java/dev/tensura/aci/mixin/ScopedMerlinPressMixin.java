package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.merlin.MerlinCast;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMerlinPress;
import dev.tensura.aci.ScopedExterminateRay;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets=ScopedMerlinPress.P+"AbstractMerlinMagic",remap=false)
public abstract class ScopedMerlinPressMixin {
    @WrapOperation(method="begin",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/merlin/MerlinMagicHelper;pay(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;D)Z"))
    private boolean aci$nativePayment(LivingEntity a,ManasSkillInstance i,double cost,Operation<Boolean> stock){
        return ScopedExterminateRay.debit(a,i,cost,true,()->ScopedMerlinPress.pay(a,i,cost,()->stock.call(a,i,cost)));
    }
    @WrapOperation(method="castInstant",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/merlin/AbstractMerlinMagic;echo(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lcom/github/hvnbael/trnightmare/ability/magic/merlin/MerlinCast;)V"))
    private void aci$ownEcho(@Coerce Object spell,ManasSkillInstance i,MerlinCast c,Operation<Void> stock){
        ScopedMerlinPress.echo((Magic)spell,i,c,()->stock.call(spell,i,c));
    }
}
