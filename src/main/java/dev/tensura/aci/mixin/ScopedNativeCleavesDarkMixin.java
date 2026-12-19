package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeCleaves;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedNativeCleaves.DARK_SLASH,remap=false)
abstract class ScopedNativeCleavesDarkMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/dark/DarknessMagic;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$primary(LivingEntity t,DamageSource d,float n,Operation<Boolean> op,ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode){
        return ScopedNativeCleaves.strike(a,t,d,n)&&op.call(t,d,n);
    }
}
