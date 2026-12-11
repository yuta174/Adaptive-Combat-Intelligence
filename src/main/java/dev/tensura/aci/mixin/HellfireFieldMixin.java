package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedFields;
import io.github.manasmods.tensura.entity.magic.field.Hellfire;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=Hellfire.class,remap=false)
public abstract class HellfireFieldMixin {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$discardOrphan(CallbackInfo ci){
        if(ScopedFields.discardOrphan((Hellfire)(Object)this))ci.cancel();
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private void aci$onePulseCue(Level level,Player except,double x,double y,double z,SoundEvent cue,
                               SoundSource channel,float volume,float pitch,Operation<Void> original){
        if(ScopedFields.fieldSound((Hellfire)(Object)this))
            original.call(level,except,x,y,z,cue,channel,volume,pitch);
    }
    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setRemainingFireTicks(I)V"))
    private void aci$guardBurn(LivingEntity target,int duration,Operation<Void> original){
        var field=(Hellfire)(Object)this;
        if(!ScopedFields.allow(field,target))return;
        int before=target.getRemainingFireTicks();
        original.call(target,duration);
        ScopedFields.recordBurn(field,target,before);
    }
}
