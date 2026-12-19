package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedChargeLances;
import io.github.manasmods.tensura.entity.projectile.magic.IceLanceProjectile;
import io.github.manasmods.tensura.entity.projectile.magic.WaterBallProjectile;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=IceLanceProjectile.class,remap=false)
abstract class ScopedChargeLancesBodyMixin extends WaterBallProjectile implements ScopedChargeLances.BodyHook {
    ScopedChargeLancesBodyMixin(EntityType<? extends Projectile> type,Level w){super(type,w);}
    @Override public boolean shouldBeSaved(){return !ScopedChargeLances.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag n){return !ScopedChargeLances.marked(this)&&super.saveAsPassenger(n);}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$checkDormantOrPaid(CallbackInfo ci){if(!ScopedChargeLances.keep((IceLanceProjectile)(Object)this))ci.cancel();}
    @Inject(method="onHitBlock",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$noIcePlacementOrForeignExtinguish(BlockHitResult b,CallbackInfo ci){
        if(ScopedChargeLances.marked(this)){discard();ci.cancel();}
    }
    @WrapOperation(method="dealDamage",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean aci$keepForeignFrostAndChill(LivingEntity t,Holder<MobEffect> e,Operation<Boolean> stock){
        return ScopedChargeLances.effectRemoval((IceLanceProjectile)(Object)this,t,e,()->stock.call(t,e));
    }
}
