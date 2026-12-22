package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedFireWalls;
import io.github.manasmods.tensura.entity.magic.spike.SpikeEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(value=SpikeEntity.class,remap=false)
abstract class ScopedFireWallContactMixin {
    @WrapMethod(method="dealContactDamage")
    private boolean aci$one( Entity t,float amount,Operation<Boolean> nativeDamage){
        return ScopedFireWalls.contact((SpikeEntity)(Object)this,t,()->nativeDamage.call(t,amount));
    }
    @WrapOperation(method={"hitEntityOnContact","doRangedDamage"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;setRemainingFireTicks(I)V"),require=2)
    private void aci$burn(Entity t,int ticks,Operation<Void> nativeBurn){
        if(ScopedFireWalls.allow((SpikeEntity)(Object)this,t))nativeBurn.call(t,ticks);
    }
    @WrapOperation(method="hitEntityOnContact",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/spike/SpikeEntity;pushOnContact(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$push(SpikeEntity p,Entity t,Operation<Boolean> nativePush){
        return ScopedFireWalls.allow(p,t)&&nativePush.call(p,t);
    }
    @WrapOperation(method="doExtendingEffect",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void aci$lift(Entity t,MoverType mode,Vec3 travel,Operation<Void> nativeMove){
        if(ScopedFireWalls.allow((SpikeEntity)(Object)this,t))nativeMove.call(t,mode,travel);
    }
}
