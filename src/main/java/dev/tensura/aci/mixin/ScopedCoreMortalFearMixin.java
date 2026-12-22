package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.OriginsHeldFields;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.entity.EntityTypeTest;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=OriginsHeldFields.BASE_MORTAL,remap=false)
abstract class ScopedCoreMortalFearMixin implements OriginsHeldFields.ScopedSkill {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        if(OriginsHeldFields.canPress(a,i,mode))original.call(i,a,key,mode);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$held(ManasSkillInstance i,LivingEntity a,int duration,int mode,Operation<Boolean> original){
        return OriginsHeldFields.enterHold(a,i,duration,mode)&&original.call(i,a,duration,mode);
    }
    @WrapMethod(method="onRelease")
    private void aci$release(ManasSkillInstance i,LivingEntity a,int duration,int key,int mode,Operation<Void> original){
        if(!OriginsHeldFields.enterRelease(a,i,mode))return;
        original.call(i,a,duration,key,mode);
        OriginsHeldFields.observeRelease(a,i,mode);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$requireSelfPath(ServerLevel w,EntityTypeTest<Entity,T> type,Predicate<? super T> predicate,Operation<List<T>> op,
            ManasSkillInstance i,LivingEntity a,int duration,int mode){
        return OriginsHeldFields.mortalRoster(a,i,duration,mode,op.call(w,type,predicate));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$tickZeroPayment(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return OriginsHeldFields.payment(a,i,mode,false,()->original.call(a,i,mode));
    }
}