package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedPoisonSweeps;
import java.util.Iterator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets=ScopedPoisonSweeps.POISON,remap=false)
public abstract class ScopedPoisonQueueEffectsMixin {
    private static final String ROOT="Lcom/github/hvnbael/trnightmare/ability/magic/water/poison/PoisonMagic;";
    private static final String STEEL="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic;";
    @WrapOperation(method="startRoar",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$roar(List<Object> list,Object entry,Operation<Boolean> call,ServerLevel w,LivingEntity caster,DamageSource source,float damage){
        return ScopedPoisonSweeps.admit(entry,w,caster,source,damage,false,()->call.call(list,entry));
    }
    @WrapOperation(method="startWing",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$wing(List<Object> list,Object entry,Operation<Boolean> call,ServerLevel w,LivingEntity caster,DamageSource source,float damage){
        return ScopedPoisonSweeps.admit(entry,w,caster,source,damage,true,()->call.call(list,entry));
    }
    @WrapOperation(method={"tickRoars","tickWings"},at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=0))
    private static Object aci$record(Iterator<?> iter,Operation<Object> call,@Share("aci$poison") LocalRef<ScopedPoisonSweeps.Lease> current){
        Object r=call.call(iter);current.set(((ScopedPoisonSweeps.Carrier)r).aci$poisonLease());return r;
    }
    @WrapOperation(method={"tickRoars","tickWings"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;isAlive()Z"))
    private static boolean aci$alive(LivingEntity caster,Operation<Boolean> call,@Share("aci$poison") LocalRef<ScopedPoisonSweeps.Lease> current){
        return current.get()==null?call.call(caster):current.get().alive();
    }
    @WrapOperation(method={"tickRoars","tickWings"},at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$select(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> predicate,
                Operation<List<T>> call,@Share("aci$poison") LocalRef<ScopedPoisonSweeps.Lease> current){
        var f=current.get();if(f==null)return call.call(w,type,box,predicate);
        return call.call(w,type,box,predicate).stream().filter(t->t==f.target()&&f.allows(f.target())).toList();
    }
    @WrapOperation(method={"tickRoars","tickWings"},at=@At(value="INVOKE",target=ROOT+"hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$hit(LivingEntity target,DamageSource source,float damage,Operation<Boolean> call,
                  @Share("aci$poison") LocalRef<ScopedPoisonSweeps.Lease> current){
        return ScopedPoisonSweeps.hit(current.get(),target,source,damage,()->call.call(target,source,damage));
    }
    @WrapOperation(method={"tickRoars","tickWings"},at=@At(value="INVOKE",target=ROOT+"poison(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V"))
    private static void aci$poison(LivingEntity target,LivingEntity caster,Operation<Void> call,
                  @Share("aci$poison") LocalRef<ScopedPoisonSweeps.Lease> current){
        ScopedPoisonSweeps.toxin(current.get(),target,caster,false,()->call.call(target,caster));
    }
    @WrapOperation(method="tickRoars",at=@At(value="INVOKE",target=ROOT+"corrode(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V"))
    private static void aci$corrode(LivingEntity target,LivingEntity caster,Operation<Void> call,
                  @Share("aci$poison") LocalRef<ScopedPoisonSweeps.Lease> current){
        ScopedPoisonSweeps.toxin(current.get(),target,caster,true,()->call.call(target,caster));
    }
    @WrapOperation(method={"corrode","poison"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$corrosionEffect(LivingEntity target,MobEffectInstance effect,Entity caster,Operation<Boolean> call){
        return ScopedPoisonSweeps.nativeToxin(target,effect,caster,()->call.call(target,effect,caster));
    }
    @WrapOperation(method="tickRoars",at=@At(value="INVOKE",target=STEEL+"shredArmor(Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private static void aci$armour(LivingEntity target,int amount,Operation<Void> call,
                  @Share("aci$poison") LocalRef<ScopedPoisonSweeps.Lease> current){
        if(current.get()==null||amount==3&&current.get().allows(target))call.call(target,amount);
    }
    @WrapOperation(method={"tickRoars","tickWings"},at=@At(value="INVOKE",target=STEEL+"pushAlong(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$push(LivingEntity target,Vec3 dir,double amount,Operation<Void> call,
                  @Share("aci$poison") LocalRef<ScopedPoisonSweeps.Lease> current){
        if(ScopedPoisonSweeps.push(current.get(),target,amount))call.call(target,dir,amount);
    }
}
