package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.merlin.MerlinElement;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedMerlinPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=ScopedMerlinPress.P+"MerlinMagicHelper",remap=false)
public abstract class ScopedMerlinStormMixin {
    private static final String H="Lcom/github/hvnbael/trnightmare/ability/magic/merlin/MerlinMagicHelper";
    @WrapOperation(method="startStorm",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$admit(List<Object> q,Object rec,Operation<Boolean> stock,
                                   Magic magic,ManasSkillInstance i,LivingEntity a,Vec3 point,float p){
        return ScopedMerlinPress.admitStorm(q,rec,magic,i,a,point,p,()->stock.call(q,rec));
    }
    @Inject(method="tickStorms",at=@At("HEAD"))
    private static void aci$sweep(CallbackInfo ci){ScopedMerlinPress.sweepStorms(ScopedMerlinQueue.aci$storms());}
    @WrapOperation(method="tickStorms",at=@At(value="FIELD",target=H+"$Storm;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD))
    private static ServerLevel aci$remember(@Coerce Object rec,Operation<ServerLevel> stock,@Share("aci$merlinStorm") LocalRef<Object> state){
        state.set(rec);return stock.call(rec);
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$onlyOriginal(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> test,
                                           Operation<List<T>> stock,@Share("aci$merlinStorm") LocalRef<Object> state){
        return ScopedMerlinPress.stormTargets(state.get(),w,type,()->stock.call(w,type,box,test));
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",
        target=H+";hurt(Lio/github/manasmods/tensura/ability/magic/Magic;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lcom/github/hvnbael/trnightmare/ability/magic/merlin/MerlinElement;FF)Z"))
    private static boolean aci$nativeBurn(Magic m,ManasSkillInstance i,LivingEntity a,LivingEntity t,MerlinElement e,float n,float ratio,
                                         Operation<Boolean> stock,@Share("aci$merlinStorm") LocalRef<Object> state){
        return ScopedMerlinPress.stormHit(state.get(),m,i,a,t,e,n,ratio,()->stock.call(m,i,a,t,e,n,ratio));
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;igniteForTicks(I)V"))
    private static void aci$igniteFoe(LivingEntity t,int ticks,Operation<Void> stock,@Share("aci$merlinStorm") LocalRef<Object> state){
        if(ScopedMerlinPress.stormWrite(state.get(),t))stock.call(t,ticks);
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private static void aci$pullFoe(LivingEntity t,Vec3 v,Operation<Void> stock,@Share("aci$merlinStorm") LocalRef<Object> state){
        if(ScopedMerlinPress.stormWrite(state.get(),t))stock.call(t,v);
    }
    @WrapOperation(method="tickStorms",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD))
    private static void aci$markNativeMovement(LivingEntity t,boolean b,Operation<Void> stock,@Share("aci$merlinStorm") LocalRef<Object> state){
        if(ScopedMerlinPress.stormWrite(state.get(),t))stock.call(t,b);
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",
        target=H+";ignite("+H+"$Storm;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/server/level/ServerLevel;)V"))
    private static void aci$noTerrainIgnition(@Coerce Object rec,LivingEntity a,ServerLevel w,Operation<Void> stock){
        if(ScopedMerlinPress.stormGround(rec))stock.call(rec,a,w);
    }
}
