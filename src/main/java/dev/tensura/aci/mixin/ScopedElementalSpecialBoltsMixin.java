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
@Pseudo @Mixin(targets=GrimoireBursts.LIGHTNING_DRAGON+"LightningDragonMagic",remap=false)
public abstract class ScopedElementalSpecialBoltsMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/lightning/lightningdragon/LightningDragonMagic";
    private static final String KIT="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit";
    @WrapOperation(method="mark",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$observed(List<?> queue,Object rec,Operation<Boolean> stock,
                                       ServerLevel w,DragonSlayerKit.Striker c,LivingEntity marked){
        return GrimoireBursts.admitExtraDragon(queue,rec,w,c,marked,true,()->stock.call(queue,rec));
    }
    @Inject(method="tickStrikes",at=@At("HEAD"))
    private static void aci$prune(MinecraftServer server,CallbackInfo ci){GrimoireBursts.sweepExtraDragon(server,true);}
    @WrapOperation(method="tickStrikes",at=@At(value="FIELD",target=M+"$Strike;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$ownedTick(@Coerce Object rec,Operation<ServerLevel> stock,@Share("aci$elem") LocalRef<Object> ours){
        ours.set(rec);return stock.call(rec);
    }
    @WrapOperation(method="tickStrikes",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$original(ServerLevel w,Class<T> t,AABB b,Predicate<? super T> filter,Operation<List<T>> stock,
                                     @Share("aci$elem") LocalRef<Object> ours){
        return GrimoireBursts.skyStrikeTargets(ours.get(),w,t,()->stock.call(w,t,b,filter));
    }
    @WrapOperation(method="tickStrikes",at=@At(value="INVOKE",target=KIT+"$Striker;hit(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$nativeDamage(DragonSlayerKit.Striker c,LivingEntity t,float damage,Operation<Boolean> stock,
                                             @Share("aci$elem") LocalRef<Object> ours){
        return GrimoireBursts.skyStrikeHit(ours.get(),c,t,damage,()->stock.call(c,t,damage));
    }
}
