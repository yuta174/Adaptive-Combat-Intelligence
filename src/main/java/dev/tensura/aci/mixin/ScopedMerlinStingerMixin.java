package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.github.hvnbael.trnightmare.ability.magic.merlin.MerlinElement;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.Magic;
import dev.tensura.aci.ScopedMerlinPress;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets=ScopedMerlinPress.P+"ShockStingerMagic",remap=false)
public abstract class ScopedMerlinStingerMixin {
    @WrapOperation(method="echo",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/merlin/ShockStingerMagic;nearestTo(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DLjava/util/Set;)Lnet/minecraft/world/entity/LivingEntity;"),require=2)
    private LivingEntity aci$noCollateral(ServerLevel w,LivingEntity a,Vec3 center,double r,Set<?> ignore,Operation<LivingEntity> stock){
        return ScopedMerlinPress.nextShock(a,()->stock.call(w,a,center,r,ignore));
    }
    @WrapOperation(method="echo",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/merlin/MerlinMagicHelper;hurt(Lio/github/manasmods/tensura/ability/magic/Magic;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lcom/github/hvnbael/trnightmare/ability/magic/merlin/MerlinElement;FF)Z"))
    private boolean aci$stingerHit(Magic m,ManasSkillInstance i,LivingEntity a,LivingEntity t,MerlinElement e,float n,float share,Operation<Boolean> stock){
        return ScopedMerlinPress.harm(m,i,a,t,e,n,share,()->stock.call(m,i,a,t,e,n,share));
    }
    @WrapOperation(method="echo",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$nativeStun(LivingEntity t,MobEffectInstance e,Entity a,Operation<Boolean> stock){
        return ScopedMerlinPress.effect(t,e,a)&&stock.call(t,e,a);
    }
}
