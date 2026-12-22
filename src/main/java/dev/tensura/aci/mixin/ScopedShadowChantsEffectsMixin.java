package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.shadow.ShadowMagic;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets=GrimoireBursts.SHADOW+"ShadowMagic",remap=false)
public abstract class ScopedShadowChantsEffectsMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/shadow/ShadowMagic";
    private static final String QUERY="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";
    private static final String CAUSE=M+";hurt("+M+"$Hit;Lnet/minecraft/world/entity/LivingEntity;FZ)Z";
    private static final String STATUS=M+";effect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;IILnet/minecraft/world/entity/LivingEntity;)V";
    @WrapMethod(method="spikes")
    private static void aci$spikeBody(ServerLevel w,ShadowMagic.Hit hit,long seed,Operation<Void> stock){
        GrimoireBursts.shadowSpikes(w,hit,()->stock.call(w,hit,seed));
    }
    @WrapOperation(method="startTide",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$admit(List<Object> queue,Object record,Operation<Boolean> stock,
                                    ServerLevel w,ShadowMagic.Hit hit,Vec3 p,long seed){
        return GrimoireBursts.admitTide(queue,record,w,hit,p,()->stock.call(queue,record));
    }
    @WrapOperation(method="tickTides",at=@At(value="FIELD",target=M+"$Tide;until:J",opcode=Opcodes.GETFIELD))
    private static long aci$record(@Coerce Object record,Operation<Long> stock,@Share("aci$tide") LocalRef<GrimoireBursts.Frame> context){
        var f=record instanceof GrimoireBursts.ShadowField scope?scope.aci$pressure():null;
        context.set(f);return GrimoireBursts.tideUntil(f,stock.call(record));
    }
    @WrapOperation(method="spikes",at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$spikeTargets(ServerLevel w,Class<T> type,AABB box,
                                Predicate<? super T> pred,Operation<List<T>> stock){
        return GrimoireBursts.shadowTargets(null,w,type,false,()->stock.call(w,type,box,pred));
    }
    @WrapOperation(method="tickTides",at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$tideTargets(ServerLevel w,Class<T> type,AABB box,
                                Predicate<? super T> pred,Operation<List<T>> stock,
                                @Share("aci$tide") LocalRef<GrimoireBursts.Frame> context){
        return GrimoireBursts.shadowTargets(context.get(),w,type,true,()->stock.call(w,type,box,pred));
    }
    @WrapOperation(method="spikes",at=@At(value="INVOKE",target=CAUSE))
    private static boolean aci$spikeHit(ShadowMagic.Hit hit,LivingEntity target,float damage,boolean priority,Operation<Boolean> stock){
        return GrimoireBursts.shadowHarm(null,hit,target,damage,()->stock.call(hit,target,damage,priority));
    }
    @WrapOperation(method="tickTides",at=@At(value="INVOKE",target=CAUSE),require=2)
    private static boolean aci$tideHit(ShadowMagic.Hit hit,LivingEntity target,float damage,boolean priority,Operation<Boolean> stock,
                                      @Share("aci$tide") LocalRef<GrimoireBursts.Frame> context){
        return GrimoireBursts.shadowHarm(context.get(),hit,target,damage,()->stock.call(hit,target,damage,priority));
    }
    @WrapOperation(method="spikes",at=@At(value="INVOKE",target=STATUS))
    private static void aci$slow(LivingEntity e,Holder<MobEffect> status,int time,int strength,LivingEntity caster,Operation<Void> stock){
        if(GrimoireBursts.shadowStatus(null,e,status,time,strength,caster))stock.call(e,status,time,strength,caster);
    }
    @WrapOperation(method="tickTides",at=@At(value="INVOKE",target=STATUS),require=2)
    private static void aci$tideStatus(LivingEntity e,Holder<MobEffect> status,int time,int strength,LivingEntity caster,Operation<Void> stock,
                                       @Share("aci$tide") LocalRef<GrimoireBursts.Frame> context){
        if(GrimoireBursts.shadowStatus(context.get(),e,status,time,strength,caster))stock.call(e,status,time,strength,caster);
    }
    @WrapOperation(method="tickTides",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private static void aci$sink(LivingEntity t,double x,double y,double z,Operation<Void> stock,
                                       @Share("aci$tide") LocalRef<GrimoireBursts.Frame> context){
        if(GrimoireBursts.shadowTideMotion(context.get(),t,x,y,z))stock.call(t,x,y,z);
    }
    @WrapOperation(method="tickTides",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD))
    private static void aci$motionMark(LivingEntity t,boolean dirty,Operation<Void> stock,
                                       @Share("aci$tide") LocalRef<GrimoireBursts.Frame> context){
        if(GrimoireBursts.shadowTideMark(context.get(),t))stock.call(t,dirty);
    }
}
