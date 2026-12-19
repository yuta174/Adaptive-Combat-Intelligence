package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedLumin;
import dev.tensura.aci.ScopedLuminSword;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo @Mixin(targets=ScopedLumin.LUMIN,remap=false)
public abstract class ScopedLuminSwordEffectsMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/light/LuminMagic";
    @WrapOperation(method="startSword",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object aci$own(Map<Object,Object> map,Object id,Object record,Operation<Object> stock,
                                 ServerLevel w,LivingEntity a,ManasSkillInstance i,int mode,long seed){
        return ScopedLuminSword.own(a,map,id,record,i,mode,()->stock.call(map,id,record));
    }
    @WrapMethod(method="reach")
    private static void aci$keepExternalReach(LivingEntity a,boolean active,Operation<Void> stock){
        if(ScopedLuminSword.reach(a))stock.call(a,active);
    }
    @WrapOperation(method="tickSwords",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=0))
    private static Object aci$rememberSword(Iterator<?> it,Operation<Object> stock,@Share("aci$luminSword") LocalRef<Object> mark){
        var current=stock.call(it);mark.set(current);return current;
    }
    @WrapOperation(method="tickSwords",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;isRemoved()Z"))
    private static boolean aci$retired(LivingEntity a,Operation<Boolean> stock,@Share("aci$luminSword") LocalRef<Object> mark){
        return ScopedLuminSword.removed(mark.get(),stock.call(a));
    }
    @WrapOperation(method="tickSwords",at=@At(value="INVOKE",target=M+";endSword("+M+"$Sword;)V"))
    private static void aci$end(@Coerce Object raw,Operation<Void> stock){
        ScopedLuminSword.end(raw,()->stock.call(raw));
    }
    @WrapOperation(method="struck",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$nativeHit(List<Object> queue,Object rec,Operation<Boolean> stock,LivingEntity foe,DamageSource source,float amount){
        return ScopedLuminSword.schedule(rec,foe,source,amount,()->stock.call(queue,rec));
    }
    @WrapOperation(method="tickStrikes",at=@At(value="INVOKE",target="Ljava/util/Iterator;next()Ljava/lang/Object;",ordinal=0))
    private static Object aci$rememberStrike(Iterator<?> it,Operation<Object> stock,@Share("aci$luminStrike") LocalRef<Object> mark){
        var current=stock.call(it);mark.set(current);return current;
    }
    @WrapOperation(method="tickStrikes",require=2,at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private static boolean aci$exactLight(LivingEntity t,DamageSource d,float amount,boolean reset,Operation<Boolean> stock,
                                          @Share("aci$luminStrike") LocalRef<Object> mark){
        return ScopedLuminSword.damage(mark.get(),t,d,amount,reset,()->stock.call(t,d,amount,reset));
    }
    @WrapOperation(method="tickStrikes",at=@At(value="INVOKE",
        target=M+";along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;DLnet/minecraft/world/entity/LivingEntity;)Ljava/util/List;"))
    private static List<LivingEntity> aci$noSweep(ServerLevel w,LivingEntity a,Vec3 from,Vec3 to,double width,LivingEntity direct,
                                                   Operation<List<LivingEntity>> stock,@Share("aci$luminStrike") LocalRef<Object> mark){
        return ScopedLuminSword.managedStrike(mark.get())?List.of():stock.call(w,a,from,to,width,direct);
    }
}
