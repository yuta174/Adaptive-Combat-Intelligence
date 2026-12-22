package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCreationRocks;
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

public final class ScopedCreationMixins {
    @Pseudo @Mixin(targets={ScopedCreationRocks.BASE,ScopedCreationRocks.ULT},remap=false)
    abstract static class Provider implements ScopedCreationRocks.Woven {
        @Inject(method="onPressed",at=@At("HEAD"),require=1)
        private void aci$creationInput(ManasSkillInstance i,LivingEntity a,int slot,int mode,CallbackInfo cb){
            ScopedCreationRocks.enter(this,i,a,slot,mode);
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Selection {
        @WrapOperation(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",
            at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;"),require=1)
        private Object aci$selectedRock(Changeable<?> q,Operation<Object> stock,ManasSkillInstance i){
            return ScopedCreationRocks.selection(((SkillStorage)(Object)this).getOwner(),i,stock.call(q));
        }
    }
    @Pseudo @Mixin(targets=ScopedCreationRocks.KIT,remap=false)
    abstract static class Salvo {
        @WrapOperation(method={"rushRock","jetHammer"},require=2,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
        private static boolean aci$providerSpend(LivingEntity a,double ap,double mp,Operation<Boolean> stock,
                                                TensuraSkill skill,ManasSkillInstance i){
            return ScopedCreationRocks.pay(a,ap,mp,i,()->stock.call(a,ap,mp));
        }
        @WrapOperation(method={"rushRock","jetHammer"},require=2,at=@At(value="INVOKE",
            target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$providerSpawn(ServerLevel w,Entity p,Operation<Boolean> stock,
                                                 TensuraSkill skill,ManasSkillInstance i,LivingEntity a){
            return ScopedCreationRocks.insert(w,p,i,a,()->stock.call(w,p));
        }
    }
}

