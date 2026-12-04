package dev.tensura.aci.mixin;

import java.util.List;
import com.github.hvnbael.trnightmare.ability.magic.maker.MakeElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmaresGeysers;
import dev.tensura.aci.NightmaresRamparts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets=NightmaresGeysers.FORMS,remap=false)
public abstract class NightmaresRampartMixin {
    @WrapOperation(method="startRampart",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$rememberRampart(List<?> all,Object record,Operation<Boolean> original,
                                              ServerLevel level,LivingEntity caster,MakeElement element){
        boolean found=original.call(all,record);
        if(found)NightmaresRamparts.created(caster,record);
        return found;
    }

    @WrapOperation(method="tickRamparts",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/maker/MakerForms$Rampart;until()J"))
    private static long aci$expireRampart(@Coerce Object r,Operation<Long> original){
        return NightmaresRamparts.active(r)?original.call(r):Long.MIN_VALUE;
    }

    @Inject(method="lambda$tickRamparts$6",at=@At("HEAD"),cancellable=true)
    private static void aci$projectileFilter(@Coerce Object r,Projectile projectile,CallbackInfoReturnable<Boolean> cir){
        if(!NightmaresRamparts.allowProjectile(r,projectile))cir.setReturnValue(false);
    }

    @Inject(method="lambda$tickRamparts$7",at=@At("HEAD"),cancellable=true)
    private static void aci$pushFilter(@Coerce Object r,LivingEntity target,CallbackInfoReturnable<Boolean> cir){
        if(!NightmaresRamparts.allowPush(r))cir.setReturnValue(false);
    }
}
