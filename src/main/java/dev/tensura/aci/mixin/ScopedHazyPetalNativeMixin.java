package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeBladeDashes;
import dev.tensura.aci.ScopedHazyPetals;
import io.github.manasmods.manascore.network.api.util.Changeable;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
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

@Mixin(targets={ScopedHazyPetals.PREFIX+"FivePetalsThrustArt",ScopedHazyPetals.PREFIX+"EightPetalsFlashArt"},remap=false)
abstract class ScopedHazyPetalNativeMixin implements ScopedHazyPetals.Woven {
    @Unique private static final String ENCH="(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/item/ItemStack;F)V";
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$blossom(Level w,Entity entity,Operation<Boolean> call){
        return ScopedHazyPetals.insert(w,entity,()->call.call(w,entity));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/misc/HazyBlossomEntity;setSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;)V"))
    private void aci$refreshProjection(io.github.manasmods.tensura.entity.magic.misc.HazyBlossomEntity blossom,ManasSkillInstance i,Operation<Void> call){
        ScopedHazyPetals.refreshProjectedSkill(blossom,i,()->call.call(blossom,i));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
    private boolean aci$commitCost(LivingEntity a,double ap,double mp,Operation<Boolean> call){
        return ScopedHazyPetals.pay(a,ap,mp,()->call.call(a,ap,mp));
    }
    @WrapOperation(method="onTakenDamage",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$flowerVictim(Level w,Class<T> kind,AABB b,Predicate<? super T> test,Operation<List<T>> call,
                ManasSkillInstance i,LivingEntity a,DamageSource source,Changeable<Float> damage){
        return call.call(w,kind,b,(Predicate<T>)(t->ScopedHazyPetals.shield(t,a,i,source)&&test.test(t)));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$dashVictim(Level w,Class<T> kind,AABB b,Predicate<? super T> test,Operation<List<T>> call){
        return ScopedNativeBladeDashes.<T>pick(w,test,p->call.call(w,kind,b,p));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$hit(LivingEntity t,DamageSource d,float amount,Operation<Boolean> call){
        return ScopedNativeBladeDashes.hurt(t,d,amount,()->call.call(t,d,amount));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/Item;hurtEnemy(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean aci$wear(Item blade,ItemStack stack,LivingEntity target,LivingEntity actor,Operation<Boolean> call){
        return ScopedNativeBladeDashes.wear(target,actor,stack)&&call.call(blade,stack,target,actor);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/enchantment/EnchantmentHelper;doPostAttackEffectsWithItemSource(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/item/ItemStack;)V"))
    private void aci$enchant(ServerLevel w,Entity t,DamageSource d,ItemStack blade,Operation<Void> call){
        if(ScopedNativeBladeDashes.after(t,null,d,blade))call.call(w,t,d,blade);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/enchantment/TensuraEnchantmentHelper;doAdditionalAfterDamage"+ENCH))
    private void aci$nativeAfterDamage(ServerLevel w,Entity t,LivingEntity a,DamageSource d,ItemStack blade,float amount,Operation<Void> call){
        if(ScopedNativeBladeDashes.after(t,a,d,blade))call.call(w,t,a,d,blade,amount);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/enchantment/TensuraEnchantmentHelper;doAdditionalAfterAttack"+ENCH))
    private void aci$nativeAfterAttack(ServerLevel w,Entity t,LivingEntity a,DamageSource d,ItemStack blade,float amount,Operation<Void> call){
        if(ScopedNativeBladeDashes.after(t,a,d,blade))call.call(w,t,a,d,blade,amount);
    }
    @WrapOperation(method="onRelease",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I",opcode=Opcodes.PUTFIELD))
    private void aci$iframes(LivingEntity t,int ticks,Operation<Void> call){
        if(ScopedNativeBladeDashes.iframes(t,ticks))call.call(t,ticks);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;resetFallDistance()V"))
    private void aci$fallDistance(LivingEntity a,Operation<Void> call){
        if(ScopedNativeBladeDashes.movement(a))call.call(a);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;unRide()V"))
    private void aci$vehicle(LivingEntity a,Operation<Void> call){
        if(ScopedNativeBladeDashes.movement(a))call.call(a);
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
    private void aci$landing(LivingEntity a,double x,double y,double z,Operation<Void> call){
        ScopedNativeBladeDashes.move(a,new Vec3(x,y,z),()->call.call(a,x,y,z));
    }
}
