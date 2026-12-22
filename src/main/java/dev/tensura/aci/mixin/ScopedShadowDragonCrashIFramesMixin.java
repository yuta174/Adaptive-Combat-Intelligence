package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedShadowDragonCrash;
import dev.tensura.aci.ScopedShadowSacredGrief;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets="io.github.manasmods.tensura.damage.TensuraDamageHelper",remap=false)
abstract class ScopedShadowDragonCrashIFramesMixin {
    @WrapOperation(method="hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z",
        at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I"),require=2)
    private static void aci$ownedImpactIFrames(Entity subject,int ticks,Operation<Void> stock,Entity target,
        DamageSource first,float a,DamageSource second,float b){
        if(ScopedShadowDragonCrash.iframe(subject,ticks,first,second)&&ScopedShadowSacredGrief.iframe(subject,ticks,first,second))stock.call(subject,ticks);
    }
}
