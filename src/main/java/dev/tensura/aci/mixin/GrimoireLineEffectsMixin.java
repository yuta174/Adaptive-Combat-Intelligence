package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedCometAzur;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells",remap=false)
public abstract class GrimoireLineEffectsMixin {
    @WrapOperation(method="beam",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$cometQuery(ServerLevel w,Class<T> t,AABB bounds,Predicate<? super T> p,Operation<List<T>> call,
            ServerLevel beamWorld,LivingEntity caster,Vec3 origin,Vec3 end,double width,boolean piercing,DamageSource source,float damage){
        return ScopedCometAzur.select(w,t,p,caster,source,next->call.call(w,t,bounds,next));
    }
    @WrapOperation(method="beam",
        at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private static void aci$originalOnly(LivingEntity target,DamageSource d,float damage,Operation<Void> nativeStrike){
        ScopedCometAzur.strike(target,d,damage,()->GrimoireBursts.lineStrike(target,d,damage,()->nativeStrike.call(target,d,damage)));
    }
}
