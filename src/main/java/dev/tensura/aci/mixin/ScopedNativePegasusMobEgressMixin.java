package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeSummons;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=Mob.class,remap=false)
abstract class ScopedNativePegasusMobEgressMixin {
    @Unique private static final String SET_TARGET="setTarget(Lnet/minecraft/world/entity/LivingEntity;)V";
    @Shadow private LivingEntity target;

    @Inject(method=SET_TARGET,at=@At("HEAD"),cancellable=true,require=1)
    private void aci$beforeNeoForgeTargetEvent(LivingEntity requested,CallbackInfo cb){
        Mob self=(Mob)(Object)this;
        var f=ScopedNativePegasusTargetFrame.CURRENT.get();
        if(f!=null&&f.body==self){
            if(requested==null||requested!=f.target||f.enteredVanilla||(this.target!=null&&this.target!=f.target)||!f.ready()){cb.cancel();return;}
            f.enteredVanilla=true;
            f.priorVanilla=this.target;
        }else if(ScopedNativePegasusTargetFrame.marked(self)&&requested!=null)cb.cancel();
    }

    @WrapOperation(method=SET_TARGET,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,
        target="Lnet/minecraft/world/entity/Mob;target:Lnet/minecraft/world/entity/LivingEntity;"),require=1)
    private void aci$afterNeoForgeTargetEvent(Mob self,LivingEntity candidate,Operation<Void> stock,LivingEntity requested){
        var f=ScopedNativePegasusTargetFrame.CURRENT.get();
        if(f!=null&&f.body==self){
            if(!f.enteredVanilla||f.vanillaWritten||requested!=f.target||candidate!=f.target||this.target!=f.priorVanilla||!f.ready())return;
            stock.call(self,candidate);
            f.vanillaWritten=this.target==candidate;
        }else if(!ScopedNativePegasusTargetFrame.marked(self)||(requested==null&&candidate==null))stock.call(self,candidate);
    }

    @Inject(method="interact(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
        at=@At("HEAD"),cancellable=true,require=1)
    private void aci$noTemporaryBodyInteraction(Player player,InteractionHand hand,CallbackInfoReturnable<InteractionResult> cb){
        Entity self=(Entity)(Object)this;
        if(ScopedNativeSummons.marked(self))cb.setReturnValue(InteractionResult.FAIL);
    }

    @Inject(method="dropFromLootTable(Lnet/minecraft/world/damagesource/DamageSource;Z)V",
        at=@At("HEAD"),cancellable=true,require=1)
    private void aci$noSpawnablePegasusLoot(DamageSource cause,boolean hitByPlayer,CallbackInfo cb){
        Entity self=(Entity)(Object)this;
        if(ScopedNativeSummons.marked(self))cb.cancel();
    }
}
