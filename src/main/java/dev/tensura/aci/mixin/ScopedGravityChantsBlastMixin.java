package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
public abstract class ScopedGravityChantsBlastMixin {
    private static final String BLAST="blast(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DFLnet/minecraft/world/damagesource/DamageSource;DLjava/util/function/Predicate;)Ljava/util/List;";

    @WrapOperation(method=BLAST,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private static boolean aci$gravitonBlastHit(LivingEntity foe,DamageSource damage,float amount,boolean priority,Operation<Boolean> stock){
        return GrimoireBursts.gravitonHurt(foe,damage,amount,()->stock.call(foe,damage,amount,priority));
    }
    @WrapOperation(method=BLAST,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ExplosionBlasts;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$ownedGravitonKnockback(LivingEntity foe,Vec3 center,double amount,Operation<Void> stock,
        ServerLevel level,LivingEntity owner,Vec3 origin,double radius,float damage,DamageSource source,double power,Predicate<LivingEntity> filter){
        if(GrimoireBursts.gravitonPush(foe,center,amount,source))stock.call(foe,center,amount);
    }
}
