package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.OrcStockCorrosion;
import io.github.manasmods.tensura.entity.monster.OrcLordEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=OrcLordEntity.class,remap=false)
abstract class OrcStockCorrosionMixin {
    @WrapMethod(method="doHurtTarget(Lnet/minecraft/world/entity/Entity;)Z")
    private boolean aci$scopeNativeStarvedStrike(Entity victim,Operation<Boolean> original){
        return OrcStockCorrosion.strike((OrcLordEntity)(Object)this,victim,()->original.call(victim));
    }
}
