package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets=GrimoireBursts.VOID+"VoidMagic",remap=false)
public abstract class ScopedVoidMagicReleaseMixin {
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
        return GrimoireBursts.debit(a,i,m,()->stock.call(a,i,m));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/voidmagic/VoidMagic;cast(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;IZ)Z"))
    private boolean aci$body(@Coerce Object magic,ServerLevel w,ManasSkillInstance i,LivingEntity a,int m,boolean mastered,Operation<Boolean> stock){
        return GrimoireBursts.voidCast(w,i,a,m,()->stock.call(magic,w,i,a,m,mastered));
    }
}
