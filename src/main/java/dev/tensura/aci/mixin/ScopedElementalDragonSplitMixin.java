package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedShadowDragonCrash;
import dev.tensura.aci.ScopedShadowSacredGrief;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="io.github.manasmods.tensura.damage.TensuraDamageHelper",remap=false)
public abstract class ScopedElementalDragonSplitMixin {
    @WrapOperation(method="hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z",
        require=3,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$boundFireDamage(Entity target,DamageSource d,float amount,Operation<Boolean> stock){
        return GrimoireBursts.firePairWrite(target,d)&&dev.tensura.aci.ScopedLuminSword.splitWrite(target,d)&&ScopedShadowDragonCrash.damageWrite(target,d)&&ScopedShadowSacredGrief.damageWrite(target,d)&&stock.call(target,d,amount);
    }
}
