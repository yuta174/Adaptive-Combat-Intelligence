package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.XzsHeatBlade;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=XzsHeatBlade.TYPE,remap=false)
abstract class XzsHeatBladeSkillMixin implements XzsHeatBlade.SkillHook {
    @WrapMethod(method="onPressed")
    private void aci$input(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> op){
        if(XzsHeatBlade.enter(a,i,key,mode))op.call(i,a,key,mode);
    }
    @WrapOperation(method="onPressed",require=3,at=@At(value="INVOKE",target="Lcom/maxime/infernoskills/skill/Mana;pay(Lnet/minecraft/world/entity/LivingEntity;D)Z"))
    private boolean aci$nativePayment(LivingEntity a,double amount,Operation<Boolean> op){
        return XzsHeatBlade.payment(a,amount,()->op.call(a,amount));
    }
}
