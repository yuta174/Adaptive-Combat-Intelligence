package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedLumin;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets=ScopedLumin.LUMIN,remap=false)
public abstract class ScopedLuminSpearBlastMixin {
    @WrapMethod(method="spearBurst")
    private static void aci$nativeSpearBurst(ServerLevel w,LivingEntity a,DamageSource d,Vec3 center,LivingEntity excluded,
                           float amount,double radius,double impulse,long seed,Operation<Void> stock){
        ScopedLumin.spearBurst(w,a,d,center,excluded,amount,radius,impulse,
            ()->stock.call(w,a,d,center,excluded,amount,radius,impulse,seed));
    }
    @WrapOperation(method="spearBurst",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;blast(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DFLnet/minecraft/world/damagesource/DamageSource;DLjava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$originalBurstVictim(ServerLevel w,LivingEntity a,Vec3 center,double radius,
                           float damage,DamageSource d,double impulse,Predicate<LivingEntity> predicate,Operation<List<LivingEntity>> stock){
        return stock.call(w,a,center,radius,damage,d,impulse,ScopedLumin.spearPredicate(a,d,predicate));
    }
}
