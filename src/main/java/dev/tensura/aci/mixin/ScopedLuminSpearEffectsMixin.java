package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedLumin;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
public abstract class ScopedLuminSpearEffectsMixin {
    @WrapOperation(method="blast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private static boolean aci$nativeBurstDamage(LivingEntity t,DamageSource d,float amount,boolean mode,Operation<Boolean> stock){
        return ScopedLumin.burstDamage(t,d,amount,()->stock.call(t,d,amount,mode));
    }
    @WrapOperation(method="blast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ExplosionBlasts;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$nativeBurstPush(LivingEntity t,Vec3 center,double amount,Operation<Void> stock,
                ServerLevel w,LivingEntity a,Vec3 origin,double radius,float damage,DamageSource d,double impulse,Predicate<LivingEntity> filter){
        if(ScopedLumin.burstPush(t,d,amount))stock.call(t,center,amount);
    }
}
