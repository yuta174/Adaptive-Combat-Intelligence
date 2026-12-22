package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.XzsIceHail;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets="com.maxime.infernoskills.skill.IceHunterSkill",remap=false)
abstract class XzsIceHailSkillMixin implements XzsIceHail.ScopedSkill {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int k,int m,Operation<Void> o){
        if(XzsIceHail.enter(a,i,k,m))o.call(i,a,k,m);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$hold(ManasSkillInstance i,LivingEntity a,int d,int m,Operation<Boolean> o){
        return XzsIceHail.keepInput(a,m)&&o.call(i,a,d,m);
    }
    @WrapMethod(method="onRelease")
    private void aci$release(ManasSkillInstance i,LivingEntity a,int d,int k,int m,Operation<Void> o){
        if(XzsIceHail.keepInput(a,m))o.call(i,a,d,k,m);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lcom/maxime/infernoskills/skill/Mana;pay(Lnet/minecraft/world/entity/LivingEntity;D)Z"))
    private boolean aci$pay(LivingEntity a,double v,Operation<Boolean> o){return XzsIceHail.pay(a,v,()->o.call(a,v));}
}
