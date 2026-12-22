package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedGravitySmash;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets=ScopedGravitySmash.DOM,remap=false)
abstract class ScopedGravitySmashDominationMixin {
    @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",
      target="Lio/github/manasmods/tensura/util/AttributeHelper;applyDominationDegradation(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;D)V"))
    private void aci$noForeignOrScopedDegrade(LivingEntity actor,Holder<Attribute> a,double ep,Operation<Void> stock,
             ManasSkillInstance i,LivingEntity user){
        if(ScopedGravitySmash.nativeDegradation(actor,i))stock.call(actor,a,ep);
    }
}
