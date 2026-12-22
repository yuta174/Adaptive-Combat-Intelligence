package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.world.entity.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets=GrimoireBursts.VOID+"GravitonCrushMagic",remap=false)
public abstract class ScopedVoidMagicCrushStatusMixin {
    @WrapOperation(method="crush",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$nativeHeavyGravity(LivingEntity t,MobEffectInstance e,Entity a,Operation<Boolean> stock){
        return GrimoireBursts.voidCrushStatus(t,e,a)&&stock.call(t,e,a);
    }
    @WrapOperation(method="crush",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private static void aci$originalMotion(LivingEntity t,Vec3 v,Operation<Void> stock){
        if(GrimoireBursts.voidCrushFollow(t))stock.call(t,v);
    }
    @WrapOperation(method="crush",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD))
    private static void aci$originalMark(LivingEntity t,boolean yes,Operation<Void> stock){
        if(GrimoireBursts.voidCrushFollow(t))stock.call(t,yes);
    }
}
