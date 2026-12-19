package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.fire.lava.LavaMagic;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets=GrimoireBursts.LAVA+"ChantedLavaMagic",remap=false)
public abstract class GrimoireLavaReleaseMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$verifyDebit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
        return dev.tensura.aci.ScopedLavaAssault.debit(a,i,m,()->GrimoireBursts.debit(a,i,m,()->stock.call(a,i,m)));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/fire/lava/ChantedLavaMagic;cast(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private void aci$nativeField(@Coerce Object magic,ServerLevel w,ManasSkillInstance i,LivingEntity a,int m,Operation<Void> stock){
        dev.tensura.aci.ScopedLavaAssault.cast(w,i,a,m,()->GrimoireBursts.body(w,i,a,m,()->stock.call(magic,w,i,a,m)));
    }
}
