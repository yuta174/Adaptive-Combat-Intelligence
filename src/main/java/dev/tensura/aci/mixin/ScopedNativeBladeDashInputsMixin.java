package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeBladeDashes;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets={ScopedNativeBladeDashes.PACKAGE+"MartialMasterSkill",ScopedNativeBladeDashes.PACKAGE+"ShadowStrikerSkill"},remap=false)
abstract class ScopedNativeBladeDashInputsMixin implements ScopedNativeBladeDashes.Hook {
    @Unique private static final String ENCH="(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/item/ItemStack;F)V";
    @WrapMethod(method="onPressed")
    private void aci$entry(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> call){
        if(ScopedNativeBladeDashes.entry(a,i,key,mode))call.call(i,a,key,mode);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> call){
        return ScopedNativeBladeDashes.debit(a,i,mode,()->call.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$hit(LivingEntity t,DamageSource d,float amount,Operation<Boolean> call){
        return ScopedNativeBladeDashes.hurt(t,d,amount,()->call.call(t,d,amount));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/Item;hurtEnemy(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean aci$wear(Item blade,ItemStack stack,LivingEntity target,LivingEntity actor,Operation<Boolean> call){
        return ScopedNativeBladeDashes.wear(target,actor,stack)&&call.call(blade,stack,target,actor);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/enchantment/EnchantmentHelper;doPostAttackEffectsWithItemSource(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/item/ItemStack;)V"))
    private void aci$enchant(ServerLevel w,Entity t,DamageSource d,ItemStack blade,Operation<Void> call){
        if(ScopedNativeBladeDashes.after(t,null,d,blade))call.call(w,t,d,blade);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/enchantment/TensuraEnchantmentHelper;doAdditionalAfterDamage"+ENCH))
    private void aci$nativeAfterDamage(ServerLevel w,Entity t,LivingEntity a,DamageSource d,ItemStack blade,float amount,Operation<Void> call){
        if(ScopedNativeBladeDashes.after(t,a,d,blade))call.call(w,t,a,d,blade,amount);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/enchantment/TensuraEnchantmentHelper;doAdditionalAfterAttack"+ENCH))
    private void aci$nativeAfterAttack(ServerLevel w,Entity t,LivingEntity a,DamageSource d,ItemStack blade,float amount,Operation<Void> call){
        if(ScopedNativeBladeDashes.after(t,a,d,blade))call.call(w,t,a,d,blade,amount);
    }
    @WrapOperation(method="onPressed",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I",opcode=Opcodes.PUTFIELD))
    private void aci$iframes(LivingEntity t,int ticks,Operation<Void> call){
        if(ScopedNativeBladeDashes.iframes(t,ticks))call.call(t,ticks);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;resetFallDistance()V"))
    private void aci$fallDistance(LivingEntity a,Operation<Void> call){
        if(ScopedNativeBladeDashes.movement(a))call.call(a);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;unRide()V"))
    private void aci$vehicle(LivingEntity a,Operation<Void> call){
        if(ScopedNativeBladeDashes.movement(a))call.call(a);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
    private void aci$landing(LivingEntity a,double x,double y,double z,Operation<Void> call){
        ScopedNativeBladeDashes.move(a,new Vec3(x,y,z),()->call.call(a,x,y,z));
    }
}
