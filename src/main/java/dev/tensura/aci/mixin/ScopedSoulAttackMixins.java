package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedSoulAttacks;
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
public final class ScopedSoulAttackMixins {
    @Pseudo @Mixin(targets={ScopedSoulAttacks.PKG+"BraverySoulSkill",ScopedSoulAttacks.PKG+"JusticeSoulSkill"},remap=false)
    abstract static class Provider implements ScopedSoulAttacks.Woven {
        @Inject(method="onPressed",at=@At("HEAD"),require=1)
        private void aci$soulOffenseInput(ManasSkillInstance i,LivingEntity a,int slot,int mode,CallbackInfo cb){
            ScopedSoulAttacks.enter(this,i,a,slot,mode);
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$soulPrice(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> original){
            return ScopedSoulAttacks.pay(a,i,m,()->original.call(a,i,m));
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Selection {
        @WrapOperation(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",
            at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/network/api/util/Changeable;get()Ljava/lang/Object;"),require=1)
        private Object aci$selectedSoulAttack(Changeable<?> q,Operation<Object> stock,ManasSkillInstance i){
            return ScopedSoulAttacks.selection(((SkillStorage)(Object)this).getOwner(),i,stock.call(q));
        }
    }
    @Pseudo @Mixin(targets=ScopedSoulAttacks.PKG+"BraverySoulSkill",remap=false)
    abstract static class Bravery {
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Ljava/lang/Class;Lnet/minecraft/world/entity/LivingEntity;DDZZZ)Lnet/minecraft/world/entity/Entity;"))
        private Entity aci$barrageTarget(Class<?> type,LivingEntity a,double d,double pad,boolean x,boolean y,boolean z,Operation<Entity> stock){
            return ScopedSoulAttacks.pick(a,stock.call(type,a,d,pad,x,y,z),true);
        }
    }
    @Pseudo @Mixin(targets=ScopedSoulAttacks.PKG+"JusticeSoulSkill",remap=false)
    abstract static class Justice {
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DDZZ)Lnet/minecraft/world/entity/Entity;"))
        private Entity aci$verdictTarget(LivingEntity a,double d,double pad,boolean x,boolean y,Operation<Entity> stock){
            return ScopedSoulAttacks.pick(a,stock.call(a,d,pad,x,y),false);
        }
        @WrapOperation(method="fireVerdict",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/skill/intrinsic/humansoul/JusticeSoulSkill;strike(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;FI)V"))
        private void aci$oneVerdict(com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.JusticeSoulSkill provider,ManasSkillInstance i,LivingEntity a,LivingEntity t,float dmg,int mode,Operation<Void> stock){
            if(ScopedSoulAttacks.verdict(i,a,t,dmg,mode))stock.call(provider,i,a,t,dmg,mode);
        }
    }
    @Pseudo @Mixin(targets=ScopedSoulAttacks.FIST,remap=false)
    abstract static class Body implements ScopedSoulAttacks.BodyHook {
        @WrapOperation(method="summon",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private static boolean aci$insert(Level w,Entity e,Operation<Boolean> stock,LivingEntity a,LivingEntity t,Vec3 offset,int delay,double speed){
            return ScopedSoulAttacks.insert(a,t,delay,speed,w,e,()->stock.call(w,e));
        }
        @Inject(method="tick",at=@At("HEAD"),require=1,cancellable=true)
        private void aci$fistLife(CallbackInfo cb){
            if(!ScopedSoulAttacks.tick((Entity)(Object)this))cb.cancel();
        }
        @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/skill/intrinsic/humansoul/BraverySoulSkill;landPunch(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;)V"))
        private void aci$onePunch(ServerLevel w,LivingEntity t,LivingEntity a,Vec3 pos,Operation<Void> stock){
            if(ScopedSoulAttacks.hit((Entity)(Object)this,w,t,a))stock.call(w,t,a,pos);
        }
    }
}
