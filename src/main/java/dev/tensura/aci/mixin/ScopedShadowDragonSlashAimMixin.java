package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets=GrimoireBursts.SHADOW_DRAGON+"ShadowDragonSlashMagic",remap=false)
public abstract class ScopedShadowDragonSlashAimMixin {
    @WrapOperation(method={"canStart","cast"},at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/wood/WoodMagic;aimTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"),require=2)
    private LivingEntity aci$onlyOriginal(LivingEntity a,double r,Operation<LivingEntity> orig){
        return GrimoireBursts.darkSlashAim(a,r,()->orig.call(a,r));
    }
}
