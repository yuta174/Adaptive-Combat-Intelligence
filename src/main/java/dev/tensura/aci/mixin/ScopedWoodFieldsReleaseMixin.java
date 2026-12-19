package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedWoodFields;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
@Pseudo @Mixin(targets=ScopedWoodFields.MISC+"AbstractWoodMagic",remap=false)
abstract class ScopedWoodFieldsReleaseMixin {
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$pay(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> original){
        return ScopedWoodFields.debit(a,i,m,()->original.call(a,i,m));
    }
    @WrapOperation(method="onRelease",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/wood/AbstractWoodMagic;cast(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;I)Z"))
    private boolean aci$cast(@Coerce Object caller,ServerLevel w,ManasSkillInstance i,LivingEntity a,int m,Operation<Boolean> original){
        return ScopedWoodFields.enter(w,a,i,m,()->original.call(caller,w,i,a,m));
    }
}
