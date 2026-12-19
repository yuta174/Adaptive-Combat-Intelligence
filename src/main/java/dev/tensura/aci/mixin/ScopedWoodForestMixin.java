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
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
@Pseudo @Mixin(targets=ScopedWoodFields.FOREST,remap=false)
abstract class ScopedWoodForestMixin {
    @WrapOperation(method="cast",require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private boolean aci$add(List<?> list,Object value,Operation<Boolean> original,ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode){
        if(!(value instanceof ScopedWoodFields.Carrier c)||!(value instanceof ScopedWoodFields.Center p))return ScopedWoodFields.noCarrier(a,()->original.call(list,value));
        return ScopedWoodFields.admit(list,value,w,a,c.aci$source(),p.aci$center(),true,()->original.call(list,value));
    }
    @WrapMethod(method="pulse")
    private static void aci$pulse(@Coerce Object record,@Coerce Object cfg,Operation<Void> original){
        ScopedWoodFields.impact(record,()->original.call(record,cfg));
    }
    @WrapOperation(method="pulse",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$query(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> original){
        return original.call(w,type,box,ScopedWoodFields.filter(w,box,p));
    }
    @WrapOperation(method="pulse",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/wood/WoodMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$damage(LivingEntity t,DamageSource d,float amount,Operation<Boolean> original){
        return ScopedWoodFields.damage(t,d,amount,()->original.call(t,d,amount));
    }
    @WrapOperation(method="pulse",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$slow(LivingEntity t,MobEffectInstance effect,Entity a,Operation<Boolean> original){
        return ScopedWoodFields.slow(t,effect,a)&&original.call(t,effect,a);
    }
}
