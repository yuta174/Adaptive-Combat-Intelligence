package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.SchoolShots;
import java.util.Map;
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
abstract class SchoolSlayerShotMixin {
    private static final String STRIKER="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts$Shot;striker:Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;";
    @Shadow @Final private static List<?> SHOTS;
    @WrapOperation(method="launch",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$queueShot(List<?> q,Object task,Operation<Boolean> stock,@Local(argsOnly=true) SlayerArts.Striker k,
            @Local(argsOnly=true) Vec3 dir,@Local(argsOnly=true) int fx,@Local(argsOnly=true,ordinal=0) double speed,
            @Local(argsOnly=true,ordinal=1) double range,@Local(argsOnly=true,ordinal=2) double radius,
            @Local(argsOnly=true) float damage,@Local(argsOnly=true) Map<?,?> landed){
        return SchoolShots.enqueue(k,task,dir,fx,speed,range,radius,damage,landed,()->stock.call(q,task));
    }
    @Inject(method="tickShots",at=@At("HEAD"))
    private static void aci$pruneShots(MinecraftServer server,CallbackInfo ci){SchoolShots.sweep(SHOTS,server);}
    @ModifyExpressionValue(method={"tickShots","finish","strike"},at=@At(value="FIELD",ordinal=0,opcode=org.objectweb.asm.Opcodes.GETFIELD,target=STRIKER))
    private static SlayerArts.Striker aci$shotScope(SlayerArts.Striker k,@Share("aciNativeSchoolShots") LocalRef<Object> ref){ref.set(k);return k;}
    @WrapOperation(method="tickShots",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts;pullToward(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DD)V"))
    private static void aci$shotPull(ServerLevel l,LivingEntity a,Vec3 at,double radius,double pull,Operation<Void> stock,@Share("aciNativeSchoolShots") LocalRef<Object> ref){
        SchoolShots.pull(ref.get(),()->stock.call(l,a,at,radius,pull));
    }
    @ModifyExpressionValue(method="pullToward",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$shotPullRecipients(List<LivingEntity> stock){return SchoolShots.pulled(stock);}
    @ModifyExpressionValue(method="tickShots",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$shotCollision(List<LivingEntity> stock,@Share("aciNativeSchoolShots") LocalRef<Object> ref){return SchoolShots.recipients(ref.get(),stock);}
    @ModifyExpressionValue(method="finish",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$shotSplash(List<LivingEntity> stock,@Share("aciNativeSchoolShots") LocalRef<Object> ref){return SchoolShots.recipients(ref.get(),stock);}
    @WrapOperation(method={"finish","strike"},at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$exactImpact(SlayerArts.Striker k,LivingEntity t,float n,Operation<Boolean> stock){
        return SchoolShots.impact(k,t,()->stock.call(k,t,n));
    }
    @WrapOperation(method="strike",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts;encase(Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private static void aci$exactEncase(LivingEntity t,int duration,Operation<Void> stock,@Share("aciNativeSchoolShots") LocalRef<Object> ref){
        if(SchoolShots.hit(ref.get(),t))stock.call(t,duration);
    }
    @WrapOperation(method="strike",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$exactImpactPush(LivingEntity t,Vec3 v,double n,Operation<Void> stock,@Share("aciNativeSchoolShots") LocalRef<Object> ref){
        if(SchoolShots.hit(ref.get(),t))stock.call(t,v,n);
    }
}
