package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.XzsSovereignRays;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.maxime.infernoskills.skill.FlameSovereignSkill",remap=false)
abstract class XzsSovereignRaysSkillMixin implements XzsSovereignRays.ScopedSkill {
 @WrapMethod(method="onPressed")
 private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
    if(XzsSovereignRays.enter(i,a,key,mode))original.call(i,a,key,mode);
 }
 @WrapMethod(method="onHeld")
 private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> original){
    return XzsSovereignRays.hold(a,mode)&&original.call(i,a,tick,mode);
 }
 @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lcom/maxime/infernoskills/skill/Mana;pay(Lnet/minecraft/world/entity/LivingEntity;D)Z"))
 private boolean aci$pay(LivingEntity a,double amount,Operation<Boolean> original){
    return XzsSovereignRays.payment(a,amount,()->original.call(a,amount));
 }
}
