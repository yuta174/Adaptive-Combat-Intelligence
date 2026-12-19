package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.XzsHeatBlade;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets=XzsHeatBlade.FX,remap=false)
abstract class XzsHeatBladeFxMixin implements XzsHeatBlade.BladeHook {
    private static final String BLADE="Lcom/maxime/infernoskills/server/UniqueAttacks$BladeServer;";
    @WrapMethod(method="tick")
    private boolean aci$tick(Operation<Boolean> op){return XzsHeatBlade.tick(this,()->op.call());}
    @WrapMethod(method="cut")
    private void aci$noTerrain(BlockPos p,Operation<Void> op){if(XzsHeatBlade.terrain(this))op.call(p);}
    @WrapOperation(method="tick",at=@At(value="INVOKE",target=BLADE+"enemiesIn(Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<LivingEntity> aci$original(@Coerce Object fx,AABB bounds,Operation<List<LivingEntity>> op){
        return XzsHeatBlade.select(fx,bounds,()->op.call(fx,bounds));
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target=BLADE+"burn(Lnet/minecraft/world/entity/LivingEntity;FI)Z"))
    private boolean aci$burn(@Coerce Object fx,LivingEntity t,float n,int seconds,Operation<Boolean> op){
        return XzsHeatBlade.contact(fx,t,n,seconds)&&op.call(fx,t,n,seconds);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private void aci$push(LivingEntity t,double x,double y,double z,Operation<Void> op){
        if(XzsHeatBlade.shove(this,t,x,y,z))op.call(t,x,y,z);
    }
    @WrapOperation(method="tick",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z"))
    private void aci$syncVelocity(LivingEntity t,boolean b,Operation<Void> op){
        if(XzsHeatBlade.shoveMark(this,t))op.call(t,b);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lcom/maxime/infernoskills/architect/WardGuard;strike(Lcom/maxime/infernoskills/architect/WardGuard$Hit;F)V"))
    private void aci$foreignWard(@Coerce Object ward,float amount,Operation<Void> op){
        if(XzsHeatBlade.terrain(this))op.call(ward,amount);
    }
}
