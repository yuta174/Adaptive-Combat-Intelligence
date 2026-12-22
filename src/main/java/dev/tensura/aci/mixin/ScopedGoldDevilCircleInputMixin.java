package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedGoldDevil;
import dev.tensura.aci.ScopedGoldDevilCharge;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo @Mixin(targets=ScopedGoldDevil.PKG+"ArcaneSlayerMagicBase",remap=false)
abstract class ScopedGoldDevilCircleInputMixin {
    @WrapMethod(method="chantCircle")
    private void aci$nativeGoldCircle(ManasSkillInstance i,LivingEntity a,int mode,float size,Operation<Void> stock){
        ScopedGoldDevilCharge.castCircle(a,i,mode,()->stock.call(i,a,mode,size));
    }
}
