package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=GrimoireBursts.FIRE_DRAGON+"FireDragonMagic",remap=false)
public abstract class ScopedElementalDragonFireMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/fire/firedragon/FireDragonMagic";
    private static final String KIT="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit";
    @Inject(method={"startRoar","startLotus"},require=2,at=@At("HEAD"))
    private static void aci$protectQueue(ServerLevel w,DragonSlayerKit.Striker c,CallbackInfo ci){GrimoireBursts.fireRoarPreflight(w,c);}
    @WrapOperation(method={"startRoar","startLotus"},require=2,at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$lease(List<Object> q,Object rec,Operation<Boolean> stock,ServerLevel w,DragonSlayerKit.Striker c){
        return GrimoireBursts.admitFireRoar(q,rec,w,c,()->stock.call(q,rec));
    }
    @Inject(method="tickBreaths",at=@At("HEAD"))
    private static void aci$sweep(MinecraftServer s,CallbackInfo ci){GrimoireBursts.sweepFireRoars(ScopedElementalDragonFireState.aci$breaths(),s);}
    @WrapOperation(method="tickBreaths",at=@At(value="FIELD",target=M+"$Breath;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$remember(@Coerce Object rec,Operation<ServerLevel> stock,@Share("aci$fireRoar") LocalRef<Object> cur){
        cur.set(rec);return stock.call(rec);
    }
    @WrapOperation(method="tickBreaths",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$onlyOriginal(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> pred,
                             Operation<List<T>> stock,@Share("aci$fireRoar") LocalRef<Object> cur){
        return GrimoireBursts.fireDragonTargets(cur.get(),w,type,()->stock.call(w,type,box,pred));
    }
    @WrapOperation(method="tickBreaths",at=@At(value="INVOKE",target=KIT+"$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$firePulse(DragonSlayerKit.Striker c,LivingEntity t,float d,Operation<Boolean> stock,
                                        @Share("aci$fireRoar") LocalRef<Object> cur){
        return GrimoireBursts.elementalDragonHit(c,t,d,cur.get(),()->stock.call(c,t,d));
    }
    @WrapOperation(method="tickBreaths",at=@At(value="INVOKE",target=M+";ignite(Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private static void aci$nativeBurn(LivingEntity t,float s,Operation<Void> stock,@Share("aci$fireRoar") LocalRef<Object> cur){
        if(GrimoireBursts.fireDragonFollow(cur.get(),t))stock.call(t,s);
    }
    @WrapOperation(method="tickBreaths",at=@At(value="INVOKE",target=KIT+";push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$nativePush(LivingEntity t,Vec3 v,double d,Operation<Void> stock,@Share("aci$fireRoar") LocalRef<Object> cur){
        if(GrimoireBursts.fireDragonFollow(cur.get(),t))stock.call(t,v,d);
    }
}
