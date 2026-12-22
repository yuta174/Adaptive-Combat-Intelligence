package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedConcentrator;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.storage.ep.IExistence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedConcentrator.TYPE,remap=false)
public abstract class ScopedConcentratorMixin implements ScopedConcentrator.Woven {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;";
    private static final String EP="Lio/github/manasmods/tensura/storage/ep/IExistence;";
    private static final String TICK="onTick("+I+L+")V", REGEN="regenerate("+I+L+"Z)V";

    @WrapMethod(method=TICK)
    private void aci$ownedNaturalPulse(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        ScopedConcentrator.body(i,a,()->stock.call(i,a));
    }
    @WrapOperation(method=TICK,require=1,at=@At(value="INVOKE",target=I+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag aci$observeNativeHandled(ManasSkillInstance i,Operation<CompoundTag> stock){
        return ScopedConcentrator.handled(i,()->stock.call(i));
    }
    @WrapOperation(method=REGEN,require=1,at=@At(value="INVOKE",target=EP+"setMagicule(D)V"))
    private static void aci$exactNativeReserve(IExistence ep,double value,Operation<Void> stock,
                                              ManasSkillInstance i,LivingEntity a,boolean handled){
        ScopedConcentrator.credit(ep,value,i,a,handled,()->stock.call(ep,value));
    }
    @WrapOperation(method=REGEN,require=1,at=@At(value="INVOKE",target=EP+"markDirty()V"))
    private static void aci$noUnownedExistenceSignal(IExistence ep,Operation<Void> stock,
                                                   ManasSkillInstance i,LivingEntity a,boolean handled){
        ScopedConcentrator.dirty(ep,i,a,()->stock.call(ep));
    }
}
