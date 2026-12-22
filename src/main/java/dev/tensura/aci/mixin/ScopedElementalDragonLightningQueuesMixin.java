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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=GrimoireBursts.LIGHTNING_DRAGON+"LightningDragonMagic",remap=false)
public abstract class ScopedElementalDragonLightningQueuesMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/lightning/lightningdragon/LightningDragonMagic";
    private static final String KIT="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit";
    @WrapOperation(method="throwSpear",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$throw(List<Object> queue,Object rec,Operation<Boolean> stock,ServerLevel w,DragonSlayerKit.Striker s){
        return GrimoireBursts.admitLightningChant(queue,rec,w,s,null,null,false,()->stock.call(queue,rec));
    }
    @WrapOperation(method="slam",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$thunder(List<Object> queue,Object rec,Operation<Boolean> stock,ServerLevel w,DragonSlayerKit.Striker s,LivingEntity center,Vec3 point){
        return GrimoireBursts.admitLightningChant(queue,rec,w,s,center,point,true,()->stock.call(queue,rec));
    }
    @Inject(method="tickSpears",at=@At("HEAD"))
    private static void aci$sweepSpear(MinecraftServer server,CallbackInfo ci){GrimoireBursts.sweepLightningChants(server,false);}
    @Inject(method="tickDomes",at=@At("HEAD"))
    private static void aci$sweepDome(MinecraftServer server,CallbackInfo ci){GrimoireBursts.sweepLightningChants(server,true);}
    @WrapOperation(method="tickSpears",at=@At(value="FIELD",target=M+"$Spear;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$spearRecord(@Coerce Object rec,Operation<ServerLevel> stock,@Share("aci$lightRecord") LocalRef<Object> cur){
        cur.set(rec);return stock.call(rec);
    }
    @WrapOperation(method="tickDomes",at=@At(value="INVOKE",target=M+"$Dome;level()Lnet/minecraft/server/level/ServerLevel;",ordinal=0))
    private static ServerLevel aci$domeRecord(@Coerce Object rec,Operation<ServerLevel> stock,@Share("aci$lightRecord") LocalRef<Object> cur){
        cur.set(rec);return stock.call(rec);
    }
    @WrapOperation(method="tickSpears",at=@At(value="INVOKE",
        target=KIT+";along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$line(ServerLevel w,LivingEntity a,Vec3 from,Vec3 to,double width,Operation<List<LivingEntity>> stock,
                                              @Share("aci$lightRecord") LocalRef<Object> cur){
        return GrimoireBursts.lightningSpearAlong(cur.get(),w,a,from,to,width,()->stock.call(w,a,from,to,width));
    }
    @WrapOperation(method="tickDomes",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$noCollateral(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> pred,Operation<List<T>> stock,
                                                               @Share("aci$lightRecord") LocalRef<Object> cur){
        return GrimoireBursts.managedThunder(cur.get())?List.of():stock.call(w,type,box,pred);
    }
    @WrapOperation(method={"tickDomes","tickSpears"},require=3,at=@At(value="INVOKE",target=KIT+"$Striker;hit(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$hit(DragonSlayerKit.Striker c,LivingEntity target,float amount,Operation<Boolean> stock,
                                   @Share("aci$lightRecord") LocalRef<Object> cur){
        return GrimoireBursts.lightningChantHit(cur.get(),c,target,amount,()->stock.call(c,target,amount));
    }
    @WrapOperation(method="tickDomes",require=2,at=@At(value="INVOKE",target=KIT+";pushFrom(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$push(LivingEntity target,Vec3 origin,double knockback,Operation<Void> stock,@Share("aci$lightRecord") LocalRef<Object> cur){
        if(GrimoireBursts.thunderPush(cur.get(),target,origin,knockback))stock.call(target,origin,knockback);
    }
}
