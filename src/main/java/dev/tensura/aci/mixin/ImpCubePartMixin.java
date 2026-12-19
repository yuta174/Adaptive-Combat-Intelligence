package dev.tensura.aci.mixin;
import dev.tensura.aci.ShadowImpCube;
import dev.tensura.aci.ScopedCoreCube;
import dev.tensura.aci.ShizuArrowBarrier;
import io.github.manasmods.tensura.entity.template.TensuraPartEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=TensuraPartEntity.class,remap=false)
abstract class ImpCubePartMixin {
    @Inject(method={"isPickable","isAttackable"},at=@At("HEAD"),cancellable=true)
    private void aci$noPhysicalFace(CallbackInfoReturnable<Boolean> c){
        var e=((TensuraPartEntity)(Object)this).getParent();
        if(e!=null&&(ShadowImpCube.marked(e)||ScopedCoreCube.marked(e)||ShizuArrowBarrier.marked(e)))c.setReturnValue(false);
    }
}
