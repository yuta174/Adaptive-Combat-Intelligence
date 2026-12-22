package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.SchoolZones;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SchoolSlayerArts",remap=false)
abstract class SchoolSlayerZoneMixin {
    @Shadow @Final private static List<?> ZONES;
    @WrapOperation(method="startZone",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$nativeQueue(List<?> q,Object o,Operation<Boolean> stock,@Local(argsOnly=true) SlayerArts.Striker k,
            @Local(argsOnly=true) Vec3 center,@Local(argsOnly=true,ordinal=0) int fx,@Local(argsOnly=true,ordinal=1) int duration,
            @Local(argsOnly=true,ordinal=2) int pulses,@Local(argsOnly=true) double radius,@Local(argsOnly=true) float damage){
        return SchoolZones.enqueue(k,o,center,duration,pulses,radius,damage,fx,()->stock.call(q,o));
    }
    @Inject(method="tickZones",at=@At("HEAD"))
    private static void aci$prune(MinecraftServer server,CallbackInfo ci){SchoolZones.sweep(ZONES,server);}
    @ModifyExpressionValue(method="tickZones",at=@At(value="INVOKE",ordinal=0,
        target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts$Zone;striker()Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;"))
    private static SlayerArts.Striker aci$key(SlayerArts.Striker k,@Share("zone") LocalRef<Object> ref){ref.set(k);return k;}
    @WrapOperation(method="tickZones",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts;pullToward(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DD)V"))
    private static void aci$pull(ServerLevel l,LivingEntity a,Vec3 center,double size,double amount,Operation<Void> stock,@Share("zone") LocalRef<Object> ref){
        SchoolZones.pull(ref.get(),()->stock.call(l,a,center,size,amount));
    }
    @ModifyExpressionValue(method="pullToward",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$pullOnlyOriginal(List<LivingEntity> found){return SchoolZones.pulled(found);}
    @ModifyExpressionValue(method="tickZones",at=@At(value="INVOKE",ordinal=0,target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$impactOnlyOriginal(List<LivingEntity> found,@Share("zone") LocalRef<Object> ref){
        return SchoolZones.recipients(ref.get(),found,false);
    }
    @ModifyExpressionValue(method="tickZones",at=@At(value="INVOKE",ordinal=1,target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$healOnlyCaster(List<LivingEntity> found,@Share("zone") LocalRef<Object> ref){
        return SchoolZones.recipients(ref.get(),found,true);
    }
    @WrapOperation(method="tickZones",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$exactPulse(SlayerArts.Striker k,LivingEntity t,float damage,Operation<Boolean> stock){
        return SchoolZones.strike(k,t,()->stock.call(k,t,damage));
    }
    @WrapOperation(method="tickZones",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;heal(F)V"))
    private static void aci$exactHeal(LivingEntity victim,float n,Operation<Void> stock,@Share("zone") LocalRef<Object> ref){
        if(SchoolZones.recipient(ref.get(),victim,true))stock.call(victim,n);
    }
    @WrapOperation(method="tickZones",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts;darken(Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private static void aci$scopedDarken(LivingEntity victim,float n,Operation<Void> stock,@Share("zone") LocalRef<Object> ref){
        if(SchoolZones.recipient(ref.get(),victim,false))stock.call(victim,n);
    }
    @WrapOperation(method="tickZones",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts;sanctify(Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private static void aci$scopedSanctify(LivingEntity victim,float n,Operation<Void> stock,@Share("zone") LocalRef<Object> ref){
        if(SchoolZones.recipient(ref.get(),victim,false))stock.call(victim,n);
    }
}
