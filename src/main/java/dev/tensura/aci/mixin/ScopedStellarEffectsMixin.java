package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import java.util.List;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=GrimoireBursts.STELLAR+"StellarMagic",remap=false)
public abstract class ScopedStellarEffectsMixin {
    private static final String B="Lcom/github/hvnbael/trnightmare/ability/magic/space/star/StellarMagic";
    private static final String S="Lcom/github/hvnbael/trnightmare/config/ability/magic/NightmareStellarMagicConfig$";
    @WrapOperation(method="startBlackStar",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$admitBlackStar(List<?> list,Object own,Operation<Boolean> stock,ServerLevel w,LivingEntity a,DamageSource d,Vec3 p,float damage,long seed){
        return GrimoireBursts.admitStellar(list,own,1,w,a,d,p,damage,()->stock.call(list,own));
    }
    @Inject(method="tickBlackStars",at=@At("HEAD"))
    private static void aci$pruneBlackStar(MinecraftServer server,CallbackInfo ci){GrimoireBursts.pruneStellar(server,1);}
    @WrapOperation(method="tickBlackStars",at=@At(value="INVOKE",target=B+";pull(Lnet/minecraft/server/level/ServerLevel;"+B+"$BlackStar;"+S+"BlackStar;)V"))
    private static void aci$pull(ServerLevel w,@Coerce Object own,@Coerce Object config,Operation<Void> stock){
        GrimoireBursts.stellarTick(own,1,()->stock.call(w,own,config));
    }
    @WrapOperation(method="tickBlackStars",at=@At(value="INVOKE",target=B+";implode(Lnet/minecraft/server/level/ServerLevel;"+B+"$BlackStar;"+S+"BlackStar;)V"))
    private static void aci$implode(ServerLevel w,@Coerce Object own,@Coerce Object config,Operation<Void> stock){
        GrimoireBursts.stellarTick(own,1,()->stock.call(w,own,config));
    }
    @WrapOperation(method="startMeteor",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$admitMeteor(List<?> list,Object own,Operation<Boolean> stock,ServerLevel w,LivingEntity a,DamageSource d,Vec3 p,float damage,long seed){
        return GrimoireBursts.admitStellar(list,own,2,w,a,d,p,damage,()->stock.call(list,own));
    }
    @Inject(method="tickMeteors",at=@At("HEAD"))
    private static void aci$pruneMeteor(MinecraftServer server,CallbackInfo ci){GrimoireBursts.pruneStellar(server,2);}
    @WrapOperation(method="tickMeteors",at=@At(value="INVOKE",target=B+";meteorImpact(Lnet/minecraft/server/level/ServerLevel;"+B+"$Meteor;"+S+"FallingHeaven;)V"))
    private static void aci$meteorImpact(ServerLevel w,@Coerce Object own,@Coerce Object config,Operation<Void> stock){
        GrimoireBursts.stellarTick(own,2,()->stock.call(w,own,config));
    }
    @WrapOperation(method="startJudgement",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$admitJudgement(List<?> list,Object own,Operation<Boolean> stock,ServerLevel w,LivingEntity a,DamageSource d,Vec3 p,float yaw,float damage,long seed){
        return GrimoireBursts.admitStellar(list,own,3,w,a,d,p,damage,()->stock.call(list,own));
    }
    @Inject(method="tickJudgements",at=@At("HEAD"))
    private static void aci$pruneJudgement(MinecraftServer server,CallbackInfo ci){GrimoireBursts.pruneStellar(server,3);}
    @WrapOperation(method="tickJudgements",at=@At(value="INVOKE",target=B+";firePillar("+B+"$Judgement;Lnet/minecraft/world/phys/Vec3;"+S+"SevenStarJudgement;)V"))
    private static void aci$firePillar(@Coerce Object own,Vec3 point,@Coerce Object config,Operation<Void> stock){
        GrimoireBursts.stellarTick(own,3,()->stock.call(own,point,config));
    }
    @WrapOperation(method={"pull","meteorImpact","firePillar"},at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$scope(ServerLevel w,Class<T> t,AABB area,Predicate<? super T> check,Operation<List<T>> stock){
        return GrimoireBursts.stellarTargets(()->stock.call(w,t,area,check));
    }
    @WrapOperation(method={"meteorImpact","implode"},at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;blast(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DFLnet/minecraft/world/damagesource/DamageSource;DLjava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$blast(ServerLevel w,LivingEntity a,Vec3 p,double r,float damage,DamageSource d,double k,
                                               Predicate<LivingEntity> check,Operation<List<LivingEntity>> stock){
        if(!GrimoireBursts.stellarBlast(a,d))return stock.call(w,a,p,r,damage,d,k,check);
        return stock.call(w,a,p,r,damage,d,k,(Predicate<LivingEntity>)(t->GrimoireBursts.stellarPredicate(t,check)));
    }
    @WrapOperation(method={"meteorImpact","firePillar"},at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z"))
    private static boolean aci$direct(LivingEntity t,DamageSource d,float damage,boolean reset,Operation<Boolean> stock){
        return GrimoireBursts.stellarHurt(t,d,damage,()->stock.call(t,d,damage,reset));
    }
    @WrapOperation(method="meteorImpact",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ExplosionBlasts;push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$shockPush(LivingEntity t,Vec3 p,double strength,Operation<Void> stock){
        if(GrimoireBursts.stellarWrite(t))stock.call(t,p,strength);
    }
    @WrapOperation(method="pull",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private static void aci$pullWrite(LivingEntity t,Vec3 v,Operation<Void> stock){
        if(GrimoireBursts.stellarWrite(t))stock.call(t,v);
    }
}
