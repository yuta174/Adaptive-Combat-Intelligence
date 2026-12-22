package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedGoldDevil;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo @Mixin(targets="io.github.manasmods.tensura.damage.TensuraDamageHelper",remap=false)
abstract class ScopedGoldDevilComponentsMixin {
    @WrapOperation(method="hurtDouble",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=3)
    private static boolean aci$scopeComponent(Entity t,DamageSource d,float damage,Operation<Boolean> stock){
        return ScopedGoldDevil.component(t,d)&&stock.call(t,d,damage);
    }
    @Inject(method="hurtDouble",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I",
        opcode=Opcodes.PUTFIELD,ordinal=0),cancellable=true,require=1)
    private static void aci$scopeReset(Entity t,DamageSource a,float x,DamageSource b,float y,CallbackInfoReturnable<Boolean> ci){
        if(!ScopedGoldDevil.component(t,a))ci.setReturnValue(true);
    }
    @Inject(method="hurtDouble",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/Entity;invulnerableTime:I",
        opcode=Opcodes.PUTFIELD,ordinal=1),cancellable=true,require=1)
    private static void aci$scopeTailReset(Entity t,DamageSource a,float x,DamageSource b,float y,CallbackInfoReturnable<Boolean> ci){
        if(!ScopedGoldDevil.component(t,a))ci.setReturnValue(true);
    }
}
