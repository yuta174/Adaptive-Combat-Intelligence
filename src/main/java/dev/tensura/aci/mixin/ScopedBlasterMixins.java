package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedBlasterPress;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.ability.TensuraSkill;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Consumer;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.github.hvnbael.trnightmare.ability.skill.unique.karma.GasterBlasters.Spec;

public final class ScopedBlasterMixins {
    @Pseudo @Mixin(targets={ScopedBlasterPress.PKG+"unique.ChromasSkill",ScopedBlasterPress.PKG+"ultimate.PeliosSkill",
            ScopedBlasterPress.PKG+"unique.KarmaSkill",ScopedBlasterPress.PKG+"ultimate.MaatSkill"},remap=false)
    abstract static class Provider implements ScopedBlasterPress.Woven {
        @Inject(method="onPressed",at=@At("HEAD"),require=1)
        private void aci$blasterInput(ManasSkillInstance i,LivingEntity a,int slot,int mode,CallbackInfo cb){
            ScopedBlasterPress.enter(this,i,a,slot,mode);
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Selection {
        @WrapOperation(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",
            at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;"),require=1)
        private Object aci$selectedBlaster(Changeable<?> q,Operation<Object> stock,ManasSkillInstance i){
            return ScopedBlasterPress.selection(((SkillStorage)(Object)this).getOwner(),i,stock.call(q));
        }
    }

    @Pseudo @Mixin(targets=ScopedBlasterPress.PKG+"unique.karma.GasterBlasters",remap=false)
    abstract static class Beam implements ScopedBlasterPress.QueueHook {
        private static final String L="Lnet/minecraft/world/entity/LivingEntity;", K="Lio/github/manasmods/tensura/ability/TensuraSkill;",
            I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;", V="Lnet/minecraft/world/phys/Vec3;",
            B="Lcom/github/hvnbael/trnightmare/ability/skill/unique/karma/GasterBlasters$Spec;";
        @Inject(method="spawn("+L+K+I+"I"+V+L+V+B+"Ljava/util/function/Consumer;)J",at=@At("HEAD"),require=1)
        private static void aci$blasterOrigin(LivingEntity a,TensuraSkill s,ManasSkillInstance i,int mode,Vec3 origin,LivingEntity t,
                Vec3 aim,Spec spec,Consumer<List<LivingEntity>> cb,CallbackInfoReturnable<Long> cir){
            ScopedBlasterPress.queued(a,s,i,mode,origin,t,spec.chargeTicks());
        }
        @WrapOperation(method="fire",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
        private static <T extends Entity> List<T> aci$blasterRoster(ServerLevel w,Class<T> type,AABB bounds,Predicate<? super T> p,
                Operation<List<T>> stock,LivingEntity a,TensuraSkill s,ManasSkillInstance i,int mode,Vec3 origin,LivingEntity t){
            return ScopedBlasterPress.roster(w,a,s,i,mode,origin,t,stock.call(w,type,bounds,p));
        }
    }
}
