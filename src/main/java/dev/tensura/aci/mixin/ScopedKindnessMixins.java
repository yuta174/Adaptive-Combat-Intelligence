package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedKindness;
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

public final class ScopedKindnessMixins {
    @Pseudo @Mixin(targets={ScopedKindness.SKILL},remap=false)
    abstract static class Provider implements ScopedKindness.Hook {
        @Inject(method="onPressed",at=@At("HEAD"),require=1)
        private void aci$kindnessInput(ManasSkillInstance i,LivingEntity a,int slot,int mode,CallbackInfo cb){
            ScopedKindness.enter(this,i,a,slot,mode);
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Selection {
        @WrapOperation(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",
            at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;"),require=1)
        private Object aci$selectedKindness(Changeable<?> q,Operation<Object> stock,ManasSkillInstance i){
            return ScopedKindness.selection(((SkillStorage)(Object)this).getOwner(),i,stock.call(q));
        }
    }
    @Pseudo @Mixin(targets=ScopedKindness.BODY,remap=false)
    abstract static class Shield implements ScopedKindness.Body {
        @org.spongepowered.asm.mixin.Unique private ScopedKindness.Cycle aci$shieldLease;
        public ScopedKindness.Cycle aci$kindness(){return aci$shieldLease;}
        public void aci$kindness(ScopedKindness.Cycle f){aci$shieldLease=f;}
        @WrapOperation(method="spawn",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$spawnKindness(net.minecraft.world.level.Level w,Entity e,Operation<Boolean> stock,LivingEntity caster){
            return ScopedKindness.insert(e,caster,()->stock.call(w,e));
        }
        @Inject(method="protects",at=@At("HEAD"),require=1,cancellable=true)
        private void aci$protectedOwner(LivingEntity who,org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> ci){
            if(!ScopedKindness.authorize(aci$shieldLease,this,who))ci.setReturnValue(false);
        }
        @Inject(method="absorb",at=@At("HEAD"),require=1,cancellable=true)
        private void aci$ownImpact(LivingEntity who,float amount,boolean spirit,org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Float> ci){
            if(!ScopedKindness.authorize(aci$shieldLease,this,who))ci.setReturnValue(0F);
        }
        @Inject(method="tick",at=@At("HEAD"),require=1,cancellable=true)
        private void aci$shieldLifetime(CallbackInfo ci){
            if(!ScopedKindness.tick(aci$shieldLease,this))ci.cancel();
        }
        @Inject(method="repelIntruders",at=@At("HEAD"),require=1,cancellable=true)
        private void aci$isolatedRepel(LivingEntity owner,CallbackInfo ci){
            if(!ScopedKindness.authorize(aci$shieldLease,this,owner))ci.cancel();
        }
    }
}
