package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.water.bubble.BubbleMagic;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareBubbleMagicConfig;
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
@Mixin(targets=GrimoireBursts.BUBBLE+"BubbleMagic",remap=false)
public abstract class ScopedBubbleFieldsEffectsMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/water/bubble/BubbleMagic";
    private static final String QUERY="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";
    private static final String DAMAGE=M+";hurt("+M+"$Hit;Lnet/minecraft/world/entity/LivingEntity;F)Z";
    @WrapOperation(method="startFoam",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$ownFoam(List<Object> q,Object rec,Operation<Boolean> stock,ServerLevel w,BubbleMagic.Hit hit,Vec3 p,long seed){
        return GrimoireBursts.admitBubble(q,rec,w,hit,p,false,()->stock.call(q,rec));
    }
    @WrapOperation(method="startAbyss",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$ownAbyss(List<Object> q,Object rec,Operation<Boolean> stock,ServerLevel w,BubbleMagic.Hit hit,Vec3 p,long seed){
        return GrimoireBursts.admitBubble(q,rec,w,hit,p,true,()->stock.call(q,rec));
    }
    @WrapOperation(method="tickFoams",at=@At(value="FIELD",target=M+"$Foam;until:J",opcode=Opcodes.GETFIELD))
    private static long aci$rememberFoam(@Coerce Object obj,Operation<Long> stock,@Share("aci$bubble") LocalRef<GrimoireBursts.Frame> current){
        var f=GrimoireBursts.bubbleOwner(obj);current.set(f);return GrimoireBursts.bubbleUntil(f,stock.call(obj));
    }
    @WrapOperation(method="tickAbysses",at=@At(value="FIELD",target=M+"$Abyss;until:J",opcode=Opcodes.GETFIELD))
    private static long aci$rememberAbyss(@Coerce Object obj,Operation<Long> stock,@Share("aci$bubble") LocalRef<GrimoireBursts.Frame> current){
        var f=GrimoireBursts.bubbleOwner(obj);current.set(f);return GrimoireBursts.bubbleUntil(f,stock.call(obj));
    }
    @WrapOperation(method={"tickFoams","tickAbysses"},at=@At(value="INVOKE",target=QUERY),require=2)
    private static <T extends Entity> List<T> aci$fieldTargets(ServerLevel w,Class<T> kind,AABB box,Predicate<? super T> filter,
                             Operation<List<T>> stock,@Share("aci$bubble") LocalRef<GrimoireBursts.Frame> current){
        return GrimoireBursts.bubbleTargets(current.get(),w,kind,()->stock.call(w,kind,box,filter));
    }
    @WrapOperation(method={"tickFoams","tickAbysses"},at=@At(value="INVOKE",target=DAMAGE),require=2)
    private static boolean aci$fieldHit(BubbleMagic.Hit hit,LivingEntity t,float amount,Operation<Boolean> stock,
                            @Share("aci$bubble") LocalRef<GrimoireBursts.Frame> current){
        return GrimoireBursts.bubbleHurt(current.get(),hit,t,amount,()->stock.call(hit,t,amount));
    }
    @WrapOperation(method="tickFoams",at=@At(value="INVOKE",
        target=M+";effect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;II)V"),require=3)
    private static void aci$fieldSlow(LivingEntity target,Holder<MobEffect> kind,int duration,int amp,Operation<Void> stock,
                              @Share("aci$bubble") LocalRef<GrimoireBursts.Frame> current){
        if(GrimoireBursts.bubbleSlow(current.get(),target,kind,duration,amp))stock.call(target,kind,duration,amp);
    }
    @WrapOperation(method="tickFoams",at=@At(value="INVOKE",target=M+";slip(Lnet/minecraft/world/entity/LivingEntity;D)V"))
    private static void aci$nativeSlip(LivingEntity target,double strength,Operation<Void> stock,
                                      @Share("aci$bubble") LocalRef<GrimoireBursts.Frame> current){
        if(GrimoireBursts.bubbleMotionMark(current.get(),target))stock.call(target,strength);
    }
    @WrapOperation(method="tickAbysses",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private static void aci$nativeSink(LivingEntity target,double x,double y,double z,Operation<Void> stock,
                                      @Share("aci$bubble") LocalRef<GrimoireBursts.Frame> current){
        if(GrimoireBursts.bubbleMotion(current.get(),target,x,y,z))stock.call(target,x,y,z);
    }
    @WrapOperation(method="tickAbysses",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;fallDistance:F",opcode=Opcodes.PUTFIELD))
    private static void aci$nativeFall(LivingEntity target,float f,Operation<Void> stock,
                                      @Share("aci$bubble") LocalRef<GrimoireBursts.Frame> current){
        if(GrimoireBursts.bubbleMotionMark(current.get(),target))stock.call(target,f);
    }
    @WrapOperation(method="tickAbysses",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD))
    private static void aci$nativeMark(LivingEntity target,boolean f,Operation<Void> stock,
                                      @Share("aci$bubble") LocalRef<GrimoireBursts.Frame> current){
        if(GrimoireBursts.bubbleMotionMark(current.get(),target))stock.call(target,f);
    }
    @WrapOperation(method="tickAbysses",at=@At(value="INVOKE",target=M+";guardFall(Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private static void aci$noExternalFallLease(LivingEntity target,int ticks,Operation<Void> stock,
                                      @Share("aci$bubble") LocalRef<GrimoireBursts.Frame> current){
        if(current.get()==null)stock.call(target,ticks);
    }
    @WrapOperation(method="tickAbysses",at=@At(value="INVOKE",
        target=M+";implode("+M+"$Abyss;Lcom/github/hvnbael/trnightmare/config/ability/magic/NightmareBubbleMagicConfig$AbyssalBubble;)V"))
    private static void aci$validEnd(@Coerce Object rec,NightmareBubbleMagicConfig.AbyssalBubble cfg,Operation<Void> stock){
        GrimoireBursts.bubbleImplosion(rec,()->stock.call(rec,cfg));
    }
    @WrapOperation(method="implode",at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$implosionTargets(ServerLevel w,Class<T> kind,AABB box,
                     Predicate<? super T> filter,Operation<List<T>> stock){
        return GrimoireBursts.bubbleTargets(GrimoireBursts.bubbleImplosionOwner(),w,kind,()->stock.call(w,kind,box,filter));
    }
    @WrapOperation(method="implode",at=@At(value="INVOKE",target=DAMAGE))
    private static boolean aci$implosionHit(BubbleMagic.Hit hit,LivingEntity t,float amount,Operation<Boolean> stock){
        return GrimoireBursts.bubbleHurt(GrimoireBursts.bubbleImplosionOwner(),hit,t,amount,()->stock.call(hit,t,amount));
    }
    @WrapOperation(method="implode",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private static void aci$implosionPull(LivingEntity target,double x,double y,double z,Operation<Void> stock){
        if(GrimoireBursts.bubbleMotion(GrimoireBursts.bubbleImplosionOwner(),target,x,y,z))stock.call(target,x,y,z);
    }
    @WrapOperation(method="implode",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD))
    private static void aci$implosionMark(LivingEntity target,boolean f,Operation<Void> stock){
        if(GrimoireBursts.bubbleMotionMark(GrimoireBursts.bubbleImplosionOwner(),target))stock.call(target,f);
    }
    @WrapOperation(method="implode",at=@At(value="INVOKE",target=M+";guardFall(Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private static void aci$noImplosionFallLease(LivingEntity target,int ticks,Operation<Void> stock){
        if(GrimoireBursts.bubbleImplosionOwner()==null)stock.call(target,ticks);
    }
}
