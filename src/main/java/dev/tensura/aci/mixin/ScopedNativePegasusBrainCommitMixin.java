package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="net.tslat.smartbrainlib.util.BrainUtils",remap=false)
abstract class ScopedNativePegasusBrainCommitMixin {
    @WrapOperation(method="setTargetOfEntity(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V",
        at=@At(value="INVOKE",target="Lnet/tslat/smartbrainlib/util/BrainUtils;setMemory(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;)V"),require=1)
    private static void aci$afterBothNativeTargetEvents(LivingEntity self,MemoryModuleType<?> type,Object target,Operation<Void> stock){
        var f=ScopedNativePegasusTargetFrame.CURRENT.get();
        if(f!=null&&f.body==self){
            if(type!=MemoryModuleType.ATTACK_TARGET||target!=f.target||!f.vanillaWritten||f.brainWritten||!f.ready())return;
            stock.call(self,type,target);
            f.brainWritten=true;
        }else if(!ScopedNativePegasusTargetFrame.marked(self))stock.call(self,type,target);
    }
}
