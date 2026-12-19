package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSkySupport;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets=ScopedSkySupport.SKY,remap=false)
public abstract class ScopedSkySupportEffectsMixin {
    @WrapMethod(method="troia")
    private static void aci$triage(ServerLevel w,LivingEntity a,LivingEntity r,Operation<Void> stock){
        ScopedSkySupport.support(w,a,r,-1,()->stock.call(w,a,r));
    }
    @WrapMethod(method="enchant")
    private static void aci$armor(ServerLevel w,LivingEntity a,LivingEntity r,int mode,Operation<Void> stock){
        ScopedSkySupport.support(w,a,r,mode,()->stock.call(w,a,r,mode));
    }
    @WrapOperation(method="troia",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;heal(F)V"))
    private static void aci$heal(LivingEntity t,float amount,Operation<Void> stock){
        ScopedSkySupport.heal(t,amount,()->stock.call(t,amount));
    }
    @WrapOperation(method="troia",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"),require=4)
    private static boolean aci$cleanse(LivingEntity t,Holder<MobEffect> effect,Operation<Boolean> stock){
        return ScopedSkySupport.cleanse(t,effect,()->stock.call(t,effect));
    }
    @WrapOperation(method="enchant",at=@At(value="INVOKE",target="Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"))
    private static Object aci$guardForeign(Map<Object,Object> map,Object key,Function<Object,Object> build,Operation<Object> stock,
                                           ServerLevel w,LivingEntity a,LivingEntity r,int mode){
        return ScopedSkySupport.state(a,map,key,()->stock.call(map,key,build));
    }
}
