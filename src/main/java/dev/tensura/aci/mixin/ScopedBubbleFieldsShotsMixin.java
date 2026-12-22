package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.water.bubble.BubbleMagic;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=GrimoireBursts.BUBBLE+"BubbleMagic",remap=false)
public abstract class ScopedBubbleFieldsShotsMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/water/bubble/BubbleMagic";
    @WrapOperation(method="fireShots",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$admitShot(List<Object> q,Object projectile,Operation<Boolean> stock,ServerLevel w,BubbleMagic.Hit h,long seed){
        return GrimoireBursts.launchBubbleShot(q,projectile,w,h,()->stock.call(q,projectile));
    }
    @Inject(method="tickShots",at=@At("HEAD"))
    private static void aci$cancelStale(MinecraftServer server,CallbackInfo ci){
        GrimoireBursts.sweepBubbleShots(ScopedBubbleFieldsState.aci$shots(),server);
    }
    @WrapOperation(method="tickShots",at=@At(value="FIELD",
        target=M+"$Shot;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$remember(@Coerce Object obj,Operation<ServerLevel> stock,
                                          @Share("aci$shot") LocalRef<GrimoireBursts.BubbleShot> current){
        current.set(obj instanceof GrimoireBursts.BubbleShot shot?shot:null);
        return stock.call(obj);
    }
    @WrapOperation(method="tickShots",at=@At(value="INVOKE",target=M+";hurt("+M+"$Hit;Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$originalOnly(BubbleMagic.Hit h,LivingEntity target,float damage,Operation<Boolean> stock,
                                            @Share("aci$shot") LocalRef<GrimoireBursts.BubbleShot> current){
        return GrimoireBursts.bubbleShotHurt(current.get(),h,target,damage,()->stock.call(h,target,damage));
    }
    @WrapOperation(method="tickShots",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ExplosionBlasts;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$postHit(LivingEntity target,Vec3 point,double power,Operation<Void> stock,
                                    @Share("aci$shot") LocalRef<GrimoireBursts.BubbleShot> current){
        if(GrimoireBursts.bubbleShotContact(current.get(),target))stock.call(target,point,power);
    }
}
