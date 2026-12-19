package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tensura.aci.ScopedPaper;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets=ScopedPaper.ART,remap=false)
public abstract class ScopedPaperEffectsMixin {
    private static final String ART="Lcom/github/hvnbael/trnightmare/ability/magic/misc/paper/PaperArt";
    private static final String BLAST="Lcom/github/hvnbael/trnightmare/ability/magic/fire/explosion/ExplosionBlasts;";
    private static final String ADD="Ljava/util/List;add(Ljava/lang/Object;)Z";
    @Inject(method="tickAll",at=@At("HEAD"))
    private static void aci$pruneBeforeMotion(MinecraftServer server,CallbackInfo ci){ScopedPaper.prune(server);}
    @WrapOperation(method="launchShuriken",at=@At(value="INVOKE",target=ADD))
    private static boolean aci$shot(List<Object> list,Object r,Operation<Boolean> stock,ServerLevel w,LivingEntity a,DamageSource d,float power){
        return ScopedPaper.admit(r,w,a,d,power,null,()->stock.call(list,r));
    }
    @WrapOperation(method="launchButterflies",at=@At(value="INVOKE",target=ADD,ordinal=2))
    private static boolean aci$seeker(List<Object> list,Object r,Operation<Boolean> stock,ServerLevel w,LivingEntity a,DamageSource d,float power){
        return ScopedPaper.admit(r,w,a,d,power,null,()->stock.call(list,r));
    }
    @WrapOperation(method="launchButterflies",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/misc/MiscSpellTargets;enemiesNear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DZ)Ljava/util/List;"))
    private static List<LivingEntity> aci$seekers(ServerLevel w,LivingEntity a,Vec3 center,double range,boolean other,Operation<List<LivingEntity>> stock){
        return ScopedPaper.seekers(a,stock.call(w,a,center,range,other));
    }
    @WrapOperation(method="startSea",at=@At(value="INVOKE",target=ADD))
    private static boolean aci$field(List<Object> list,Object r,Operation<Boolean> stock,ServerLevel w,LivingEntity a,DamageSource d,Vec3 center,float power,long seed){
        return ScopedPaper.admit(r,w,a,d,power,center,()->stock.call(list,r));
    }
    @WrapOperation(method="tickShuriken",at=@At(value="FIELD",target=ART+"$Shuriken;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$shotScope(@Coerce Object r,Operation<ServerLevel> stock,@Share("aci$paper") LocalRef<ScopedPaper.Lease> x){
        x.set(((ScopedPaper.Carrier)r).aci$paperLease());return stock.call(r);
    }
    @WrapOperation(method="tickButterflies",at=@At(value="FIELD",target=ART+"$Butterfly;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$seekScope(@Coerce Object r,Operation<ServerLevel> stock,@Share("aci$paper") LocalRef<ScopedPaper.Lease> x){
        x.set(((ScopedPaper.Carrier)r).aci$paperLease());return stock.call(r);
    }
    @WrapOperation(method="wave",at=@At(value="FIELD",target=ART+"$Sea;level:Lnet/minecraft/server/level/ServerLevel;",opcode=Opcodes.GETFIELD,ordinal=0))
    private static ServerLevel aci$waveScope(@Coerce Object r,Operation<ServerLevel> stock,@Share("aci$paper") LocalRef<ScopedPaper.Lease> x){
        x.set(((ScopedPaper.Carrier)r).aci$paperLease());return stock.call(r);
    }
    @WrapOperation(method="tickButterflies",at=@At(value="INVOKE",target=ART+";nearest("+ART+"$Butterfly;)Lnet/minecraft/world/entity/LivingEntity;"))
    private static LivingEntity aci$noRetarget(@Coerce Object r,Operation<LivingEntity> stock,@Share("aci$paper") LocalRef<ScopedPaper.Lease> x){
        return ScopedPaper.acquire(x.get(),()->stock.call(r));
    }
    @WrapOperation(method="wave",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static <T extends Entity> List<T> aci$waveTargets(ServerLevel l,Class<T> type,AABB b,Predicate<? super T> filter,
                        Operation<List<T>> stock,@Share("aci$paper") LocalRef<ScopedPaper.Lease> x){
        return ScopedPaper.fieldTargets(x.get(),stock.call(l,type,b,filter));
    }
    @WrapOperation(method={"tickShuriken","tickButterflies","wave"},at=@At(value="INVOKE",target=BLAST+"hurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$hurt(LivingEntity t,DamageSource d,float hit,Operation<Boolean> stock,@Share("aci$paper") LocalRef<ScopedPaper.Lease> x){
        return ScopedPaper.hurt(x.get(),t,d,hit,()->stock.call(t,d,hit));
    }
    @WrapOperation(method="tickButterflies",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$blind(LivingEntity t,MobEffectInstance effect,Entity a,Operation<Boolean> stock,@Share("aci$paper") LocalRef<ScopedPaper.Lease> x){
        return ScopedPaper.blind(x.get(),t,effect,a)&&stock.call(t,effect,a);
    }
    @WrapOperation(method="wave",at=@At(value="INVOKE",target=BLAST+"push(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;D)V"))
    private static void aci$push(LivingEntity t,Vec3 center,double amount,Operation<Void> stock,@Share("aci$paper") LocalRef<ScopedPaper.Lease> x){
        if(ScopedPaper.push(x.get(),t,amount))stock.call(t,center,amount);
    }
}
