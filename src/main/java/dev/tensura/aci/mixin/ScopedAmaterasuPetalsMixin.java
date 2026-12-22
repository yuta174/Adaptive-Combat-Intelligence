package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedAmaterasuPetals;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets=ScopedAmaterasuPetals.TYPE,remap=false)
public abstract class ScopedAmaterasuPetalsMixin implements ScopedAmaterasuPetals.Woven {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;",
        I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",E="Lnet/minecraft/world/entity/Entity;",
        D="Lnet/minecraft/world/damagesource/DamageSource;", S="Lnet/minecraft/world/item/ItemStack;";
    @WrapMethod(method="hundredPetalsRush")
    private void aci$nativeMode(LivingEntity a,ManasSkillInstance i,int m,Operation<Void> stock){
        ScopedAmaterasuPetals.body(a,i,m,()->stock.call(a,i,m));
    }
    @WrapOperation(method="hundredPetalsRush",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"))
    private boolean aci$nativeDualDebit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
        return ScopedAmaterasuPetals.pay(a,i,m,()->stock.call(a,i,m));
    }
    @WrapOperation(method="hundredPetalsRush",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getPlayerPOVHitResult(Lnet/minecraft/world/level/Level;"+E+"Lnet/minecraft/world/level/ClipContext$Fluid;D)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult aci$nativeFloorRay(Level w,Entity a,ClipContext.Fluid f,double range,Operation<BlockHitResult> stock){
        return ScopedAmaterasuPetals.trace(w,a,f,range,()->stock.call(w,a,f,range));
    }
    @WrapOperation(method="hundredPetalsRush",at=@At(value="INVOKE",target=L+"teleportTo(DDD)V",ordinal=0))
    private void aci$realNativeStep(LivingEntity a,double x,double y,double z,Operation<Void> stock){
        ScopedAmaterasuPetals.step(a,x,y,z,false,()->stock.call(a,x,y,z));
    }
    @WrapOperation(method="hundredPetalsRush",at=@At(value="INVOKE",target=L+"teleportTo(DDD)V",ordinal=1))
    private void aci$realNativeLanding(LivingEntity a,double x,double y,double z,Operation<Void> stock){
        ScopedAmaterasuPetals.step(a,x,y,z,true,()->stock.call(a,x,y,z));
    }
    @WrapOperation(method="hundredPetalsRush",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$roster(ServerLevel w,Class<T> c,AABB box,Predicate<? super T> p,Operation<List<T>> stock,LivingEntity actor){
        return ScopedAmaterasuPetals.roster(actor,w,c,box,()->stock.call(w,c,box,p));
    }
    @WrapOperation(method="hundredPetalsRush",at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"))
    private boolean aci$lateUltimateOriginal(LivingEntity t,DamageSource d,float n,Operation<Boolean> stock,LivingEntity actor){
        return ScopedAmaterasuPetals.hurt(actor,t,d,n,()->stock.call(t,d,n));
    }
    @WrapOperation(method="hundredPetalsRush",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/Item;hurtEnemy("+S+L+L+")Z"))
    private boolean aci$realBareHandPost(Item item,ItemStack stack,LivingEntity target,LivingEntity actor,Operation<Boolean> stock){
        return ScopedAmaterasuPetals.item(actor,target,stack,()->stock.call(item,stack,target,actor));
    }
    @WrapOperation(method="hundredPetalsRush",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/enchantment/EnchantmentHelper;doPostAttackEffectsWithItemSource(Lnet/minecraft/server/level/ServerLevel;"+E+D+S+")V"))
    private void aci$nativePostAttack(ServerLevel w,Entity t,DamageSource d,ItemStack stack,Operation<Void> stock){
        ScopedAmaterasuPetals.post(w,t,d,stack,()->stock.call(w,t,d,stack));
    }
    @WrapOperation(method="hundredPetalsRush",at=@At(value="INVOKE",target=L+"resetFallDistance()V"))
    private void aci$nativeFallReset(LivingEntity a,Operation<Void> stock){ScopedAmaterasuPetals.actorTail(a,false,()->stock.call(a));}
    @WrapOperation(method="hundredPetalsRush",at=@At(value="INVOKE",target=L+"unRide()V"))
    private void aci$nativeUnride(LivingEntity a,Operation<Void> stock){ScopedAmaterasuPetals.actorTail(a,true,()->stock.call(a));}
}
