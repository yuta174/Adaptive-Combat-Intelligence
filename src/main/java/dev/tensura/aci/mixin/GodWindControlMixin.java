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
import net.minecraft.server.level.ServerLevel;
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
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.GodSlayerArts",remap=false)
abstract class GodWindControlMixin {
    @Shadow @Final private static List<?> SPIRALS,TORNADOS,SWEEPS,PILLARS,MARKS,STORMS;
    @Unique private static final String BASE="Lcom/github/hvnbael/trnightmare/ability/magic/slayer/";
    @Unique private static final String STRIKER=BASE+"SlayerArts$Striker;";
    @Unique private static final String STRIKER_GET="striker()"+STRIKER;
    @Unique private static final String ADD="Ljava/util/List;add(Ljava/lang/Object;)Z";
    @Unique private static final String SCAN="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";
    @Unique private static final String HIT=STRIKER+"hit(Lnet/minecraft/world/entity/LivingEntity;F)Z";
    @Unique private static final String PULSE=STRIKER+"pulse(Lnet/minecraft/world/entity/LivingEntity;F)Z";
    @Unique private static final String PUSH="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V";
    @Unique private static final String BURN=BASE+"SlayerArts;blackBurn("+STRIKER+"Lnet/minecraft/world/entity/LivingEntity;F)V";
    @Unique private static final String DIRECT="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit;";
    @Unique private static final String PUSHTYPE="(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V";
    @WrapOperation(method="startSpiral",at=@At(value="INVOKE",target=ADD))
    private static boolean aci$registerBoreas(List<?> list,Object task,Operation<Boolean> stock,
        @Local(argsOnly=true) SlayerArts.Striker k,@Local(ordinal=0) Vec3 dir,@Local(ordinal=1) Vec3 start){
        return SchoolControl.enqueue(k,task,Engine.BOREAS,null,start,start.add(dir.scale(SlayerArts.cfg().SkyBoreas.length)),
            SlayerArts.cfg().SkyBoreas.travelTicks,()->stock.call(list,task));
    }
    @WrapOperation(method="startTornado",at=@At(value="INVOKE",target=ADD))
    private static boolean aci$registerFeather(List<?> list,Object task,Operation<Boolean> stock,
        @Local(argsOnly=true) SlayerArts.Striker k,@Local(ordinal=0) Vec3 center){
        return SchoolControl.enqueue(k,task,Engine.FEATHER,null,center,center,
            SlayerArts.cfg().FeatherSpiral.durationTicks,()->stock.call(list,task));
    }
    @WrapOperation(method="startScythe",at=@At(value="INVOKE",target=ADD))
    private static boolean aci$registerSweep(List<?> list,Object task,Operation<Boolean> stock,
        @Local(argsOnly=true) SlayerArts.Striker k,@Local(ordinal=0) Vec3 dir){
        var start=k.caster().position();var c=SlayerArts.cfg().FireScythe;
        return SchoolControl.enqueue(k,task,Engine.SCYTHE,null,start,start.add(dir.scale(c.reach)),
            c.sweepTicks,()->stock.call(list,task));
    }
    @WrapOperation(method="startPillar",at=@At(value="INVOKE",target=ADD))
    private static boolean aci$registerPillar(List<?> list,Object task,Operation<Boolean> stock,
        @Local(argsOnly=true) SlayerArts.Striker k,@Local(ordinal=0) Vec3 center){
        var c=SlayerArts.cfg().ExplodingBrilliance;
        return SchoolControl.enqueue(k,task,Engine.PILLAR,null,center,center,
            c.delayTicks+c.durationTicks,()->stock.call(list,task));
    }
    @Inject(method="tickSweeps",at=@At("HEAD"))
    private static void aci$pruneSweep(MinecraftServer s,CallbackInfo ci){SchoolControl.sweep(SWEEPS,s,Engine.SCYTHE);}
    @Inject(method="tickPillars",at=@At("HEAD"))
    private static void aci$prunePillar(MinecraftServer s,CallbackInfo ci){SchoolControl.sweep(PILLARS,s,Engine.PILLAR);}
    @ModifyExpressionValue(method="tickSweeps",at=@At(value="INVOKE",ordinal=0,target=BASE+"GodSlayerArts$Sweep;"+STRIKER_GET))
    private static SlayerArts.Striker aci$sweepKey(SlayerArts.Striker k,@Share("quietFire") LocalRef<SlayerArts.Striker> ref){ref.set(k);return k;}
    @ModifyExpressionValue(method="tickPillars",at=@At(value="INVOKE",ordinal=0,target=BASE+"GodSlayerArts$Pillar;"+STRIKER_GET))
    private static SlayerArts.Striker aci$pillarKey(SlayerArts.Striker k,@Share("quietFire") LocalRef<SlayerArts.Striker> ref){ref.set(k);return k;}
    @ModifyExpressionValue(method="tickSweeps",at=@At(value="INVOKE",target=SCAN))
    private static List<LivingEntity> aci$sweepList(List<LivingEntity> stock,@Share("quietFire") LocalRef<SlayerArts.Striker> ref){
        return SchoolControl.windTargets(ref.get(),Engine.SCYTHE,stock);
    }
    @ModifyExpressionValue(method="tickPillars",at=@At(value="INVOKE",target=SCAN))
    private static List<LivingEntity> aci$pillarList(List<LivingEntity> stock,@Share("quietFire") LocalRef<SlayerArts.Striker> ref){
        return SchoolControl.windTargets(ref.get(),Engine.PILLAR,stock);
    }
    @WrapOperation(method="tickSweeps",at=@At(value="INVOKE",target=HIT))
    private static boolean aci$sweepHit(SlayerArts.Striker k,LivingEntity t,float d,Operation<Boolean> stock){
        return SchoolControl.windHit(k,t,d,Engine.SCYTHE,()->stock.call(k,t,d));
    }
    @WrapOperation(method="tickPillars",at=@At(value="INVOKE",target=PULSE))
    private static boolean aci$pillarHit(SlayerArts.Striker k,LivingEntity t,float d,Operation<Boolean> stock){
        return SchoolControl.windHit(k,t,d,Engine.PILLAR,()->stock.call(k,t,d));
    }
    @WrapOperation(method="tickSweeps",at=@At(value="INVOKE",target=BURN))
    private static void aci$sweepBurn(SlayerArts.Striker k,LivingEntity t,float seconds,Operation<Void> stock){
        if(SchoolControl.fireBurn(k,t,seconds,Engine.SCYTHE))stock.call(k,t,seconds);
    }
    @WrapOperation(method="tickPillars",at=@At(value="INVOKE",target=BURN))
    private static void aci$pillarBurn(SlayerArts.Striker k,LivingEntity t,float seconds,Operation<Void> stock){
        if(SchoolControl.fireBurn(k,t,seconds,Engine.PILLAR))stock.call(k,t,seconds);
    }
    @WrapOperation(method="tickSweeps",at=@At(value="INVOKE",target=DIRECT+"push"+PUSHTYPE))
    private static void aci$sweepPush(LivingEntity t,Vec3 v,double motion,Operation<Void> stock,@Share("quietFire") LocalRef<SlayerArts.Striker> ref){
        if(SchoolControl.windPush(ref.get(),t,Engine.SCYTHE))stock.call(t,v,motion);
    }
    @WrapOperation(method="tickPillars",at=@At(value="INVOKE",target=PUSH))
    private static void aci$pillarPush(LivingEntity t,double x,double y,double z,Operation<Void> stock,@Share("quietFire") LocalRef<SlayerArts.Striker> ref){
        if(SchoolControl.windPush(ref.get(),t,Engine.PILLAR))stock.call(t,x,y,z);
    }
    @WrapOperation(method="markWrath",at=@At(value="INVOKE",target=DIRECT+"lookTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$wrathPick(LivingEntity a,double n,Operation<LivingEntity> stock){
        return SchoolControl.pick(a,stock.call(a,n),Engine.WRATH);
    }
    @WrapOperation(method="markWrath",at=@At(value="INVOKE",target=ADD))
    private static boolean aci$registerWrath(List<?> list,Object task,Operation<Boolean> stock,
        @Local(argsOnly=true) SlayerArts.Striker k,@Local(ordinal=1) LivingEntity target,@Local(ordinal=0) int delay){
        return SchoolControl.enqueue(k,task,Engine.WRATH,target,null,null,delay,()->stock.call(list,task));
    }
    @WrapOperation(method="startStorm",at=@At(value="INVOKE",target=ADD))
    private static boolean aci$registerCalamity(List<?> list,Object task,Operation<Boolean> stock,
        @Local(argsOnly=true) SlayerArts.Striker k,@Local(ordinal=0) Vec3 center){
        return SchoolControl.enqueue(k,task,Engine.CALAMITY,null,center,center,
            SlayerArts.cfg().LightningCalamity.durationTicks,()->stock.call(list,task));
    }
    @Inject(method="tickMarks",at=@At("HEAD"))
    private static void aci$pruneWrath(MinecraftServer s,CallbackInfo ci){SchoolControl.sweep(MARKS,s,Engine.WRATH);}
    @Inject(method="tickStorms",at=@At("HEAD"))
    private static void aci$pruneCalamity(MinecraftServer s,CallbackInfo ci){SchoolControl.sweep(STORMS,s,Engine.CALAMITY);}
    @ModifyExpressionValue(method={"tickMarks","callBolts"},at=@At(value="INVOKE",ordinal=0,target=BASE+"GodSlayerArts$Mark;"+STRIKER_GET))
    private static SlayerArts.Striker aci$wrathKey(SlayerArts.Striker k,@Share("wrath") LocalRef<SlayerArts.Striker> ref){ref.set(k);return k;}
    @ModifyExpressionValue(method="tickStorms",at=@At(value="FIELD",ordinal=0,target=BASE+"GodSlayerArts$Storm;striker:"+STRIKER,
        opcode=org.objectweb.asm.Opcodes.GETFIELD))
    private static SlayerArts.Striker aci$calamityKey(SlayerArts.Striker k,@Share("calamity") LocalRef<SlayerArts.Striker> ref){ref.set(k);return k;}
    @ModifyExpressionValue(method={"tickMarks","callBolts"},at=@At(value="INVOKE",target=SCAN))
    private static List<LivingEntity> aci$wrathExtras(List<LivingEntity> stock,@Share("wrath") LocalRef<SlayerArts.Striker> ref){
        return SchoolControl.wrathExtras(ref.get(),stock);
    }
    @ModifyExpressionValue(method="tickStorms",at=@At(value="INVOKE",target=SCAN))
    private static List<LivingEntity> aci$calamityList(List<LivingEntity> stock,@Share("calamity") LocalRef<SlayerArts.Striker> ref){
        return SchoolControl.windTargets(ref.get(),Engine.CALAMITY,stock);
    }
    @WrapOperation(method={"tickMarks","callBolts"},at=@At(value="INVOKE",target=PULSE))
    private static boolean aci$wrathHit(SlayerArts.Striker k,LivingEntity t,float d,Operation<Boolean> stock){
        return SchoolControl.windHit(k,t,d,Engine.WRATH,()->stock.call(k,t,d));
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",target=PULSE))
    private static boolean aci$calamityHit(SlayerArts.Striker k,LivingEntity t,float d,Operation<Boolean> stock){
        return SchoolControl.windHit(k,t,d,Engine.CALAMITY,()->stock.call(k,t,d));
    }
    @Inject(method="tickSpirals",at=@At("HEAD"))
    private static void aci$pruneBoreas(MinecraftServer s,CallbackInfo ci){SchoolControl.sweep(SPIRALS,s,Engine.BOREAS);}
    @Inject(method="tickTornados",at=@At("HEAD"))
    private static void aci$pruneFeather(MinecraftServer s,CallbackInfo ci){SchoolControl.sweep(TORNADOS,s,Engine.FEATHER);}
    @ModifyExpressionValue(method="tickSpirals",at=@At(value="INVOKE",ordinal=0,target=BASE+"GodSlayerArts$Spiral;"+STRIKER_GET))
    private static SlayerArts.Striker aci$boreasKey(SlayerArts.Striker k,@Share("wind") LocalRef<SlayerArts.Striker> ref){ref.set(k);return k;}
    @ModifyExpressionValue(method="tickTornados",at=@At(value="INVOKE",ordinal=0,target=BASE+"GodSlayerArts$Tornado;"+STRIKER_GET))
    private static SlayerArts.Striker aci$featherKey(SlayerArts.Striker k,@Share("wind") LocalRef<SlayerArts.Striker> ref){ref.set(k);return k;}
    @ModifyExpressionValue(method="tickSpirals",at=@At(value="INVOKE",target=DIRECT+"along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$boreasList(List<LivingEntity> stock,@Share("wind") LocalRef<SlayerArts.Striker> ref){
        return SchoolControl.windTargets(ref.get(),Engine.BOREAS,stock);
    }
    @ModifyExpressionValue(method="tickTornados",at=@At(value="INVOKE",target=SCAN))
    private static List<LivingEntity> aci$featherList(List<LivingEntity> stock,@Share("wind") LocalRef<SlayerArts.Striker> ref){
        return SchoolControl.windTargets(ref.get(),Engine.FEATHER,stock);
    }
    @WrapOperation(method="chain",at=@At(value="INVOKE",target=DIRECT+"lookTarget(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$thunderFirst(LivingEntity a,double n,Operation<LivingEntity> stock){
        return SchoolControl.pick(a,stock.call(a,n),Engine.THUNDER);
    }
    @ModifyExpressionValue(method="chain",at=@At(value="INVOKE",target=SCAN))
    private static List<LivingEntity> aci$thunderNoBounces(List<LivingEntity> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        return SchoolControl.thunderBounces(k,stock);
    }
    @WrapOperation(method="chain",at=@At(value="INVOKE",target=HIT))
    private static boolean aci$thunderHit(SlayerArts.Striker k,LivingEntity t,float d,Operation<Boolean> stock){
        return SchoolControl.windHit(k,t,d,Engine.THUNDER,()->stock.call(k,t,d));
    }
    @ModifyExpressionValue(method="dance",at=@At(value="INVOKE",target=SCAN))
    private static List<LivingEntity> aci$danceList(List<LivingEntity> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        return SchoolControl.windTargets(k,Engine.DANCE,stock);
    }
    @WrapOperation(method="dance",at=@At(value="INVOKE",target=HIT))
    private static boolean aci$danceHit(SlayerArts.Striker k,LivingEntity t,float d,Operation<Boolean> stock){
        return SchoolControl.windHit(k,t,d,Engine.DANCE,()->stock.call(k,t,d));
    }
    @WrapOperation(method="tickSpirals",at=@At(value="INVOKE",target=HIT))
    private static boolean aci$boreasHit(SlayerArts.Striker k,LivingEntity t,float d,Operation<Boolean> stock){
        return SchoolControl.windHit(k,t,d,Engine.BOREAS,()->stock.call(k,t,d));
    }
    @WrapOperation(method="tickTornados",at=@At(value="INVOKE",target=PULSE))
    private static boolean aci$featherHit(SlayerArts.Striker k,LivingEntity t,float d,Operation<Boolean> stock){
        return SchoolControl.windHit(k,t,d,Engine.FEATHER,()->stock.call(k,t,d));
    }
    @WrapOperation(method="dance",at=@At(value="INVOKE",target=DIRECT+"pushFrom"+PUSHTYPE))
    private static void aci$dancePush(LivingEntity t,Vec3 v,double d,Operation<Void> stock,@Local(argsOnly=true) SlayerArts.Striker k){
        if(SchoolControl.windPush(k,t,Engine.DANCE))stock.call(t,v,d);
    }
    @WrapOperation(method="tickSpirals",at=@At(value="INVOKE",target=DIRECT+"push"+PUSHTYPE))
    private static void aci$boreasPush(LivingEntity t,Vec3 v,double d,Operation<Void> stock,@Share("wind") LocalRef<SlayerArts.Striker> ref){
        if(SchoolControl.windPush(ref.get(),t,Engine.BOREAS))stock.call(t,v,d);
    }
    @WrapOperation(method="tickSpirals",at=@At(value="INVOKE",target=PUSH))
    private static void aci$boreasLift(LivingEntity t,double x,double y,double z,Operation<Void> stock,@Share("wind") LocalRef<SlayerArts.Striker> ref){
        if(SchoolControl.windPush(ref.get(),t,Engine.BOREAS))stock.call(t,x,y,z);
    }
    @WrapOperation(method="tickTornados",at=@At(value="INVOKE",target=PUSH))
    private static void aci$featherPull(LivingEntity t,double x,double y,double z,Operation<Void> stock,@Share("wind") LocalRef<SlayerArts.Striker> ref){
        if(SchoolControl.windPush(ref.get(),t,Engine.FEATHER))stock.call(t,x,y,z);
    }
}
