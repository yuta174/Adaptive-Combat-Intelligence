package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedLavaAssault;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.SplitMagicDamage",remap=false)
abstract class ScopedLavaAssaultSplit {
    @WrapOperation(method="hurt(Lio/github/manasmods/tensura/ability/magic/Magic;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;ILnet/minecraft/world/entity/Entity;Lnet/minecraft/resources/ResourceKey;FF)Z",
        require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$scopeRealComponents(Entity t,DamageSource a,float p,DamageSource b,float q,Operation<Boolean> stock){
        return ScopedLavaAssault.split(t,b,a,()->stock.call(t,a,p,b,q));
    }
}
