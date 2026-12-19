package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.List;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=GrimoireBursts.CRYSTAL+"CrystalMagic",remap=false)
public abstract class ScopedCrystalEffectsMixin {
    private static final String C="Lcom/github/hvnbael/trnightmare/ability/magic/crystal/CrystalMagic";
    private static final String CLIP="Lnet/minecraft/server/level/ServerLevel;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;";
    private static final String HIT="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FZ)Z";
    private static final String ALONG=C+";along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;DLnet/minecraft/world/entity/LivingEntity;)Ljava/util/List;";
    @Inject(method="firePrism",at=@At("HEAD"))
    private static void aci$prismStart(ServerLevel w,LivingEntity a,DamageSource d,float damage,float split,long seed,CallbackInfo ci){
        GrimoireBursts.prismPreflight(w,a,d,damage,split);
    }
    @WrapOperation(method="firePrism",at=@At(value="INVOKE",target=CLIP,ordinal=0))
    private static BlockHitResult aci$firstClip(ServerLevel w,ClipContext c,Operation<BlockHitResult> stock){
        return GrimoireBursts.prismClip(w,c,true,()->stock.call(w,c));
    }
    @WrapOperation(method="firePrism",at=@At(value="INVOKE",target=CLIP,ordinal=1))
    private static BlockHitResult aci$splitClip(ServerLevel w,ClipContext c,Operation<BlockHitResult> stock){
        return GrimoireBursts.prismClip(w,c,false,()->stock.call(w,c));
    }
    @WrapOperation(method="firePrism",at=@At(value="INVOKE",target=ALONG,ordinal=0))
    private static List<LivingEntity> aci$first(ServerLevel w,LivingEntity a,Vec3 from,Vec3 to,double radius,LivingEntity except,
                                                 Operation<List<LivingEntity>> stock){
        return GrimoireBursts.prismContact(w,a,true,()->stock.call(w,a,from,to,radius,except));
    }
    @WrapOperation(method="firePrism",at=@At(value="INVOKE",target=ALONG,ordinal=1))
    private static List<LivingEntity> aci$split(ServerLevel w,LivingEntity a,Vec3 from,Vec3 to,double radius,LivingEntity except,
                                                 Operation<List<LivingEntity>> stock){
        return GrimoireBursts.prismContact(w,a,false,()->stock.call(w,a,from,to,radius,except));
    }
    @WrapOperation(method="firePrism",at=@At(value="INVOKE",target=HIT))
    private static boolean aci$beamHurt(LivingEntity t,DamageSource d,float damage,boolean reset,Operation<Boolean> stock){
        return GrimoireBursts.prismHit(t,d,damage,()->stock.call(t,d,damage,reset));
    }
    @WrapOperation(method="startStorm",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$admit(List<?> list,Object our,Operation<Boolean> stock,ServerLevel w,LivingEntity a,DamageSource d,Vec3 p,float n,float burst,long seed){
        return GrimoireBursts.admitCrystalStorm(list,our,w,a,d,p,n,burst,()->stock.call(list,our));
    }
    @Inject(method="tickStorms",at=@At("HEAD"))
    private static void aci$prune(MinecraftServer server,CallbackInfo ci){GrimoireBursts.pruneStellar(server,4);}
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",target=C+";wave("+C+"$Storm;Lcom/github/hvnbael/trnightmare/config/ability/magic/NightmareCrystalMagicConfig$CrystalShardStorm;)V"))
    private static void aci$wave(@Coerce Object record,@Coerce Object config,Operation<Void> stock){
        GrimoireBursts.stellarTick(record,4,()->stock.call(record,config));
    }
    @WrapOperation(method="wave",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$waveTargets(ServerLevel w,Class<T> clazz,AABB box,Predicate<? super T> chosen,Operation<List<T>> stock){
        return GrimoireBursts.stellarTargets(()->stock.call(w,clazz,box,chosen));
    }
    @WrapOperation(method="wave",at=@At(value="INVOKE",target=HIT))
    private static boolean aci$waveHurt(LivingEntity t,DamageSource d,float amount,boolean reset,Operation<Boolean> stock){
        return GrimoireBursts.stellarHurt(t,d,amount,()->stock.call(t,d,amount,reset));
    }
    @WrapOperation(method="tickStorms",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/SplitMagicDamage;blast(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DFLnet/minecraft/world/damagesource/DamageSource;DLjava/util/function/Predicate;)Ljava/util/List;"))
    private static List<LivingEntity> aci$finale(ServerLevel w,LivingEntity a,Vec3 p,double r,float dmg,DamageSource d,double k,
                                                 Predicate<LivingEntity> filter,Operation<List<LivingEntity>> stock){
        return GrimoireBursts.crystalFinish(w,a,d,p,r,dmg,k,filter,scoped->stock.call(w,a,p,r,dmg,d,k,scoped));
    }
}
