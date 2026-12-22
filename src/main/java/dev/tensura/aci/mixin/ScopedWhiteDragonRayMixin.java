package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.light.dragon.WhiteDragonMagic;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=GrimoireBursts.WHITE+"WhiteDragonMagic",remap=false)
public abstract class ScopedWhiteDragonRayMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/light/dragon/WhiteDragonMagic";
    @WrapOperation(method="rayTargets",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$onlyOriginal(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> test,
                                             Operation<List<T>> stock,ServerLevel level,LivingEntity caster){
        return GrimoireBursts.whiteRayTargets(caster,w,type,()->stock.call(w,type,box,test));
    }
    @WrapOperation(method="startRay",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z",ordinal=1))
    private static boolean aci$admit(List<Object> queue,Object rec,Operation<Boolean> stock,ServerLevel w,WhiteDragonMagic.Cast cast,
                                   List<LivingEntity> selected,float dmg,float cap,long seed){
        return GrimoireBursts.admitWhiteRay(queue,rec,w,cast,()->stock.call(queue,rec));
    }
    @Inject(method="tickRays",at=@At("HEAD"))
    private static void aci$sweep(MinecraftServer s,CallbackInfo ci){
        GrimoireBursts.sweepWhiteRays(ScopedWhiteDragonState.aci$rays(),s);
    }
    @WrapOperation(method="tickRays",at=@At(value="FIELD",target=M+"$Ray;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$remember(@Coerce Object rec,Operation<ServerLevel> stock,@Share("aci$whiteRay") LocalRef<Object> state){
        state.set(rec);return stock.call(rec);
    }
    @WrapOperation(method="tickRays",at=@At(value="FIELD",target=M+"$Lance;pos:Lnet/minecraft/world/phys/Vec3;",opcode=Opcodes.PUTFIELD))
    private static void aci$sweptBlockGuard(@Coerce Object lance,Vec3 to,Operation<Void> stock,@Share("aci$whiteRay") LocalRef<Object> state){
        if(GrimoireBursts.whiteRayStep(state.get(),lance,to))stock.call(lance,to);
    }
    @WrapOperation(method="tickRays",at=@At(value="INVOKE",target=M+";strike("+M+"$Ray;"+M+"$Lance;Lnet/minecraft/world/phys/Vec3;)V"))
    private static void aci$originalStrike(@Coerce Object ray,@Coerce Object lance,Vec3 point,Operation<Void> stock){
        GrimoireBursts.whiteRayStrike(ray,lance,point,()->stock.call(ray,lance,point));
    }
    @WrapOperation(method="strike",at=@At(value="INVOKE",target=M+";hurt("+M+"$Cast;Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/resources/ResourceKey;Z)Z"))
    private static boolean aci$nativeLanceHit(WhiteDragonMagic.Cast c,LivingEntity t,float n,ResourceKey<?> key,boolean reset,Operation<Boolean> stock){
        return GrimoireBursts.whiteRayHit(c,t,n,key,reset,()->stock.call(c,t,n,key,reset));
    }
}
