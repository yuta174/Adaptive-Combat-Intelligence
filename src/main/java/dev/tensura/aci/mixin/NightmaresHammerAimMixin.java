package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.maker.MakerMagic;
import dev.tensura.aci.NightmaresHammers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets=NightmaresHammers.TYPE,remap=false)
public abstract class NightmaresHammerAimMixin {
    @Redirect(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerMagic;aimPoint(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 aci$anchor(ServerLevel level,LivingEntity caster,double range){
        Vec3 fixed=NightmaresHammers.anchor(caster);
        return fixed==null?MakerMagic.aimPoint(level,caster,range):fixed;
    }
}
