package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTennoPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=ScopedTennoPress.SKILL_PKG+"HeavenlyShiftSkill",remap=false)
public abstract class ScopedTennoShiftMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$entry(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo ci){
        if(!ScopedTennoPress.enter(a,i,key,mode,true))ci.cancel();
    }
    @WrapOperation(method="performInstantShift",at=@At(value="INVOKE",
        target="Lcom/github/b4ndithelps/tennogamenolife/ability/skill/extra/HeavenlyShiftSkill;findInstantDestination(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 aci$controlledLanding(@Coerce Object owner,LivingEntity a,Operation<Vec3> stock){
        return ScopedTennoPress.destination(a,()->stock.call(owner,a));
    }
    @WrapOperation(method="performInstantShift",at=@At(value="INVOKE",
        target="Lcom/github/b4ndithelps/tennogamenolife/ability/skill/extra/HeavenlyShiftSkill;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;DD)Z"))
    private boolean aci$measuredCharge(@Coerce Object owner,LivingEntity a,ManasSkillInstance i,double aura,double mp,Operation<Boolean> stock){
        return ScopedTennoPress.pay(a,i,0,aura,mp,true,()->stock.call(owner,a,i,aura,mp));
    }
    @WrapOperation(method="performInstantShift",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/ability/subclass/ISpatialMovement;warp(Lnet/minecraft/world/entity/LivingEntity;DDD)V"))
    private void aci$originalWarp(LivingEntity a,double x,double y,double z,Operation<Void> stock){
        ScopedTennoPress.warp(a,x,y,z,()->stock.call(a,x,y,z));
    }
    @WrapOperation(method="performInstantShift",at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"))
    private void aci$nativeCooldown(ManasSkillInstance i,int ticks,int mode,Operation<Void> stock,
                                    ManasSkillInstance slot,LivingEntity a){
        if(ScopedTennoPress.complete(a,i))stock.call(i,ticks,mode);
    }
    @WrapOperation(method="performInstantShift",at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$nativeProgress(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        if(ScopedTennoPress.complete(a,i))stock.call(i,a);
    }
}
