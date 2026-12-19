package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedAuraBullet;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets={ScopedAuraBullet.BASE,ScopedAuraBullet.MAX},remap=false)
public abstract class ScopedAuraBulletReleaseMixin {
    @WrapOperation(method="shootBullet",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IF)Z"))
    private boolean aci$nativeTierCost(LivingEntity a,ManasSkillInstance i,int mode,float tier,Operation<Boolean> stock){
        return ScopedAuraBullet.debit(a,i,mode,tier,()->stock.call(a,i,mode,tier));
    }
}
