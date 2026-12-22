package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo @Mixin(targets=GrimoireBursts.TOMB+"ChainDragonLightningMagic",remap=false)
public abstract class GrimoireTombChainMixin {
    @WrapOperation(method="jump",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private static void aci$firstStrike(LivingEntity t,DamageSource source,float n,Operation<Void> stock){
        GrimoireBursts.tombStrike(t,source,n,()->stock.call(t,source,n));
    }
    @WrapOperation(method="jump",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$noCollateral(ServerLevel w,Class<T> type,AABB b,Predicate<? super T> filter,Operation<List<T>> stock,
            ServerLevel originalWorld,LivingEntity caster,DamageSource cause,Vec3 origin,LivingEntity initial,
            float damage,int remaining,java.util.Set<?> seen,long seed,@Coerce Object config){
        return GrimoireBursts.tombChainTail(w,caster,cause,()->stock.call(w,type,b,filter));
    }
}
