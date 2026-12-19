package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.SchoolControl;
import dev.tensura.aci.SchoolControl.Engine;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SchoolSlayerArts",remap=false)
abstract class SchoolControlMixin {
    private static final String RAY="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;lookTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;";
    private static final String HIT="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;hit(Lnet/minecraft/world/entity/LivingEntity;F)Z";
    @Shadow @Final private static List<?> MARKS,SPINES;
    @WrapOperation(method="chain",at=@At(value="INVOKE",target=RAY))
    private static LivingEntity aci$chainPick(LivingEntity a,double range,Operation<LivingEntity> stock){
        return SchoolControl.pick(a,stock.call(a,range),Engine.CHAIN);
    }
    @WrapOperation(method="markJudgement",at=@At(value="INVOKE",target=RAY))
    private static LivingEntity aci$markPick(LivingEntity a,double range,Operation<LivingEntity> stock){
        return SchoolControl.pick(a,stock.call(a,range),Engine.MARK);
    }
    @WrapOperation(method="markJudgement",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$queueMark(List<?> list,Object task,Operation<Boolean> stock,
            @Local(argsOnly=true) SlayerArts.Striker k,@Local(ordinal=1) LivingEntity t,@Local int ticks){
        return SchoolControl.enqueue(k,task,Engine.MARK,t,null,null,ticks,()->stock.call(list,task));
    }
    @WrapOperation(method="startSpine",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$queueSpine(List<?> list,Object task,Operation<Boolean> stock,@Local(argsOnly=true) SlayerArts.Striker k,
            @Local(ordinal=1) Vec3 start,@Local(ordinal=3) Vec3 end,@Local int ticks){
        return SchoolControl.enqueue(k,task,Engine.SPINE,null,start,end,ticks,()->stock.call(list,task));
    }
    @Inject(method="tickMarks",at=@At("HEAD"))
    private static void aci$pruneMarks(MinecraftServer s,CallbackInfo ci){SchoolControl.sweep(MARKS,s,Engine.MARK);}
    @Inject(method="tickSpines",at=@At("HEAD"))
    private static void aci$pruneSpines(MinecraftServer s,CallbackInfo ci){SchoolControl.sweep(SPINES,s,Engine.SPINE);}
    @ModifyExpressionValue(method="tickMarks",at=@At(value="INVOKE",ordinal=0,target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts$Mark;striker()Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;"))
    private static SlayerArts.Striker aci$markKey(SlayerArts.Striker k,@Share("aciSchoolControl") LocalRef<Object> ref){ref.set(k);return k;}
    @ModifyExpressionValue(method="tickSpines",at=@At(value="INVOKE",ordinal=0,target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts$Spine;striker()Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;"))
    private static SlayerArts.Striker aci$spineKey(SlayerArts.Striker k,@Share("aciSchoolControl") LocalRef<Object> ref){ref.set(k);return k;}
    @ModifyExpressionValue(method="tickMarks",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$markSplash(List<LivingEntity> stock,@Share("aciSchoolControl") LocalRef<Object> ref){return SchoolControl.markSplash(ref.get(),stock);}
    @ModifyExpressionValue(method="tickSpines",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$spineContacts(List<LivingEntity> stock,@Share("aciSchoolControl") LocalRef<Object> ref){return SchoolControl.spineTargets(ref.get(),stock);}
    @WrapOperation(method={"chain","tickSpines"},at=@At(value="INVOKE",target=HIT))
    private static boolean aci$impact(SlayerArts.Striker k,LivingEntity t,float n,Operation<Boolean> stock){return SchoolControl.hit(k,t,n,()->stock.call(k,t,n));}
    @WrapOperation(method="tickMarks",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$markImpact(SlayerArts.Striker k,LivingEntity t,float n,Operation<Boolean> stock){return SchoolControl.hit(k,t,n,()->stock.call(k,t,n));}
    @WrapOperation(method="chain",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SchoolSlayerArts;bind(Lnet/minecraft/world/entity/LivingEntity;II)V"))
    private static void aci$chainBind(LivingEntity t,int ticks,int level,Operation<Void> stock){if(SchoolControl.chainEffect(t,ticks,level))stock.call(t,ticks,level);}
    @WrapOperation(method="chain",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$chainPull(LivingEntity t,Vec3 dir,double n,Operation<Void> stock){if(SchoolControl.chainPull(t,n))stock.call(t,dir,n);}
    @WrapOperation(method="tickSpines",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private static void aci$spineLaunch(LivingEntity t,double x,double y,double z,Operation<Void> stock,@Share("aciSchoolControl") LocalRef<Object> ref){
        if(SchoolControl.spinePush(ref.get(),t,x,y,z))stock.call(t,x,y,z);
    }
}
