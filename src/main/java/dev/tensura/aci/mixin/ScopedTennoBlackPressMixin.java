package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTennoPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=ScopedTennoPress.SKILL_PKG+"BlackArrowSkill",remap=false)
public abstract class ScopedTennoBlackPressMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$entry(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo ci){
        if(!ScopedTennoPress.enter(a,i,key,mode,false))ci.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lcom/github/b4ndithelps/tennogamenolife/ability/skill/extra/BlackArrowSkill;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IF)Z"))
    private boolean aci$measuredCharge(@Coerce Object owner,LivingEntity a,ManasSkillInstance i,int mode,float scale,Operation<Boolean> stock){
        return ScopedTennoPress.pay(a,i,mode,scale,2000,false,()->stock.call(owner,a,i,mode,scale));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$ownedShot(ServerLevel w,Entity shot,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ScopedTennoPress.admit(w,shot,a,()->stock.call(w,shot));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$nativeProgress(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        if(ScopedTennoPress.complete(a,i))stock.call(i,a);
    }
}
