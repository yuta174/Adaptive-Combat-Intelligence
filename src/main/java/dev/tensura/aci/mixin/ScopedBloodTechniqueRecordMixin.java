package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedBloodTechniques;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.blood.BloodTechnique",remap=false)
abstract class ScopedBloodTechniqueRecordMixin {
    @WrapOperation(method="addCharge",require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$nativeConvergenceRecord(Map<?,?> m,Object key,Object value,Operation<Object> stock,LivingEntity user,int max,int duration){
        return ScopedBloodTechniques.addCharge(m,key,value,user,max,duration,()->stock.call(m,key,value));
    }
    @WrapMethod(method="consumeCharges")
    private static int aci$ownedConvergenceReserve(LivingEntity user,Operation<Integer> stock){
        return ScopedBloodTechniques.nativeChargeConsume(user,()->stock.call(user));
    }

    @WrapOperation(method="startShell",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$shell(Map<?,?> map,Object key,Object value,Operation<Object> original,
                                    ServerLevel world,LivingEntity caster,DamageSource source,int seconds){
        return ScopedBloodTechniques.store(map,key,value,world,caster,source,ScopedBloodTechniques.SHELL,()->original.call(map,key,value));
    }
    @WrapOperation(method="startNova",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$nova(Map<?,?> map,Object key,Object value,Operation<Object> original,
                                   ServerLevel world,LivingEntity caster,DamageSource source,long seed){
        return ScopedBloodTechniques.store(map,key,value,world,caster,source,ScopedBloodTechniques.NOVA,()->original.call(map,key,value));
    }
    @WrapMethod(method="absorb")
    private static boolean aci$absorb(LivingEntity a,DamageSource src,float amount,Operation<Boolean> original){
        return ScopedBloodTechniques.absorb(a,src)&&original.call(a,src,amount);
    }
    @WrapMethod(method="release(Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodTechnique$Shell;)V")
    private static void aci$release(@Coerce Object shell,Operation<Void> original){
        ScopedBloodTechniques.resolve(shell,ScopedBloodTechniques.SHELL,()->original.call(shell));
    }
    @WrapMethod(method="detonate(Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodTechnique$Nova;)V")
    private static void aci$detonate(@Coerce Object nova,Operation<Void> original){
        ScopedBloodTechniques.resolve(nova,ScopedBloodTechniques.NOVA,()->original.call(nova));
    }
    @WrapOperation(method="release",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$query(ServerLevel w,Class<LivingEntity> cls,AABB area,Predicate<LivingEntity> pred,Operation<List<LivingEntity>> original){
        return ScopedBloodTechniques.filter(original.call(w,cls,area,pred));
    }
    @WrapOperation(method="detonate",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodTechnique;nearestEnemy(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$select(ServerLevel w,LivingEntity actor,Vec3 origin,double radius,Operation<LivingEntity> original){
        return ScopedBloodTechniques.target(actor,original.call(w,actor,origin,radius));
    }
    @WrapOperation(method={"release","detonate"},at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodTechnique;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=2)
    private static boolean aci$hit(LivingEntity t,DamageSource src,float value,Operation<Boolean> original){
        return ScopedBloodTechniques.damage(t,src,value)&&original.call(t,src,value);
    }
    @WrapOperation(method="release",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodTechnique;pushAway(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$push(LivingEntity t,Vec3 origin,double amount,Operation<Void> original){
        if(ScopedBloodTechniques.push(t))original.call(t,origin,amount);
    }
    @WrapOperation(method="detonate",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/blood/BloodTechnique;bleed(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private static void aci$bleed(LivingEntity first,LivingEntity second,int seconds,Operation<Void> original){
        if(ScopedBloodTechniques.other(first,second))original.call(first,second,seconds);
    }
}
