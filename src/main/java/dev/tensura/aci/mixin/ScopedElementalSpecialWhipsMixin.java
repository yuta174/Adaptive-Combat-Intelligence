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
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets=GrimoireBursts.FIRE_DRAGON+"FireDragonMagic",remap=false)
public abstract class ScopedElementalSpecialWhipsMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/fire/firedragon/FireDragonMagic";
    private static final String KIT="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit";
    @WrapOperation(method="startWhips",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$observed(List<?> queue,Object rec,Operation<Boolean> stock,
                                       ServerLevel w,DragonSlayerKit.Striker c){
        return GrimoireBursts.admitExtraDragon(queue,rec,w,c,null,false,()->stock.call(queue,rec));
    }
    @Inject(method="tickWhips",at=@At("HEAD"))
    private static void aci$prune(MinecraftServer server,CallbackInfo ci){GrimoireBursts.sweepExtraDragon(server,false);}
    @WrapOperation(method="tickWhips",at=@At(value="FIELD",target=M+"$Whip;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$ownedTick(@Coerce Object rec,Operation<ServerLevel> stock,@Share("aci$elem") LocalRef<Object> ours){
        ours.set(rec);return stock.call(rec);
    }
    @WrapOperation(method="tickWhips",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$original(ServerLevel w,Class<T> t,AABB b,Predicate<? super T> filter,Operation<List<T>> stock,
                                     @Share("aci$elem") LocalRef<Object> ours){
        return GrimoireBursts.skyStrikeTargets(ours.get(),w,t,()->stock.call(w,t,b,filter));
    }
    @WrapOperation(method="tickWhips",at=@At(value="INVOKE",target=KIT+"$Striker;hit(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$nativeDamage(DragonSlayerKit.Striker c,LivingEntity t,float damage,Operation<Boolean> stock,
                                             @Share("aci$elem") LocalRef<Object> ours){
        return GrimoireBursts.skyStrikeHit(ours.get(),c,t,damage,()->stock.call(c,t,damage));
    }
    @WrapOperation(method="tickWhips",at=@At(value="INVOKE",target=M+";ignite(Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private static void aci$burn(LivingEntity t,float seconds,Operation<Void> stock,@Share("aci$elem") LocalRef<Object> ours){
        if(GrimoireBursts.skyStrikeFollow(ours.get(),t))stock.call(t,seconds);
    }
    @WrapOperation(method="tickWhips",at=@At(value="INVOKE",target=KIT+";push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$push(LivingEntity t,Vec3 dir,double scale,Operation<Void> stock,@Share("aci$elem") LocalRef<Object> ours){
        if(GrimoireBursts.skyStrikeFollow(ours.get(),t))stock.call(t,dir,scale);
    }
}
