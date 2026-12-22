package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.shadow.ShadowMagic;
import com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonMagic;
import com.github.hvnbael.trnightmare.entity.shadow.ShadowCloneEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedShadowSacredGrief;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets=GrimoireBursts.SHADOW_DRAGON+"ShadowDragonMagic",remap=false)
abstract class ScopedShadowSacredGriefEffectsMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/shadow/dragon/ShadowDragonMagic";
    private static final String CL="Lcom/github/hvnbael/trnightmare/entity/shadow/ShadowCloneEntity;";
    private static final String HIT=M+";hurt("+M+"$Cast;Lnet/minecraft/world/entity/LivingEntity;FZ)Z";
    @WrapOperation(method="startGrief",at=@At(value="INVOKE",target="Ljava/util/Iterator;hasNext()Z"))
    private static boolean aci$noStockReplacement(Iterator<?> it,Operation<Boolean> stock,
        ServerLevel w,ShadowDragonMagic.Cast c,LivingEntity t,float d,float fin,long seed){
        return !ScopedShadowSacredGrief.ownsStart(c)&&stock.call(it);
    }
    @WrapOperation(method="startGrief",at=@At(value="INVOKE",
        target=CL+"puppet(Lcom/github/hvnbael/trnightmare/ability/magic/shadow/ShadowMagic$Hit;Lnet/minecraft/world/phys/Vec3;FI)"+CL))
    private static ShadowCloneEntity aci$spawn(ShadowMagic.Hit h,Vec3 p,float y,int ticks,Operation<ShadowCloneEntity> stock,
        ServerLevel w,ShadowDragonMagic.Cast c,LivingEntity t,float d,float fin,long seed){
        return ScopedShadowSacredGrief.spawn(h,p,y,ticks,c,()->stock.call(h,p,y,ticks));
    }
    @WrapOperation(method="startGrief",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z",ordinal=1))
    private static boolean aci$admit(List<Object> q,Object b,Operation<Boolean> stock,
        ServerLevel w,ShadowDragonMagic.Cast c,LivingEntity t,float d,float fin,long seed){
        return ScopedShadowSacredGrief.queue(q,b,w,c,()->stock.call(q,b));
    }
    @Inject(method="tickGriefs",at=@At("HEAD"))
    private static void aci$prune(MinecraftServer s,CallbackInfo ci){ScopedShadowSacredGrief.prune(s);}
    @WrapOperation(method="tickGriefs",at=@At(value="INVOKE",target=M+";strike("+M+"$Grief;I)V"))
    private static void aci$strike(@Coerce Object body,int i,Operation<Void> stock){
        ScopedShadowSacredGrief.strike(body,i,()->stock.call(body,i));
    }
    @WrapOperation(method="tickGriefs",at=@At(value="INVOKE",target=M+";merge("+M+"$Grief;)V"))
    private static void aci$merge(@Coerce Object body,Operation<Void> stock){
        ScopedShadowSacredGrief.merge(body,()->stock.call(body));
    }
    @WrapOperation(method="tickGriefs",at=@At(value="INVOKE",target=M+";finale("+M+"$Grief;)V"))
    private static void aci$finale(@Coerce Object body,Operation<Void> stock){
        ScopedShadowSacredGrief.finale(body,()->stock.call(body));
    }
    @WrapOperation(method="strike",at=@At(value="INVOKE",target=CL+"teleportTo(DDD)V"))
    private static void aci$teleport(ShadowCloneEntity clone,double x,double y,double z,Operation<Void> stock,@Coerce Object body,int i){
        ScopedShadowSacredGrief.move(body,clone,x,y,z,()->stock.call(clone,x,y,z));
    }
    @WrapOperation(method="strike",at={
        @At(value="INVOKE",target=CL+"setYRot(F)V"),@At(value="INVOKE",target=CL+"setYHeadRot(F)V"),
        @At(value="INVOKE",target=CL+"setYBodyRot(F)V")},require=3)
    private static void aci$pose(ShadowCloneEntity clone,float y,Operation<Void> stock,@Coerce Object body,int i){
        if(Float.isFinite(y)&&ScopedShadowSacredGrief.phaseClone(body,clone))stock.call(clone,y);
    }
    @WrapOperation(method="strike",at=@At(value="INVOKE",target=CL+"swing(Lnet/minecraft/world/InteractionHand;Z)V"))
    private static void aci$swing(ShadowCloneEntity clone,InteractionHand hand,boolean broadcast,Operation<Void> stock,@Coerce Object body,int i){
        ScopedShadowSacredGrief.swing(body,clone,()->stock.call(clone,hand,broadcast));
    }
    @WrapOperation(method="merge",at=@At(value="INVOKE",target=CL+"dissolve()V"))
    private static void aci$dissolveOwned(ShadowCloneEntity clone,Operation<Void> stock,@Coerce Object body){
        if(ScopedShadowSacredGrief.mergePuppet(body,clone))stock.call(clone);
    }
    @WrapOperation(method={"strike","finale"},at=@At(value="INVOKE",target=HIT),require=2)
    private static boolean aci$nativeHits(ShadowDragonMagic.Cast c,LivingEntity t,float d,boolean reset,Operation<Boolean> stock,@Coerce Object body){
        return ScopedShadowSacredGrief.hit(body,c,t,d,reset,()->stock.call(c,t,d,reset));
    }
    @WrapOperation(method="hurt",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private static void aci$nativeReset(LivingEntity t,int n,Operation<Void> stock,ShadowDragonMagic.Cast c,
        LivingEntity victim,float d,boolean reset){
        if(ScopedShadowSacredGrief.nativeReset(c,t,n))stock.call(t,n);
    }
    @WrapOperation(method="finale",at=@At(value="INVOKE",target=M+";push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$nativePush(LivingEntity t,Vec3 v,double n,Operation<Void> stock,@Coerce Object body){
        if(ScopedShadowSacredGrief.push(body,t,v,n))stock.call(t,v,n);
    }
}
