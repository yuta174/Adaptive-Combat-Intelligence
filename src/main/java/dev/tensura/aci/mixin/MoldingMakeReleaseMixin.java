package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.maker.MakeMagic;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedMoldings;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.maker.MakeMagic",remap=false)
abstract class MoldingMakeReleaseMixin {
    @WrapMethod(method="onRelease")
    private void aci$once(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,Operation<Void> stock){
        ScopedMoldings.enter((MakeMagic)(Object)this,a,i,mode,()->dev.tensura.aci.ScopedIceEagles.enter((MakeMagic)(Object)this,a,i,ticks,key,mode,()->dev.tensura.aci.ScopedLegacyIceDragon.enter((MakeMagic)(Object)this,a,i,ticks,key,mode,()->stock.call(i,a,ticks,key,mode))));
    }
    @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ScopedMoldings.debit(a,i,mode,()->dev.tensura.aci.ScopedIceEagles.debit(a,i,mode,()->dev.tensura.aci.ScopedLegacyIceDragon.debit(a,i,mode,()->stock.call(a,i,mode))));
    }
}
