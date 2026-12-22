package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedArcaneHolyHit;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedArcaneHolyHit.BALIN,remap=false)
abstract class ScopedBalinProminenceMixin implements ScopedArcaneHolyHit.Woven {
    @WrapOperation(method="onDamageEntity",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,
        target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private void aci$scopedNativeReset(LivingEntity target,int value,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity a,LivingEntity foe,DamageSource parent,Changeable<Float> amount){
        if(ScopedArcaneHolyHit.reset(target,value,i,a,parent))stock.call(target,value);
    }
    @WrapOperation(method="onDamageEntity",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$nativeHolyChild(LivingEntity target,DamageSource d,float amount,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity a,LivingEntity foe,DamageSource parent,Changeable<Float> originalAmount){
        return ScopedArcaneHolyHit.prominence(target,d,amount,i,a,parent,()->stock.call(target,d,amount));
    }
}
