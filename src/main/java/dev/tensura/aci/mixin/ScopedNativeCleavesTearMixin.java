package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeCleaves;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo @Mixin(targets=ScopedNativeCleaves.TOMB,remap=false)
abstract class ScopedNativeCleavesTearMixin {
    @WrapOperation(method="openTear",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$bindNativeTear(List<Object> list,Object item,Operation<Boolean> op,ServerLevel w,LivingEntity a,Vec3 start,Vec3 end,DamageSource d,float n,int delay,int duration){
        return ScopedNativeCleaves.queue(item,w,a,start,end,d,n,delay,duration,()->op.call(list,item));
    }
    @WrapOperation(method="tickTears",at=@At(value="FIELD",opcode=Opcodes.GETFIELD,target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb$Tear;expires:J"))
    private static long aci$pruneLostTear(@Coerce Object tear,Operation<Long> op){
        return ScopedNativeCleaves.expiry(tear,op.call(tear),ScopedNativeCleavesTearState.aci$clock());
    }
    @Inject(method="lambda$tickTears$6",at=@At("HEAD"),cancellable=true)
    private static void aci$chosenOnly(@Coerce Object tear,LivingEntity victim,CallbackInfoReturnable<Boolean> ci){
        if(!ScopedNativeCleaves.originalTearVictim(tear,victim))ci.setReturnValue(false);
    }
    @WrapOperation(method="tickTears",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private static void aci$retainOriginalTear(LivingEntity t,DamageSource d,float n,Operation<Void> op){
        if(ScopedNativeCleaves.tearStrike(t,d,n))op.call(t,d,n);
    }
}
