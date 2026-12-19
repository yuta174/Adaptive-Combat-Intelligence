package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerArts;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig.InvertArt;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.SchoolControl;
import dev.tensura.aci.SchoolControl.Engine;
import java.util.Iterator;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
abstract class SlayerInvertScopeMixin {
    @Shadow @Final private static List<?> INVERTS;
    @Unique private static final String FORMS="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms;";
    @Unique private static final String STRIKER="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerArts$Striker;";
    @Unique private static final String MOTION="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V";
    @WrapOperation(method="invert",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$bindInvert(List<?> l,Object task,Operation<Boolean> stock,@Local(argsOnly=true) SlayerArts.Striker k,
        @Local(argsOnly=true) InvertArt art,@Local(ordinal=0) Vec3 center){
        return SchoolControl.enqueue(k,task,Engine.INVERT,null,center,center,art.liftTicks,()->stock.call(l,task));
    }
    @Inject(method="tickInverts",at=@At("HEAD"))
    private static void aci$pruneInvert(MinecraftServer s,CallbackInfo ci){SchoolControl.sweep(INVERTS,s,Engine.INVERT);}
    @ModifyExpressionValue(method="tickInverts",at=@At(value="INVOKE",ordinal=0,
        target="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/SlayerForms$Invert;striker()"+STRIKER))
    private static SlayerArts.Striker aci$key(SlayerArts.Striker k,@Share("invert") LocalRef<SlayerArts.Striker> ref){ref.set(k);return k;}
    @ModifyExpressionValue(method="tickInverts",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$liftTargets(List<LivingEntity> found,@Share("invert") LocalRef<SlayerArts.Striker> ref){
        return SchoolControl.windTargets(ref.get(),Engine.INVERT,found);
    }
    @ModifyExpressionValue(method="tickInverts",at=@At(value="INVOKE",target="Ljava/util/Set;iterator()Ljava/util/Iterator;"))
    private static Iterator<LivingEntity> aci$slamTargets(Iterator<LivingEntity> found,@Share("invert") LocalRef<SlayerArts.Striker> ref){
        return SchoolControl.invertLandingTargets(ref.get(),found);
    }
    @WrapOperation(method="tickInverts",at=@At(value="INVOKE",ordinal=0,target=MOTION))
    private static void aci$lift(LivingEntity t,double x,double y,double z,Operation<Void> stock,@Share("invert") LocalRef<SlayerArts.Striker> ref){
        if(SchoolControl.invertMotion(ref.get(),t,y,false))stock.call(t,x,y,z);
    }
    @WrapOperation(method="tickInverts",at=@At(value="INVOKE",ordinal=1,target=MOTION))
    private static void aci$slam(LivingEntity t,double x,double y,double z,Operation<Void> stock,@Share("invert") LocalRef<SlayerArts.Striker> ref){
        if(SchoolControl.invertMotion(ref.get(),t,y,true))stock.call(t,x,y,z);
    }
    @WrapOperation(method="tickInverts",at=@At(value="INVOKE",target=FORMS+"strike("+STRIKER+"Lnet/minecraft/world/entity/LivingEntity;FF)V"))
    private static void aci$impact(SlayerArts.Striker k,LivingEntity t,float damage,float effect,Operation<Void> stock){
        SchoolControl.invertImpact(k,t,damage,()->stock.call(k,t,damage,effect));
    }
}
