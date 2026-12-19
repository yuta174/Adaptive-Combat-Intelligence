package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedSlothRest;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.unique.SlothSkill;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=SlothSkill.class,remap=false)
abstract class ScopedCoreSlothRestMixin implements ScopedSlothRest.Bound {
    @WrapMethod(method="onPressed")
    private void aci$rest(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> original){
        ScopedSlothRest.dispatch(i,a,key,mode,()->original.call(i,a,key,mode));
    }
    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<?> aci$roster(Level w,Class<?> type,AABB box,Predicate<?> filter,Operation<List<?>> original,
                              ManasSkillInstance i,LivingEntity a,int key,int mode){
        var nativeList=original.call(w,type,box,filter);
        return mode==3?ScopedSlothRest.roster(a,nativeList):nativeList;
    }
    @WrapMethod(method="onHeld")
    private boolean aci$noStore(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> original){
        return ScopedSlothRest.mayHold(a)&&original.call(i,a,tick,mode);
    }
}
