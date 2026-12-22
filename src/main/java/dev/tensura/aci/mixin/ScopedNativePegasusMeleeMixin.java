package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeSummons;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.TensuraTamableEntity",remap=false)
abstract class ScopedNativePegasusMeleeMixin {
    @Unique private static final String HIT="doHurtTarget(Lnet/minecraft/world/entity/Entity;F)Z";

    @Inject(method=HIT,at=@At("HEAD"),cancellable=true,require=1)
    private void aci$primaryStockTarget(Entity target,float multiplier,CallbackInfoReturnable<Boolean> cb){
        Entity a=(Entity)(Object)this;
        if(aci$marked(a)&&(!(target instanceof LivingEntity t)||!ScopedNativeSummons.ownsBrainTarget(a)
                ||!ScopedNativeSummons.allowTarget(a,t)))cb.setReturnValue(false);
    }

    @WrapOperation(method=HIT,at=@At(value="INVOKE",target="Lnet/minecraft/world/item/Item;hurtEnemy(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)Z"),require=1)
    private boolean aci$nativeWeaponOnly(Item item,ItemStack stack,LivingEntity target,LivingEntity a,Operation<Boolean> stock){
        if(ScopedNativeSummons.markedUndead(a))
            return ScopedNativeSummons.nativeSwordHurt(a,target,item,stack,()->stock.call(item,stack,target,a));
        return aci$followThrough(a,target)&&stock.call(item,stack,target,a);
    }

    @WrapOperation(method=HIT,at=@At(value="INVOKE",target="Lnet/minecraft/world/item/enchantment/EnchantmentHelper;doPostAttackEffects(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;)V"),require=1)
    private void aci$nativeEnchantmentOnly(ServerLevel world,Entity target,DamageSource source,Operation<Void> stock){
        if(aci$followThrough((Entity)(Object)this,target))stock.call(world,target,source);
    }

    @WrapOperation(method=HIT,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/enchantment/TensuraEnchantmentHelper;doAdditionalAfterDamage(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/item/ItemStack;F)V"),require=1)
    private void aci$nativeAfterDamageOnly(ServerLevel world,Entity target,LivingEntity a,DamageSource source,ItemStack item,float amount,Operation<Void> stock){
        if(aci$followThrough(a,target))stock.call(world,target,a,source,item,amount);
    }

    @WrapOperation(method=HIT,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/enchantment/TensuraEnchantmentHelper;doAdditionalAfterAttack(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/item/ItemStack;F)V"),require=1)
    private void aci$nativeAfterAttackOnly(ServerLevel world,Entity target,LivingEntity a,DamageSource source,ItemStack item,float amount,Operation<Void> stock){
        // Native reaches this even after a declined initial hurt.
        if(aci$followThrough(a,target))stock.call(world,target,a,source,item,amount);
    }

    @Unique private static boolean aci$marked(Entity a){
        return ScopedNativeSummons.marked(a);
    }

    @Unique private static boolean aci$followThrough(Entity a,Entity t){
        return !aci$marked(a)||(t instanceof LivingEntity l&&ScopedNativeSummons.allowKnock(a,l));
    }
}
