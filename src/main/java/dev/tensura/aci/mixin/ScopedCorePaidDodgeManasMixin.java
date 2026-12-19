package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCorePaidDodge;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=ManasSkillInstance.class,remap=false)
abstract class ScopedCorePaidDodgeManasMixin implements ScopedCorePaidDodge.SavedGuard {
    @WrapOperation(method="serialize",require=1,at=@At(value="INVOKE",
         target="Lnet/minecraft/nbt/CompoundTag;putBoolean(Ljava/lang/String;Z)V"))
    private void aci$noBorrowedToggleSave(CompoundTag tag,String k,boolean value,Operation<Void> stock){
        stock.call(tag,k,ScopedCorePaidDodge.serialized((ManasSkillInstance)(Object)this,k,value));
    }
    @Inject(method="deserialize",at=@At("HEAD"),require=1)
    private void aci$foreignNbtToggle(CompoundTag tag,CallbackInfo ci){
        ScopedCorePaidDodge.beforeDeserialize((ManasSkillInstance)(Object)this);
    }
}
