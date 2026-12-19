package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeCleaves;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.shield.ShieldEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import java.util.List;
import java.util.function.Predicate;

@Pseudo @Mixin(targets={ScopedNativeCleaves.DARK_SLASH,ScopedNativeCleaves.REALITY_SLASH},remap=false)
abstract class ScopedNativeCleavesQueryMixin implements ScopedNativeCleaves.Woven {
    @WrapOperation(method="cast",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$original(ServerLevel w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> op,
                                                   ServerLevel level,ManasSkillInstance i,LivingEntity a,int mode){
        return ScopedNativeCleaves.recipients(w,a,i,mode,type,box,p,q->op.call(w,type,box,q));
    }
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/dark/DarknessMagic;cutShield(Lnet/minecraft/server/level/ServerLevel;Lio/github/manasmods/tensura/entity/magic/shield/ShieldEntity;)V"))
    private void aci$neverDiscardForeignShield(ServerLevel w,ShieldEntity b,Operation<Void> op,ServerLevel level,ManasSkillInstance i,LivingEntity a,int mode){
        if(ScopedNativeCleaves.noShieldCut(a))op.call(w,b);
    }
}
