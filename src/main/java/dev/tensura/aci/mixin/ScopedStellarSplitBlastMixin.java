package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import java.util.List;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
public abstract class ScopedStellarSplitBlastMixin {
    @WrapOperation(method="blast(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DFLnet/minecraft/world/damagesource/DamageSource;DLjava/util/function/Predicate;)Ljava/util/List;",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private static boolean aci$scopedBlastDamage(LivingEntity t,DamageSource d,float damage,boolean reset,Operation<Boolean> stock){
        return GrimoireBursts.stellarHurt(t,d,damage,()->stock.call(t,d,damage,reset));
    }
    @WrapOperation(method="blast(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DFLnet/minecraft/world/damagesource/DamageSource;DLjava/util/function/Predicate;)Ljava/util/List;",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ExplosionBlasts;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$scopedBlastPush(LivingEntity t,Vec3 p,double strength,Operation<Void> stock,
                                          ServerLevel w,LivingEntity a,Vec3 center,double r,float damage,DamageSource d,double k,
                                          Predicate<LivingEntity> check){
        if(!GrimoireBursts.stellarBlast(a,d)||GrimoireBursts.stellarWrite(t))stock.call(t,p,strength);
    }
}
