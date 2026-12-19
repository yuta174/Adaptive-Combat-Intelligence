package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedDragonLightning;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=ScopedDragonLightning.DARK,remap=false)
abstract class ScopedDragonLightningMixin implements ScopedDragonLightning.Hook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$scope(ManasSkillInstance i,LivingEntity a,int k,int m,CallbackInfo cb){
        if(!ScopedDragonLightning.enter(a,i,k,m))cb.cancel();
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return ScopedDragonLightning.debit(a,i,mode,()->original.call(a,i,mode));
    }
    @WrapOperation(method="beam",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$target(ServerLevel w,Class<T> type,AABB b,Predicate<? super T> pred,Operation<List<T>> original,ServerLevel world,ManasSkillInstance i,LivingEntity a,int mode){
        return ScopedDragonLightning.targets(w,a,b,type,pred,p->original.call(w,type,b,p));
    }
    @WrapOperation(method="beam",require=1,at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I",opcode=Opcodes.PUTFIELD))
    private void aci$reset(LivingEntity t,int n,Operation<Void> original,ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode){
        ScopedDragonLightning.reset(a,t,n,()->original.call(t,n));
    }
    @WrapOperation(method="beam",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$hurt(LivingEntity t,DamageSource d,float n,Operation<Boolean> original,ServerLevel w,ManasSkillInstance i,LivingEntity a,int mode){
        return ScopedDragonLightning.damage(a,t,d,n,()->original.call(t,d,n));
    }
    @WrapOperation(method="beam",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/skill/ultimate/TrueDragonGrief;allowed(Lnet/minecraft/world/level/Level;)Z"))
    private boolean aci$terrain(Level w,Operation<Boolean> original,ServerLevel world,ManasSkillInstance i,LivingEntity a,int mode){
        return ScopedDragonLightning.terrain(a,w,()->original.call(w));
    }
}
