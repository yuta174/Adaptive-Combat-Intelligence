package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.light.dragon.WhiteDragonMagic;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=GrimoireBursts.WHITE+"WhiteDragonMagic",remap=false)
public abstract class ScopedWhiteDragonEffectsMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/light/dragon/WhiteDragonMagic";
    private static final String HIT=M+";hurt("+M+"$Cast;Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/resources/ResourceKey;Z)Z";
    private static final String QUERY="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";
    @Inject(method="startBreath",at=@At("HEAD"))
    private static void aci$neverReplace(ServerLevel w,WhiteDragonMagic.Cast c,float p,CallbackInfo ci){
        GrimoireBursts.whiteBreathPreflight(c,w);
    }
    @WrapOperation(method="startBreath",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$leaseBreath(List<Object> queue,Object rec,Operation<Boolean> stock,
                                          ServerLevel w,WhiteDragonMagic.Cast c,float p){
        return GrimoireBursts.admitWhiteBreath(queue,rec,w,c,()->stock.call(queue,rec));
    }
    @Inject(method="tickBreaths",at=@At("HEAD"))
    private static void aci$sweep(MinecraftServer s,CallbackInfo ci){
        GrimoireBursts.sweepWhiteBreaths(ScopedWhiteDragonState.aci$breaths(),s);
    }
    @WrapOperation(method="tickBreaths",at=@At(value="INVOKE",target=M+"$Breath;level()Lnet/minecraft/server/level/ServerLevel;",ordinal=0))
    private static ServerLevel aci$currentRecord(@Coerce Object rec,Operation<ServerLevel> stock,
                                        @Share("aci$whiteBreath") LocalRef<Object> cur){
        cur.set(rec);return stock.call(rec);
    }
    @WrapOperation(method="roar",at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$roarList(ServerLevel w,Class<T> type,AABB box,
                 Predicate<? super T> pred,Operation<List<T>> stock,ServerLevel level,WhiteDragonMagic.Cast c,float n,long seed){
        return GrimoireBursts.whiteRoarTargets(c,w,type,()->stock.call(w,type,box,pred));
    }
    @WrapOperation(method="tickBreaths",at=@At(value="INVOKE",target=QUERY))
    private static <T extends Entity> List<T> aci$breathList(ServerLevel w,Class<T> type,AABB box,
                 Predicate<? super T> pred,Operation<List<T>> stock,@Share("aci$whiteBreath") LocalRef<Object> cur){
        return GrimoireBursts.whiteBreathTargets(cur.get(),w,type,()->stock.call(w,type,box,pred));
    }
    @WrapOperation(method={"roar","nova","claw"},at=@At(value="INVOKE",target=HIT),require=3)
    private static boolean aci$directHit(WhiteDragonMagic.Cast c,LivingEntity t,float n,ResourceKey<?> element,
                                              boolean reset,Operation<Boolean> stock){
        return GrimoireBursts.whiteHurt(c,t,n,element,reset,null,()->stock.call(c,t,n,element,reset));
    }
    @WrapOperation(method="tickBreaths",at=@At(value="INVOKE",target=HIT))
    private static boolean aci$breathHit(WhiteDragonMagic.Cast c,LivingEntity t,float n,ResourceKey<?> element,
                        boolean reset,Operation<Boolean> stock,@Share("aci$whiteBreath") LocalRef<Object> cur){
        return GrimoireBursts.whiteHurt(c,t,n,element,reset,cur.get(),()->stock.call(c,t,n,element,reset));
    }
    @WrapOperation(method="nova",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic;pushAlong(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$novaPush(LivingEntity t,Vec3 v,double amount,Operation<Void> stock){
        if(GrimoireBursts.whiteNovaPush(t,v,amount))stock.call(t,v,amount);
    }
    @WrapOperation(method="tickBreaths",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$weakness(LivingEntity t,MobEffectInstance e,Entity source,Operation<Boolean> stock,
                                      @Share("aci$whiteBreath") LocalRef<Object> cur){
        return GrimoireBursts.whiteWeakness(cur.get(),t,e,source,()->stock.call(t,e,source));
    }
}
