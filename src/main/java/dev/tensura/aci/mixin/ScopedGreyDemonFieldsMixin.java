package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.DemonChannels;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.entity.demon.GreyDemonSpellEntity",remap=false)
abstract class ScopedGreyDemonFieldsMixin {
    private static final String ADD="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z";
    private static final String ARGS="(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;)V";
    @WrapOperation(method="snow"+ARGS,at=@At(value="INVOKE",target=ADD))
    private static boolean aci$snow(Level w,Entity body,Operation<Boolean> stock,LivingEntity actor,Vec3 origin,ManasSkillInstance i){
        return DemonChannels.greyInsert(w,body,actor,origin,i,true,()->stock.call(w,body));
    }
    @WrapOperation(method="nebula"+ARGS,at=@At(value="INVOKE",target=ADD))
    private static boolean aci$nebula(Level w,Entity body,Operation<Boolean> stock,LivingEntity actor,Vec3 origin,ManasSkillInstance i){
        return DemonChannels.greyInsert(w,body,actor,origin,i,false,()->stock.call(w,body));
    }
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$lease(CallbackInfo ci){
        Entity self=(Entity)(Object)this;
        if(!DemonChannels.greyLive(self)){self.discard();ci.cancel();}
    }
    @ModifyExpressionValue(method={"tickSnow","tickNebula"},at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=2)
    private List<LivingEntity> aci$singleFoe(List<LivingEntity> nativeTargets){
        Entity body=(Entity)(Object)this;
        return DemonChannels.greyMarked(body)?nativeTargets.stream().filter(t->DemonChannels.greyVictim(body,t)).toList():nativeTargets;
    }
    @WrapOperation(method={"engulf","tickNebula"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),require=4)
    private boolean aci$effect(LivingEntity t,MobEffectInstance effect,Operation<Boolean> stock){
        return DemonChannels.greyVictim((Entity)(Object)this,t)&&stock.call(t,effect);
    }
    @WrapOperation(method={"engulf","tickNebula"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),require=2)
    private boolean aci$hurt(LivingEntity t,DamageSource source,float damage,Operation<Boolean> stock){
        return DemonChannels.greyVictim((Entity)(Object)this,t)&&stock.call(t,source,damage);
    }
    @WrapOperation(method="tickNebula",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void aci$push(LivingEntity t,Vec3 delta,Operation<Void> stock){
        if(DemonChannels.greyVictim((Entity)(Object)this,t))stock.call(t,delta);
    }
    @WrapOperation(method={"engulf","tickNebula"},at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"),require=2)
    private void aci$onlyOwnInvulnerability(LivingEntity t,int timer,Operation<Void> stock){
        if(DemonChannels.greyVictim((Entity)(Object)this,t))stock.call(t,timer);
    }
    @WrapOperation(method="tickNebula",at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;hurtMarked:Z"))
    private void aci$onlyOwnMovement(LivingEntity t,boolean flag,Operation<Void> stock){
        if(DemonChannels.greyVictim((Entity)(Object)this,t))stock.call(t,flag);
    }
    @WrapOperation(method="tickNebula",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/entity/demon/GreyDemonSpellEntity;carve(Lnet/minecraft/server/level/ServerLevel;D)V"))
    private void aci$noTerrain(@Coerce Object body,ServerLevel w,double radius,Operation<Void> stock){
        if(!DemonChannels.greyMarked((Entity)body))stock.call(body,w,radius);
    }
}
