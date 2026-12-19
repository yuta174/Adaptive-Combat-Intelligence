package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedBattlewill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=ScopedBattlewill.PKG+"RoaringLionPunchArt",remap=false)
public abstract class ScopedBattlewillLionMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$entered(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo ci){
        if(!ScopedBattlewill.enter(a,i,key,mode,ScopedBattlewill.LION))ci.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$original(LivingEntity a,double reach,boolean through,Operation<LivingEntity> stock){
        return ScopedBattlewill.aimed(a,reach,through,()->stock.call(a,reach,through));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$nativeCost(LivingEntity a,double aura,double mp,Operation<Boolean> stock,
                                 ManasSkillInstance chosen,LivingEntity actor,int key,int mode){
        return ScopedBattlewill.debit(a,chosen,mode,aura,mp,()->stock.call(a,aura,mp));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$hit(LivingEntity t,DamageSource d,float hit,Operation<Boolean> stock,
                                ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ScopedBattlewill.hit(a,t,d,hit,()->stock.call(t,d,hit));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/ability/SkillHelper;knockBack(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private void aci$push(LivingEntity a,LivingEntity t,float force,Operation<Void> stock){
        if(ScopedBattlewill.knock(a,t,force))stock.call(a,t,force);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$mastery(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        if(ScopedBattlewill.mastery(a,i))stock.call(i,a);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/item/enchantment/EnchantmentHelper;doPostAttackEffectsWithItemSource(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/item/ItemStack;)V"))
    private void aci$unchangedItem(ServerLevel w,Entity victim,DamageSource damage,ItemStack item,Operation<Void> stock,
                          ManasSkillInstance i,LivingEntity actor,int key,int mode){
        if(ScopedBattlewill.itemHook(actor,victim,item,damage))stock.call(w,victim,damage,item);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/enchantment/TensuraEnchantmentHelper;doAdditionalAfterDamage(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/item/ItemStack;F)V"))
    private void aci$afterDamage(ServerLevel w,Entity victim,LivingEntity a,DamageSource d,ItemStack item,float hit,Operation<Void> stock){
        if(ScopedBattlewill.itemHook(a,victim,item,d))stock.call(w,victim,a,d,item,hit);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/enchantment/TensuraEnchantmentHelper;doAdditionalAfterAttack(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/item/ItemStack;F)V"))
    private void aci$afterAttack(ServerLevel w,Entity victim,LivingEntity a,DamageSource d,ItemStack item,float hit,Operation<Void> stock){
        if(ScopedBattlewill.itemHook(a,victim,item,d))stock.call(w,victim,a,d,item,hit);
    }
}
