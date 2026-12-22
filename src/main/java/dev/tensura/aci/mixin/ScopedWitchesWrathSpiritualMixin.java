package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedWitchesWrath;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.tensura.damage.TensuraDamageHelper;
import io.github.manasmods.tensura.storage.ep.IExistence;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=TensuraDamageHelper.class,remap=false)
abstract class ScopedWitchesWrathSpiritualMixin {
    private static final String DEEP="directSpiritualHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FF)Z";
    @WrapMethod(method=DEEP)
    private static boolean aci$oneExactNativeSpiritualBody(LivingEntity t,Entity a,DamageSource raw,float amount,float roll,
            Operation<Boolean> stock){
        return ScopedWitchesWrath.deepSpiritual(t,a,raw,amount,()->stock.call(t,a,raw,amount,roll));
    }
    @WrapOperation(method=DEEP,require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/storage/ep/IExistence;setSpiritualHealth(D)V"))
    private static void aci$lateNonlethalNativeSpiritualWrite(IExistence existence,double remaining,Operation<Void> stock,
            @Local(index=8) DamageSource actual,
            @Local(index=11) Changeable<?> finalSource,
            @Local(index=10) Changeable<?> finalAmount){
        ScopedWitchesWrath.nativeSpiritWrite(existence,remaining,actual,finalSource,finalAmount,()->stock.call(existence,remaining));
    }
    @WrapOperation(method=DEEP,require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/damagesource/CombatTracker;recordDamage(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private static void aci$neverEnterLethalTail(net.minecraft.world.damagesource.CombatTracker tracker,DamageSource source,float damage,
            Operation<Void> stock){
        ScopedWitchesWrath.beforeSpiritualLethal();stock.call(tracker,source,damage);
    }
}
