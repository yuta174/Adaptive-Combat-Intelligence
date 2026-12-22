package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNightmareStances;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=ManasSkillInstance.class,remap=false)
abstract class ScopedNightmareStancesSaveMixin {
    @WrapOperation(method="serialize",require=1,at=@At(value="INVOKE",
         target="Lnet/minecraft/nbt/CompoundTag;copy()Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag aci$omitOnlyOwnedLock(CompoundTag live,Operation<CompoundTag> original){
        return ScopedNightmareStances.omitSavedOwnedLock((ManasSkillInstance)(Object)this,live,original.call(live));
    }
}
