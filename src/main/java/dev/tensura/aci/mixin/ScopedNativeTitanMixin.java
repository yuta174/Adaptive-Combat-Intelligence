package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeGrowth;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.intrinsic.TitanificationSkill;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=TitanificationSkill.class,remap=false)
abstract class ScopedNativeTitanMixin {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(ScopedNativeGrowth.beforePress(a,i,key,mode))original.call(i,a,key,mode);
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
    private void aci$write(AttributeInstance attr,AttributeModifier modifier,Operation<Void> original,ManasSkillInstance i,LivingEntity a,double size){
        ScopedNativeGrowth.write(a,attr,modifier,()->original.call(attr,modifier));
    }
    @WrapMethod(method="isDamageResisted")
    private boolean aci$targetOnly(LivingEntity a,DamageSource d,Operation<Boolean> original){
        return ScopedNativeGrowth.nativeDefense(a,d)&&original.call(a,d);
    }
}
