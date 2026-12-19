package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareLuminMagicConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedLumin;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets=ScopedLumin.LUMIN,remap=false)
public abstract class ScopedLuminDawnEffectsMixin {
    private static final String FIELD="Lcom/github/hvnbael/trnightmare/ability/magic/light/LuminMagic$Dawn;";
    @WrapOperation(method="startDawn",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$dawnStart(List<Object> list,Object record,Operation<Boolean> stock,ServerLevel w,LivingEntity a,
                                        DamageSource d,Vec3 center,float damage,long seed){
        return ScopedLumin.fieldStart(record,w,a,d,center,damage,true,()->stock.call(list,record));
    }
    @WrapOperation(method="tickDawns",at=@At(value="FIELD",target=FIELD+"until:J",opcode=Opcodes.GETFIELD,ordinal=0))
    private static long aci$retireDawn(@Coerce Object record,Operation<Long> stock){
        return ScopedLumin.dawnAlive(((ScopedLumin.RainCarrier)record).aci$luminLease())?stock.call(record):Long.MIN_VALUE;
    }
    @WrapOperation(method="pulse",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$nativeHostileAndSelf(ServerLevel w,Class<T> type,AABB b,Predicate<? super T> filter,
                            Operation<List<T>> stock,@Coerce Object record,NightmareLuminMagicConfig.Daybreak cfg){
        return ScopedLumin.dawnTargets(((ScopedLumin.RainCarrier)record).aci$luminLease(),stock.call(w,type,b,filter));
    }
    @WrapOperation(method="pulse",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private static boolean aci$nativeDamage(LivingEntity t,DamageSource d,float amount,boolean mode,Operation<Boolean> stock,
                             @Coerce Object record,NightmareLuminMagicConfig.Daybreak cfg){
        return ScopedLumin.rainDamage(((ScopedLumin.RainCarrier)record).aci$luminLease(),t,d,amount,()->stock.call(t,d,amount,mode));
    }
    @WrapOperation(method="pulse",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$nativeRegen(LivingEntity t,MobEffectInstance effect,Entity a,Operation<Boolean> stock,
                             @Coerce Object record,NightmareLuminMagicConfig.Daybreak cfg){
        return ScopedLumin.dawnRegen(((ScopedLumin.RainCarrier)record).aci$luminLease(),t,effect,a,()->stock.call(t,effect,a));
    }
    @WrapOperation(method="pulse",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setRemainingFireTicks(I)V"))
    private static void aci$nativeBurn(LivingEntity t,int ticks,Operation<Void> stock,@Coerce Object record,NightmareLuminMagicConfig.Daybreak cfg){
        if(ScopedLumin.dawnFire(((ScopedLumin.RainCarrier)record).aci$luminLease(),t,ticks))stock.call(t,ticks);
    }
}
