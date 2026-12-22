package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.BlackLightningPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import dev.tensura.aci.MysticLightningRoutes;
import org.spongepowered.asm.mixin.Pseudo;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo @Mixin(targets=MysticLightningRoutes.N,remap=false)
abstract class MysticDissonancePressMixin implements MysticLightningRoutes.Hook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$claim(ManasSkillInstance skill,LivingEntity actor,int key,int mode,CallbackInfo ci){
        if(!BlackLightningPress.claim(actor,skill,key,mode))ci.cancel();
    }

    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity caster,ManasSkillInstance instance,int onMode,Operation<Boolean> original,
                              ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(BlackLightningPress.scoped(actor)&&(caster!=actor||instance!=skill||onMode!=mode))return true;
        return BlackLightningPress.debit(actor,skill,key,mode,()->original.call(caster,instance,onMode));
    }

    @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends LivingEntity> List<T> aci$area(Level w,Class<T> type,AABB box,Predicate<? super T> each,
            Operation<List<T>> original,ManasSkillInstance i,LivingEntity a,int k,int m){
        return BlackLightningPress.areaSelect(a,i,k,m,type,box,each,p->original.call(w,type,box,p));
    }

    @WrapOperation(method="onPressed",require=2,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$insert(Level level,Entity entity,Operation<Boolean> original,
                               ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        return BlackLightningPress.spawn(level,entity,actor,skill,key,mode,()->original.call(level,entity));
    }

}
