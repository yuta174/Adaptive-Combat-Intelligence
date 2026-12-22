package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets=GrimoireBursts.GRAVITY+"GravityMagic",remap=false)
public abstract class ScopedGravityChantsEffectsMixin {
    private static final String ENTITY_SCAN="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";
    @WrapMethod(method="press")
    private static void aci$ownedP(ServerLevel w,LivingEntity a,LivingEntity foe,DamageSource source,float damage,long seed,Operation<Void> stock){
        GrimoireBursts.gravityWork(w,a,foe,source,damage,true,()->stock.call(w,a,foe,source,damage,seed));
    }
    @WrapMethod(method="repulse")
    private static void aci$ownedR(ServerLevel w,LivingEntity a,DamageSource source,float damage,long seed,Operation<Void> stock){
        GrimoireBursts.gravityWork(w,a,null,source,damage,false,()->stock.call(w,a,source,damage,seed));
    }
    @WrapOperation(method="repulse",at=@At(value="INVOKE",target=ENTITY_SCAN,ordinal=0))
    private static <T extends Entity> List<T> aci$oneFoe(ServerLevel w,Class<T> type,AABB a,Predicate<? super T> eligible,Operation<List<T>> stock){
        return GrimoireBursts.gravityTargets(w,type,false,()->stock.call(w,type,a,eligible));
    }
    @WrapOperation(method="repulse",at=@At(value="INVOKE",target=ENTITY_SCAN,ordinal=1))
    private static <T extends Entity> List<T> aci$noTakeover(ServerLevel w,Class<T> type,AABB a,Predicate<? super T> eligible,Operation<List<T>> stock){
        return GrimoireBursts.gravityTargets(w,type,true,()->stock.call(w,type,a,eligible));
    }
    @WrapOperation(method={"press","repulse"},at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"),require=2)
    private static boolean aci$ownedHit(LivingEntity t,DamageSource cause,float damage,boolean dramatic,Operation<Boolean> stock){
        return GrimoireBursts.gravityHit(t,cause,damage,()->stock.call(t,cause,damage,dramatic));
    }
    @WrapOperation(method="press",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/gravity/GravityMagic;effect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;II)V"))
    private static void aci$nativeSlow(LivingEntity t,Holder<MobEffect> note,int ticks,int amp,Operation<Void> stock){
        if(GrimoireBursts.gravityStatus(t,note,ticks,amp))stock.call(t,note,ticks,amp);
    }
    @WrapOperation(method={"press","repulse"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"),require=2)
    private static void aci$onlyMotion(LivingEntity t,double x,double y,double z,Operation<Void> stock){
        if(GrimoireBursts.gravityMove(t,x,y,z))stock.call(t,x,y,z);
    }
    @WrapOperation(method={"press","repulse"},at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD),require=2)
    private static void aci$markMotion(LivingEntity t,boolean v,Operation<Void> stock){
        if(GrimoireBursts.gravityMarked(t))stock.call(t,v);
    }
}
