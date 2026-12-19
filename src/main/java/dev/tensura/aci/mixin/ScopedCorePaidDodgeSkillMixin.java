package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCorePaidDodge;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets={ScopedCorePaidDodge.EYE,ScopedCorePaidDodge.SNIPER},remap=false)
abstract class ScopedCorePaidDodgeSkillMixin implements ScopedCorePaidDodge.Woven {
    @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
    private void aci$onlyNativeDodgeAttrs(AttributeInstance stat,AttributeModifier m,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
        ScopedCorePaidDodge.add(stat,m,i,a,()->stock.call(stat,m));
    }
    @WrapOperation(method="onToggleOff",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
    private boolean aci$onlyOwnRemoval(AttributeInstance stat,ResourceLocation id,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
        return ScopedCorePaidDodge.remove(stat,id,i,a,()->stock.call(stat,id));
    }
    @WrapMethod(method="onTick")
    private void aci$authenticPoll(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        ScopedCorePaidDodge.nativePoll(i,a,()->stock.call(i,a));
    }
    @WrapOperation(method="onTick",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IF)Z"))
    private boolean aci$oneRealDodgeBill(LivingEntity a,ManasSkillInstance i,int mode,float factor,Operation<Boolean> stock){
        return ScopedCorePaidDodge.debit(a,i,mode,factor,()->stock.call(a,i,mode,factor));
    }
}
