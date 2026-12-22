package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.shadow.dragon.ShadowDragonMagic;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets=GrimoireBursts.SHADOW_DRAGON+"ShadowDragonSacredGriefMagic",remap=false)
abstract class ScopedShadowSacredGriefInputMixin {
    @WrapOperation(method={"canStart","cast"},at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/wood/WoodMagic;aimTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"),require=2)
    private LivingEntity aci$onlyOriginal(LivingEntity a,double reach,Operation<LivingEntity> stock){
        return GrimoireBursts.darkGriefAim(a,reach,()->stock.call(a,reach));
    }
    @WrapOperation(method="cast",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/shadow/dragon/ShadowDragonMagic;startGrief(Lnet/minecraft/server/level/ServerLevel;Lcom/github/hvnbael/trnightmare/ability/magic/shadow/dragon/ShadowDragonMagic$Cast;Lnet/minecraft/world/entity/LivingEntity;FFJ)Z"))
    private boolean aci$ownNativeScope(ServerLevel w,ShadowDragonMagic.Cast c,LivingEntity t,float d,float fin,long seed,Operation<Boolean> stock){
        return GrimoireBursts.darkGriefStart(w,c,t,d,fin,seed,()->stock.call(w,c,t,d,fin,seed));
    }
}
