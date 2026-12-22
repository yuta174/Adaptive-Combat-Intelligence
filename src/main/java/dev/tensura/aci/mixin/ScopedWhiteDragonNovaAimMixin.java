package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets=GrimoireBursts.WHITE+"WhiteDragonHolyNovaMagic",remap=false)
public abstract class ScopedWhiteDragonNovaAimMixin {
    @WrapOperation(method={"canStart","cast"},at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/wood/WoodMagic;aimTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"),require=2)
    private LivingEntity aci$originalLook(LivingEntity caster,double range,Operation<LivingEntity> stock){
        return GrimoireBursts.whiteNovaAim(caster,range,()->stock.call(caster,range));
    }
}
