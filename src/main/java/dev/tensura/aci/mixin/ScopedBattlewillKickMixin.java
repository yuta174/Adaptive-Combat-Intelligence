package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedBattlewill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=ScopedBattlewill.PKG+"EarthshatterKickArt",remap=false)
public abstract class ScopedBattlewillKickMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$entry(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo ci){
        if(!ScopedBattlewill.enter(a,i,key,mode,ScopedBattlewill.KICK))ci.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeCost(LivingEntity a,ManasSkillInstance s,int mode,Operation<Boolean> stock){
        return ScopedBattlewill.debit(a,s,mode,150,0,()->stock.call(a,s,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<LivingEntity> aci$range(Level w,Class<LivingEntity> type,AABB box,Predicate<LivingEntity> condition,Operation<List<LivingEntity>> stock,
                               ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ScopedBattlewill.neighbors(a,type,()->stock.call(w,type,box,condition));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$hit(LivingEntity t,DamageSource d,float hit,Operation<Boolean> stock,
                           ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ScopedBattlewill.hit(a,t,d,hit,()->stock.call(t,d,hit));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/ability/SkillHelper;knockBack(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private void aci$push(LivingEntity a,LivingEntity t,float force,Operation<Void> stock){
        if(ScopedBattlewill.knock(a,t,force))stock.call(a,t,force);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/world/TensuraGameRules;canSkillGrief(Lnet/minecraft/world/level/Level;)Z"))
    private boolean aci$neverLaunchTerrain(Level w,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a,int key,int mode){
        return ScopedBattlewill.allowNativeGrief(a,()->stock.call(w));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$progress(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        if(ScopedBattlewill.mastery(a,i))stock.call(i,a);
    }
}
