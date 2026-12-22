package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareGravityMagicConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=GrimoireBursts.GRAVITY+"GravityMagic",remap=false)
public abstract class ScopedGravityChantsBulletMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/gravity/GravityMagic";
    @WrapOperation(method="fireGraviton",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$ownBullet(List<Object> list,Object rec,Operation<Boolean> stock,
                        ServerLevel w,LivingEntity caster,DamageSource source,float damage,long seed){
        return GrimoireBursts.launchGraviton(list,rec,w,caster,source,damage,()->stock.call(list,rec));
    }
    @Inject(method="tickBullets",at=@At("HEAD"))
    private static void aci$dropExpired(MinecraftServer server,CallbackInfo ci){
        GrimoireBursts.sweepGravitons(ScopedGravityChantsBulletState.aci$bullets(),server);
    }
    @WrapOperation(method="tickBullets",at=@At(value="INVOKE",
        target=M+";impact("+M+"$Bullet;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;)V"),require=3)
    private static void aci$finish(@Coerce Object rec,Vec3 position,LivingEntity contacted,Operation<Void> stock){
        GrimoireBursts.travelGravity(rec,position,contacted,true,()->stock.call(rec,position,contacted));
    }
    @WrapOperation(method="tickBullets",at=@At(value="INVOKE",
        target=M+";drag("+M+"$Bullet;Lcom/github/hvnbael/trnightmare/config/ability/magic/NightmareGravityMagicConfig$GravitonBullet;)V"))
    private static void aci$drag(@Coerce Object rec,NightmareGravityMagicConfig.GravitonBullet cfg,Operation<Void> stock){
        GrimoireBursts.travelGravity(rec,null,null,false,()->stock.call(rec,cfg));
    }
    @WrapOperation(method="drag",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$onlyFoe(ServerLevel w,Class<T> entity,AABB bound,Predicate<? super T> filter,Operation<List<T>> stock){
        return GrimoireBursts.gravityTargets(w,entity,false,()->stock.call(w,entity,bound,filter));
    }
    @WrapOperation(method="drag",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private static void aci$onlyVelocity(LivingEntity t,Vec3 n,Operation<Void> stock){
        if(GrimoireBursts.gravityMove(t,n.x,n.y,n.z))stock.call(t,n);
    }
    @WrapOperation(method="drag",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;fallDistance:F",opcode=Opcodes.PUTFIELD))
    private static void aci$fall(LivingEntity t,float n,Operation<Void> stock){
        if(GrimoireBursts.gravityMarked(t))stock.call(t,n);
    }
    @WrapOperation(method="drag",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z",opcode=Opcodes.PUTFIELD))
    private static void aci$velocityFlag(LivingEntity t,boolean n,Operation<Void> stock){
        if(GrimoireBursts.gravityMarked(t))stock.call(t,n);
    }
    @WrapOperation(method="impact",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;blast(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DFLnet/minecraft/world/damagesource/DamageSource;DLjava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$blast(ServerLevel w,LivingEntity a,Vec3 p,double radius,float d,DamageSource source,
             double push,Predicate<LivingEntity> candidates,Operation<List<LivingEntity>> stock){
        return GrimoireBursts.gravitonBlast(w,a,p,radius,d,source,push,candidates,exact->stock.call(w,a,p,radius,d,source,push,exact));
    }
}
