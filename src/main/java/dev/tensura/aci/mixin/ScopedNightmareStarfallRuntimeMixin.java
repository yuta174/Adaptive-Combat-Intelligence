package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tensura.aci.ScopedStarfallRush;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets=ScopedStarfallRush.STAR+"StellarMagic",remap=false)
abstract class ScopedNightmareStarfallRuntimeMixin {
    @WrapMethod(method="startRush")
    private static void aci$ownNativeRush(ServerLevel w,LivingEntity a,DamageSource s,float n,long seed,Operation<Void> stock){
        ScopedStarfallRush.install(w,a,s,n,()->stock.call(w,a,s,n,seed));
    }
    @WrapMethod(method="safeFall")
    private static boolean aci$safeFall(LivingEntity a,Operation<Boolean> stock){return ScopedStarfallRush.fall(a)&&stock.call(a);}
    @Inject(method="tickRushes",at=@At("HEAD"),require=1)
    private static void aci$tickOwnership(MinecraftServer server,CallbackInfo cb){ScopedStarfallRush.reconcile(server);}
    @WrapOperation(method="tickRushes",require=1,at=@At(value="FIELD",opcode=Opcodes.PUTFIELD,target="Lnet/minecraft/world/entity/LivingEntity;fallDistance:F"))
    private static void aci$floor(LivingEntity a,float n,Operation<Void> stock){
        if(ScopedStarfallRush.zero(a))stock.call(a,n);
    }
    @WrapOperation(method="tickRushes",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$roster(ServerLevel w,Class<T> k,AABB b,Predicate<? super T> p,Operation<List<T>> stock,
                                                        @Local(ordinal=0) LivingEntity caster){
        return ScopedStarfallRush.roster(w,k,b,p,test->stock.call(w,k,b,test),caster);
    }
    @WrapOperation(method="tickRushes",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private static boolean aci$damage(LivingEntity t,DamageSource s,float n,boolean flag,Operation<Boolean> stock){
        return ScopedStarfallRush.hit(t,s,n,()->stock.call(t,s,n,flag));
    }
    @WrapOperation(method="tickRushes",require=1,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ExplosionBlasts;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$push(LivingEntity t,Vec3 origin,double n,Operation<Void> stock,@Local(ordinal=0) LivingEntity caster){
        ScopedStarfallRush.push(caster,t,n,()->stock.call(t,origin,n));
    }
    @WrapOperation(method="endRush",require=2,at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/space/star/StellarMagic;unmodify(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;)V"))
    private static void aci$oldAttributesOnly(LivingEntity a,Holder<Attribute> at,ResourceLocation k,Operation<Void> stock){
        if(ScopedStarfallRush.remove(a,k))stock.call(a,at,k);
    }
}
