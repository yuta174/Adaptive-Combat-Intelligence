package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmarePoisonMagicConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedPoisonSweeps;
import dev.tensura.aci.ScopedPoisonSweeps.Lease;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets=ScopedPoisonSweeps.POISON,remap=false)
public abstract class ScopedPoisonFangEffectsMixin {
    private static final String P="Lcom/github/hvnbael/trnightmare/ability/magic/water/poison/PoisonMagic;";
    private static final String KIT="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;";
    private static final String STRIKER="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit$Striker;";
    private static final String STEEL="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic;";
    private static final String ENT="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String DS="Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String QUERY="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";

    @WrapOperation(method="startFang",require=2,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$fang(List<Object> q,Object record,Operation<Boolean> call,ServerLevel w,LivingEntity a,
                                   DamageSource source,float damage){
        return ScopedPoisonSweeps.admitFollow(record,w,a,source,null,damage,()->call.call(q,record));
    }
    @WrapOperation(method="startStorm",at=@At(value="INVOKE",target="Ljava/util/List;removeIf(Ljava/util/function/Predicate;)Z"))
    private static boolean aci$noOverwrite(List<Object> q,Predicate<Object> filter,Operation<Boolean> call,
                                          ServerLevel w,DragonSlayerKit.Striker striker,DamageSource source){
        return ScopedPoisonSweeps.stormReplace(striker.caster(),()->call.call(q,filter));
    }
    @WrapOperation(method="startStorm",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$storm(List<Object> q,Object record,Operation<Boolean> call,ServerLevel w,
                                    DragonSlayerKit.Striker striker,DamageSource source){
        return ScopedPoisonSweeps.admitFollow(record,w,striker.caster(),source,striker,0,()->call.call(q,record));
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=0))
    private static Object aci$rememberStorm(Iterator<?> it,Operation<Object> call,@Share("aci$storm") LocalRef<Lease> scope){
        Object record=call.call(it);scope.set(ScopedPoisonSweeps.carried(record));return record;
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",target=ENT+"isAlive()Z",ordinal=0))
    private static boolean aci$stormLive(LivingEntity a,Operation<Boolean> call,@Share("aci$storm") LocalRef<Lease> scope){
        return (scope.get()==null||scope.get().alive())&&call.call(a);
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$stormTarget(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> pred,
                         Operation<List<T>> call,@Share("aci$storm") LocalRef<Lease> scope){
        return aci$select(w,type,box,pred,call,scope.get());
    }
    @WrapOperation(method="swipe",at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$fangTarget(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> pred,
                    Operation<List<T>> call,@Coerce Object record,NightmarePoisonMagicConfig.PoisonDragonTwinFang cfg){
        return aci$select(w,type,box,pred,call,ScopedPoisonSweeps.carried(record));
    }
    @Unique private static <T extends Entity> List<T> aci$select(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> pred,
                         Operation<List<T>> call,Lease f){
        if(f==null)return call.call(w,type,box,pred);
        return call.call(w,type,box,pred).stream().filter(t->t==f.target()&&f.allows(f.target())).toList();
    }
    @WrapOperation(method="swipe",at=@At(value="INVOKE",target=P+"hurt("+ENT+DS+"F)Z"))
    private static boolean aci$fangDamage(LivingEntity t,DamageSource d,float amount,Operation<Boolean> call,
                                         @Coerce Object record,NightmarePoisonMagicConfig.PoisonDragonTwinFang cfg){
        return ScopedPoisonSweeps.hit(ScopedPoisonSweeps.carried(record),t,d,amount,()->call.call(t,d,amount));
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",target=STRIKER+"pulse("+ENT+"F)Z"))
    private static boolean aci$stormDamage(DragonSlayerKit.Striker striker,LivingEntity t,float amount,Operation<Boolean> call,
                                           @Share("aci$storm") LocalRef<Lease> scope){
        return ScopedPoisonSweeps.stormHit(scope.get(),striker,t,amount,()->call.call(striker,t,amount));
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",target=P+"poison("+ENT+ENT+")V"))
    private static void aci$stormPoison(LivingEntity t,LivingEntity a,Operation<Void> call,@Share("aci$storm") LocalRef<Lease> scope){
        ScopedPoisonSweeps.toxin(scope.get(),t,a,false,()->call.call(t,a));
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",target=P+"corrode("+ENT+ENT+")V"))
    private static void aci$stormCorrode(LivingEntity t,LivingEntity a,Operation<Void> call,@Share("aci$storm") LocalRef<Lease> scope){
        ScopedPoisonSweeps.toxin(scope.get(),t,a,true,()->call.call(t,a));
    }
    @WrapOperation(method="swipe",at=@At(value="INVOKE",target=P+"applyVenom("+ENT+ENT+DS+")V"))
    private static void aci$fangVenom(LivingEntity t,LivingEntity a,DamageSource d,Operation<Void> call,
                                      @Coerce Object record,NightmarePoisonMagicConfig.PoisonDragonTwinFang cfg){
        ScopedPoisonSweeps.venom(ScopedPoisonSweeps.carried(record),t,a,d,()->call.call(t,a,d));
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",target=P+"applyVenom("+ENT+ENT+DS+")V"))
    private static void aci$stormVenom(LivingEntity t,LivingEntity a,DamageSource d,Operation<Void> call,
                                       @Share("aci$storm") LocalRef<Lease> scope){
        ScopedPoisonSweeps.venom(scope.get(),t,a,d,()->call.call(t,a,d));
    }
    @WrapOperation(method="swipe",at=@At(value="INVOKE",target=STEEL+"pushAlong("+ENT+"Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$fangMotion(LivingEntity t,Vec3 dir,double amount,Operation<Void> call,@Coerce Object record,
                                         NightmarePoisonMagicConfig.PoisonDragonTwinFang cfg){
        if(ScopedPoisonSweeps.push(ScopedPoisonSweeps.carried(record),t,amount))call.call(t,dir,amount);
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",target=KIT+"push("+ENT+"Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$stormMotion(LivingEntity t,Vec3 dir,double amount,Operation<Void> call,
                                         @Share("aci$storm") LocalRef<Lease> scope){
        if(ScopedPoisonSweeps.push(scope.get(),t,amount))call.call(t,dir,amount);
    }
    @WrapOperation(method="applyVenom",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$markVenom(Map<Object,Object> statuses,Object key,Object record,Operation<Object> call,
                                        LivingEntity target,LivingEntity actor,DamageSource d){
        return ScopedPoisonSweeps.markVenom(statuses,key,record,target,actor,d,()->call.call(statuses,key,record));
    }
    @WrapOperation(method="onDeath",at=@At(value="INVOKE",target="Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$death(Map<?,?> statuses,Object key,Operation<Object> call){
        return ScopedPoisonSweeps.noDeathJump(call.call(statuses,key));
    }
    @WrapOperation(method="tickVenoms",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;"))
    private static Object aci$rememberVenom(Iterator<?> it,Operation<Object> call,@Share("aci$venom") LocalRef<Object> scope){
        Object record=call.call(it);scope.set(record);return record;
    }
    @WrapOperation(method="tickVenoms",at=@At(value="INVOKE",target=ENT+"isAlive()Z"))
    private static boolean aci$venomLive(LivingEntity t,Operation<Boolean> call,@Share("aci$venom") LocalRef<Object> scope){
        return ScopedPoisonSweeps.liveVenom(scope.get(),t)&&call.call(t);
    }
    @WrapOperation(method="tickVenoms",at=@At(value="INVOKE",target=P+"hurt("+ENT+DS+"F)Z"))
    private static boolean aci$venomTick(LivingEntity t,DamageSource d,float amount,Operation<Boolean> call,
                                         @Share("aci$venom") LocalRef<Object> scope){
        return ScopedPoisonSweeps.venomHit(scope.get(),t,d,amount,()->call.call(t,d,amount));
    }
}
