package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNightmareBodies;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import org.objectweb.asm.Opcodes;

@Pseudo @Mixin(targets=ScopedNightmareBodies.DRILL_BODY,remap=false)
abstract class ScopedNightmareDrillShotMixin {
    @WrapMethod(method="tick")
    private void aci$nativeTick(Operation<Void> stock){ScopedNightmareBodies.tick((Entity)(Object)this,()->stock.call());}
    @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/world/TensuraGameRules;canSkillGrief(Lnet/minecraft/world/level/Level;)Z"))
    private boolean aci$neverBore(Level w,Operation<Boolean> stock){return ScopedNightmareBodies.allowTerrain((Entity)(Object)this)&&stock.call(w);}
    @WrapOperation(method="pierce",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private <T extends LivingEntity> List<T> aci$originalOnly(ServerLevel w,Class<T> t,AABB zone,Predicate<? super T> each,Operation<List<T>> stock){
        return stock.call(w,t,zone,(Predicate<T>)(e->ScopedNightmareBodies.recipient((Entity)(Object)this,e)&&each.test(e)));
    }
    @WrapOperation(method="pierce",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I"))
    private void aci$originalIFrames(LivingEntity t,int frames,Operation<Void> stock){
        if(ScopedNightmareBodies.recipient((Entity)(Object)this,t))stock.call(t,frames);
    }
    @WrapOperation(method="pierce",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$originalHurt(LivingEntity t,DamageSource s,float hit,Operation<Boolean> stock){
        return ScopedNightmareBodies.damage((Entity)(Object)this,t,s,hit,()->stock.call(t,s,hit));
    }
}
