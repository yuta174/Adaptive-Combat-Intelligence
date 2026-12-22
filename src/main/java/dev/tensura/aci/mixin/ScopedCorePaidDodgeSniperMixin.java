package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCorePaidDodge;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets=ScopedCorePaidDodge.SNIPER,remap=false)
abstract class ScopedCorePaidDodgeSniperMixin {
    @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",
         target="Lio/github/manasmods/tensura/util/AttributeHelper;addPresenceSense(Lnet/minecraft/world/entity/LivingEntity;D)V"))
    private void aci$noSense(LivingEntity a,double amount,Operation<Void> stock,ManasSkillInstance i,LivingEntity owner){
        if(!ScopedCorePaidDodge.suppress(i,a))stock.call(a,amount);
    }
    @WrapOperation(method="onToggleOff",require=1,at=@At(value="INVOKE",
         target="Lio/github/manasmods/tensura/util/AttributeHelper;removePresenceSense(Lnet/minecraft/world/entity/LivingEntity;D)V"))
    private void aci$noSenseRemoval(LivingEntity a,double amount,Operation<Void> stock,ManasSkillInstance i,LivingEntity owner){
        if(!ScopedCorePaidDodge.suppress(i,a))stock.call(a,amount);
    }
    @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",
         target="Lio/github/manasmods/tensura/util/AttributeHelper;multiplyElementalBoost(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;D)V"))
    private void aci$noSpaceBonus(LivingEntity a,Holder<Attribute> attr,double amount,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity owner){
        if(!ScopedCorePaidDodge.suppress(i,a))stock.call(a,attr,amount);
    }
    @WrapOperation(method="onToggleOff",require=1,at=@At(value="INVOKE",
         target="Lio/github/manasmods/tensura/util/AttributeHelper;removeElementalMultiplier(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;D)V"))
    private void aci$keepForeignSpace(LivingEntity a,Holder<Attribute> attr,double amount,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity owner){
        if(!ScopedCorePaidDodge.suppress(i,a))stock.call(a,attr,amount);
    }
}
