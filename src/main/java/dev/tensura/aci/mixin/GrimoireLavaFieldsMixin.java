package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.fire.lava.LavaMagic;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.GrimoireBursts;
import dev.tensura.aci.ScopedLavaAssault;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo @Mixin(targets=GrimoireBursts.LAVA+"LavaMagic",remap=false)
public abstract class GrimoireLavaFieldsMixin {
    private static final String L="Lcom/github/hvnbael/trnightmare/ability/magic/fire/lava/LavaMagic";
    @WrapOperation(method="startPool",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$pool(List<?> queue,Object rec,Operation<Boolean> stock,ServerLevel w,LavaMagic.Striker c,Vec3 at,double r,int life,long seed){
        return ScopedLavaAssault.insertPool(rec,w,c,at,r,life,()->GrimoireBursts.admitLava(queue,rec,w,c,at,r,life,true,()->stock.call(queue,rec)));
    }
    @WrapOperation(method="startFlow",at=@At(value="INVOKE",target="Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean aci$flow(List<?> queue,Object rec,Operation<Boolean> stock,ServerLevel w,LavaMagic.Striker c,long seed){
        return GrimoireBursts.admitLava(queue,rec,w,c,null,0,0,false,()->stock.call(queue,rec));
    }
    @Inject(method="tickPools",at=@At("HEAD"))
    private static void aci$prunePools(MinecraftServer s,CallbackInfo ci){ScopedLavaAssault.prunePools(s);GrimoireBursts.pruneLava(s,true);}
    @Inject(method="tickFlows",at=@At("HEAD"))
    private static void aci$pruneFlows(MinecraftServer s,CallbackInfo ci){GrimoireBursts.pruneLava(s,false);}
    @WrapOperation(method="tickPools",at=@At(value="INVOKE",target=L+"$Pool;level()Lnet/minecraft/server/level/ServerLevel;",ordinal=0))
    private static ServerLevel aci$getPool(@Coerce Object b,Operation<ServerLevel> stock,@Share("aci$lava") LocalRef<Object> cur){
        cur.set(b);return stock.call(b);
    }
    @WrapOperation(method="tickFlows",at=@At(value="FIELD",target=L+"$Flow;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$getFlow(@Coerce Object b,Operation<ServerLevel> stock,@Share("aci$lava") LocalRef<Object> cur){
        cur.set(b);return stock.call(b);
    }
    @WrapOperation(method="tickPools",at=@At(value="INVOKE",target=L+";enemiesIn(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DDD)Ljava/util/List;"))
    private static List<LivingEntity> aci$poolHit(ServerLevel w,LivingEntity a,Vec3 center,double r,double below,double above,
             Operation<List<LivingEntity>> stock,@Share("aci$lava") LocalRef<Object> cur){
        return ScopedLavaAssault.poolTargets(cur.get(),()->GrimoireBursts.lavaTargets(cur.get(),w,()->stock.call(w,a,center,r,below,above)));
    }
    @WrapOperation(method="tickFlows",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <E extends Entity> List<E> aci$flowHit(ServerLevel w,Class<E> t,AABB box,Predicate<? super E> check,
             Operation<List<E>> stock,@Share("aci$lava") LocalRef<Object> cur){
        return GrimoireBursts.lavaTargets(cur.get(),w,()->stock.call(w,t,box,check));
    }
    @WrapOperation(method={"tickFlows","tickPools"},at=@At(value="INVOKE",target=L+"$Striker;hit(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$actualHeat(LavaMagic.Striker c,LivingEntity t,float n,Operation<Boolean> stock,@Share("aci$lava") LocalRef<Object> cur){
        var eruption=ScopedLavaAssault.poolFrame(cur.get());
        if(eruption!=null)return ScopedLavaAssault.strike(eruption,c,t,n,()->stock.call(c,t,n));
        return GrimoireBursts.lavaHit(cur.get(),c,t,n,()->stock.call(c,t,n));
    }
    @WrapOperation(method={"tickFlows","tickPools"},at=@At(value="INVOKE",target=L+";ignite(Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private static void aci$burn(LivingEntity t,float seconds,Operation<Void> stock,@Share("aci$lava") LocalRef<Object> cur){
        var eruption=ScopedLavaAssault.poolFrame(cur.get());
        if(eruption!=null){ScopedLavaAssault.ignite(eruption,t,seconds,()->stock.call(t,seconds));return;}
        if(GrimoireBursts.lavaWrite(cur.get(),t,true))stock.call(t,seconds);
    }
    @WrapOperation(method="tickFlows",at=@At(value="INVOKE",target=L+";shove(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DD)V"))
    private static void aci$flowPush(LivingEntity t,Vec3 dir,double scale,double y,Operation<Void> stock,@Share("aci$lava") LocalRef<Object> cur){
        if(GrimoireBursts.lavaWrite(cur.get(),t,false))stock.call(t,dir,scale,y);
    }
    @WrapOperation(method="tickPools",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$poolSlow(LivingEntity t,MobEffectInstance e,Entity a,Operation<Boolean> stock,@Share("aci$lava") LocalRef<Object> cur){
        var eruption=ScopedLavaAssault.poolFrame(cur.get());
        return ScopedLavaAssault.poolSlow(eruption,t,e,a,()->GrimoireBursts.lavaSlow(cur.get(),t,e,a)&&stock.call(t,e,a));
    }
}
