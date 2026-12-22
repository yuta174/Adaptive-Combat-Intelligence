package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.shadow.ShadowMagic;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedShadowBinding;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

public final class ScopedShadowBindingMixins {
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;",
        I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",H="Lnet/minecraft/core/Holder;",
        V="Lnet/minecraft/world/phys/Vec3;",R="Lnet/minecraft/resources/ResourceLocation;",
        E="Lcom/github/hvnbael/trnightmare/ability/magic/shadow/ShadowMagic;",
        B="Lcom/github/hvnbael/trnightmare/ability/magic/shadow/ShadowMagic$Bind;";
    @Pseudo @Mixin(targets=ScopedShadowBinding.TYPE,remap=false)
    abstract static class Skill implements ScopedShadowBinding.Hook {}
    @Pseudo @Mixin(targets=ScopedShadowBinding.ENGINE+"$Bind",remap=false)
    abstract static class Record implements ScopedShadowBinding.Root {
        @Accessor("level") public abstract ServerLevel aci$level();
        @Accessor("target") public abstract LivingEntity aci$target();
        @Accessor("anchor") public abstract Vec3 aci$anchor();
        @Accessor("until") public abstract long aci$until();
        @Accessor("pinned") public abstract boolean aci$pinned();
        @Accessor("seed") public abstract long aci$seed();
        @Accessor("broken") public abstract boolean aci$broken();
    }
    @Pseudo @Mixin(targets=ScopedShadowBinding.CHANTER,remap=false)
    abstract static class Input {
        @WrapMethod(method="onRelease")
        private void aci$authenticRelease(ManasSkillInstance i,LivingEntity a,int age,int k,int m,Operation<Void> stock){
            ScopedShadowBinding.nativeRelease(a,i,age,k,m,()->stock.call(i,a,age,k,m));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private boolean aci$billOnlyRealRootOpportunity(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedShadowBinding.pay(a,i,m,()->stock.call(a,i,m));
        }
    }
    @Pseudo @Mixin(targets=ScopedShadowBinding.ENGINE,remap=false)
    abstract static class Provider {
        @WrapMethod(method="bind")
        private static boolean aci$realTargetNativeRoot(ServerLevel w,ShadowMagic.Hit h,LivingEntity t,long s,Operation<Boolean> stock){
            return ScopedShadowBinding.nativeBind(w,h,t,s,()->stock.call(w,h,t,s));
        }
        @WrapOperation(method="bind",at=@At(value="INVOKE",target=E+"modifier("+L+H+R+"D)V"),require=3)
        private static void aci$theTwoGenuineRootModifiers(LivingEntity t,Holder<Attribute> h,ResourceLocation id,double n,Operation<Void> stock){
            ScopedShadowBinding.modifier(t,h,id,n,()->stock.call(t,h,id,n));
        }
        @WrapOperation(method="bind",at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),require=1)
        private static Object aci$oneActualTargetRecord(Map<?,?> map,Object id,Object raw,Operation<Object> stock){
            return ScopedShadowBinding.admit(map,id,raw,()->stock.call(map,id,raw));
        }
        @WrapOperation(method="bind",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/navigation/PathNavigation;stop()V"),require=1)
        private static void aci$stopOriginalNavigation(PathNavigation n,Operation<Void> stock){
            ScopedShadowBinding.navigation(n,()->stock.call(n));
        }
        @WrapMethod(method="bound")
        private static boolean aci$observeLiveOwnedRowOnly(LivingEntity t,Operation<Boolean> stock){
            return ScopedShadowBinding.bound(t,()->stock.call(t));
        }
        @WrapMethod(method="unbind")
        private static void aci$nativeTerminationOriginalModifierIdentity(LivingEntity t,Operation<Void> stock){
            ScopedShadowBinding.unbind(t,()->stock.call(t));
        }
        @WrapOperation(method="unbind",at=@At(value="INVOKE",target=E+"unmodify("+L+H+R+")V"),require=2)
        private static void aci$keepAnyForeignSameIdModifiers(LivingEntity t,Holder<Attribute> h,ResourceLocation id,Operation<Void> stock){
            ScopedShadowBinding.cleanup(t,h,id,()->stock.call(t,h,id));
        }
        @WrapMethod(method="clear")
        private static void aci$clearOwnedIndicesAfterProvider(Operation<Void> stock){
            ScopedShadowBinding.clear(()->stock.call());
        }
    }
    @Pseudo @Mixin(targets=ScopedShadowBinding.ENGINE,remap=false)
    abstract static class Motion {
        @WrapOperation(method="tickBinds",at=@At(value="FIELD",opcode=Opcodes.GETFIELD,target=B+"until:J"),require=1)
        private static long aci$nativeExpiryIfCustodyWasLost(@Coerce Object b,Operation<Long> stock){
            return ScopedShadowBinding.expiry(b,stock.call(b));
        }
        @WrapOperation(method="tickBinds",at=@At(value="INVOKE",target=E+"hold("+B+")V"),require=1)
        private static void aci$onlyTheOwnedLoadedFloor(@Coerce Object b,Operation<Void> stock){
            ScopedShadowBinding.hold(b,()->stock.call(b));
        }
        @WrapOperation(method="hold",at=@At(value="INVOKE",target=E+"teleport("+L+V+"FF)V"),require=1)
        private static void aci$actualHorizontalLeashOnly(LivingEntity t,Vec3 p,float yaw,float pitch,Operation<Void> stock){
            ScopedShadowBinding.teleport(t,p,yaw,pitch,()->stock.call(t,p,yaw,pitch));
        }
        @WrapOperation(method="hold",at=@At(value="INVOKE",target=L+"setDeltaMovement(DDD)V"),require=1)
        private static void aci$actualFiniteNativeSpringOnly(LivingEntity t,double x,double y,double z,Operation<Void> stock){
            ScopedShadowBinding.velocity(t,x,y,z,()->stock.call(t,x,y,z));
        }
    }
}
