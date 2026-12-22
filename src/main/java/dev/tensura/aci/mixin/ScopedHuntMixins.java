package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedHuntPress;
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

public final class ScopedHuntMixins {
    @Pseudo @Mixin(targets={ScopedHuntPress.PKG+"unique.SnatchSkill",ScopedHuntPress.PKG+"ultimate.TrebesSkill"},remap=false)
    abstract static class Provider implements ScopedHuntPress.Woven {
        @Inject(method="onPressed",at=@At("HEAD"),require=1)
        private void aci$huntInput(ManasSkillInstance i,LivingEntity a,int slot,int mode,CallbackInfo cb){
            ScopedHuntPress.enter(this,i,a,slot,mode);
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Selection {
        @WrapOperation(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",
            at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;"),require=1)
        private Object aci$selectedHunter(Changeable<?> q,Operation<Object> stock,ManasSkillInstance i){
            return ScopedHuntPress.selection(((SkillStorage)(Object)this).getOwner(),i,stock.call(q));
        }
    }
    @Pseudo @Mixin(targets=ScopedHuntPress.PKG+"unique.snatch.SnatchHunts",remap=false)
    abstract static class Target {
        @WrapOperation(method="foxPressed",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/compat/tensura/LegacySkillHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
        private static LivingEntity aci$originalFoe(LivingEntity a,double reach,boolean option,Operation<LivingEntity> original){
            return ScopedHuntPress.nativePick(a,reach,option,original.call(a,reach,option));
        }
    }
}
