package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$ChaosStorm",remap=false)
public abstract class GrimoireScheduledChaosMixin {
    private static final String PICK="Lcom/github/hvnbael/trnightmare/ability/magic/misc/MiscSpellTargets;";
    private static final String TASK="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;";
    @WrapOperation(method="cast",at=@At(value="INVOKE",target=TASK+"schedule(ILjava/lang/Runnable;)V"))
    private void aci$ownWarnings(int delay,Runnable task,Operation<Void> stock){
        GrimoireBursts.schedule(delay,task,(ticks,fn)->stock.call(ticks,fn));
    }
    @WrapOperation(method="lambda$cast$1",at=@At(value="INVOKE",target=TASK+"schedule(ILjava/lang/Runnable;)V"))
    private static void aci$warningOwnsPillar(int delay,Runnable task,Operation<Void> stock){
        GrimoireBursts.schedule(delay,task,(ticks,fn)->stock.call(ticks,fn));
    }
    @WrapOperation(method="erupt",at=@At(value="INVOKE",target=PICK+"enemiesNear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;DZ)Ljava/util/List;"))
    private static List<LivingEntity> aci$originalFoe(ServerLevel w,LivingEntity a,Vec3 p,double range,boolean other,Operation<List<LivingEntity>> stock){
        return GrimoireBursts.targets(w,a,p,range,()->stock.call(w,a,p,range,other));
    }
    @WrapOperation(method="erupt",at=@At(value="INVOKE",target=TASK+"strike(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private static void aci$pillar(LivingEntity t,DamageSource d,float hit,Operation<Void> stock){
        GrimoireBursts.groundStrike(t,d,hit,()->stock.call(t,d,hit));
    }
    @WrapOperation(method="erupt",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;igniteForTicks(I)V"))
    private static void aci$burn(LivingEntity t,int ticks,Operation<Void> stock){
        if(GrimoireBursts.groundBurn(t,ticks))stock.call(t,ticks);
    }
}
