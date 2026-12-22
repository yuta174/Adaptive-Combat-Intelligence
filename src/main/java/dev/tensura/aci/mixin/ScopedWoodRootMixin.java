package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedWoodFields;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo @Mixin(targets=ScopedWoodFields.ROOT,remap=false)
abstract class ScopedWoodRootMixin {
    @WrapOperation(method="launch",require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$add(List<?> list,Object value,Operation<Boolean> original,ServerLevel w,LivingEntity a,DamageSource d,Vec3 base,Vec3 direction,double len,int delay,float damage,double hitR,double knockup,int hitMax){
        return ScopedWoodFields.admit(list,value,w,a,d,base,false,()->original.call(list,value));
    }
    @WrapMethod(method="erupt")
    private static void aci$erupt(@Coerce Object record,Vec3 where,int index,Operation<Void> original){
        ScopedWoodFields.impact(record,()->original.call(record,where,index));
    }
    @WrapOperation(method="erupt",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$query(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> original){
        return original.call(w,type,box,ScopedWoodFields.filter(w,box,p));
    }
    @WrapOperation(method="erupt",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/wood/WoodMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$damage(LivingEntity t,DamageSource d,float amount,Operation<Boolean> original){
        return ScopedWoodFields.damage(t,d,amount,()->original.call(t,d,amount));
    }
    @WrapOperation(method="erupt",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/wood/WoodMagic;knockUp(Lnet/minecraft/world/entity/LivingEntity;D)V"))
    private static void aci$knock(LivingEntity t,double amount,Operation<Void> original){
        if(ScopedWoodFields.knock(t,amount))original.call(t,amount);
    }
}
