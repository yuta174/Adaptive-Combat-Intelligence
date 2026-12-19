package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.light.dragon.WhiteDragonMagic;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo @Mixin(targets=GrimoireBursts.WHITE+"WhiteDragonMagic",remap=false)
abstract class ScopedWhiteDragonClawEffectsMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/light/dragon/WhiteDragonMagic";
    @WrapOperation(method="claw",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$clawQuery(ServerLevel w,Class<T> type,AABB box,
            Predicate<? super T> pred,Operation<List<T>> stock,ServerLevel level,WhiteDragonMagic.Cast c,float n,long seed){
        return GrimoireBursts.whiteClawTargets(c,w,type,()->stock.call(w,type,box,pred));
    }
    @WrapOperation(method="claw",require=1,at=@At(value="INVOKE",target=M+";mark(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private static void aci$markActualFoe(ServerLevel w,LivingEntity a,LivingEntity t,int ticks,Operation<Void> stock){
        GrimoireBursts.whiteClawMark(w,a,t,ticks,()->stock.call(w,a,t,ticks));
    }
    @WrapOperation(method="mark",require=1,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$attachRecord(List<Object> list,Object rec,Operation<Boolean> stock,ServerLevel w,LivingEntity a,LivingEntity t,int ticks){
        return GrimoireBursts.whiteClawAdd(list,rec,w,a,t,ticks,()->stock.call(list,rec));
    }
    @WrapOperation(method="marked",require=1,at=@At(value="FIELD",opcode=Opcodes.GETFIELD,target=M+"$Mark;until:J"))
    private static long aci$doNotReadRevoked(@Coerce Object rec,Operation<Long> stock){
        return GrimoireBursts.whiteClawUntil(rec,stock.call(rec));
    }
    @WrapOperation(method="tickMarks",require=1,at=@At(value="FIELD",opcode=Opcodes.GETFIELD,target=M+"$Mark;until:J"))
    private static long aci$nativeEndAtExactRecord(@Coerce Object rec,Operation<Long> stock,@Share("aci$clawMark") LocalRef<Object> current){
        current.set(rec);return GrimoireBursts.whiteClawUntil(rec,stock.call(rec));
    }
    @WrapOperation(method="tickMarks",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private static void aci$originalTetherOnly(LivingEntity t,Vec3 motion,Operation<Void> stock,@Share("aci$clawMark") LocalRef<Object> current,
            @Share("aci$clawMoved") LocalBooleanRef moved){
        moved.set(false);
        if(GrimoireBursts.whiteClawMotion(current.get(),t,motion)){stock.call(t,motion);moved.set(true);}
    }
    @WrapOperation(method="tickMarks",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,
        target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z"))
    private static void aci$originalMotionFlag(LivingEntity t,boolean notify,Operation<Void> stock,@Share("aci$clawMark") LocalRef<Object> current,
            @Share("aci$clawMoved") LocalBooleanRef moved){
        if((GrimoireBursts.whiteClawUnownedMark(current.get())||moved.get())
            &&GrimoireBursts.whiteClawMotion(current.get(),t,null))stock.call(t,notify);
    }
    @WrapOperation(method="tickMarks",require=1,at=@At(value="INVOKE",target=M+";forceOn(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private static boolean aci$leavePriorForceUnscoped(LivingEntity a,Operation<Boolean> stock,@Share("aci$clawMark") LocalRef<Object> current){
        return GrimoireBursts.whiteClawUnownedMark(current.get())&&stock.call(a);
    }
}
