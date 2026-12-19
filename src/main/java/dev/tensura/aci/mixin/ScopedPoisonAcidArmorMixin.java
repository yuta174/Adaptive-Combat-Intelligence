package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmaresQueuedFields;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=NightmaresQueuedFields.STEEL,remap=false)
abstract class ScopedPoisonAcidArmorMixin{
    @WrapMethod(method="shredArmor")
    private static void aci$exactAcidLoop(LivingEntity target,int amount,Operation<Void> nativeLoop){
        NightmaresQueuedFields.nativeAcidArmor(target,amount,()->nativeLoop.call(target,amount));
    }
    @WrapOperation(method="shredArmor",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private static void aci$onlyOwnedWear(ItemStack item,int amount,LivingEntity target,EquipmentSlot slot,Operation<Void> wear){
        if(NightmaresQueuedFields.nativeAcidWear(item,target,amount,slot))wear.call(item,amount,target,slot);
    }
}
