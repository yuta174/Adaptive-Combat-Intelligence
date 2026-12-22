package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSlayerHazards;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.effect.SlayerBurnEffect",remap=false)
abstract class ScopedSlayerHazardBurnMixin{
    @Shadow @Final private boolean radiation;
    @WrapOperation(method="applyEffectTick",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"),require=1)
    private void aci$boundNativeIFrames(LivingEntity t,int ticks,Operation<Void> stock){if(ScopedSlayerHazards.burnTick(t,radiation))stock.call(t,ticks);}
    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=1)
    private boolean aci$boundNativeTickHit(LivingEntity t,DamageSource d,float damage,Operation<Boolean> stock){
        return ScopedSlayerHazards.burnTick(t,radiation)&&stock.call(t,d,damage);
    }
}
