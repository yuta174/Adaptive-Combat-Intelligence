package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpells$Zoltraak",remap=false)
public abstract class GrimoireLineZoltraakMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/greattomb/GreatTomb;schedule(ILjava/lang/Runnable;)V"))
    private void aci$ownBarrage(int delay,Runnable shot,Operation<Void> nativeSchedule){
        GrimoireBursts.schedule(delay,shot,(ticks,work)->nativeSchedule.call(ticks,work));
    }
    @WrapOperation(method="fire",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/misc/MiscSpellTargets;aimedEnemy(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$requireFoe(LivingEntity a,double ray,Operation<LivingEntity> nativeAim){
        return GrimoireBursts.lineAim(a,ray,()->nativeAim.call(a,ray));
    }
    @WrapOperation(method="fire",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/grimoire/GrimoireSpells;beam(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;DZLnet/minecraft/world/damagesource/DamageSource;F)V"))
    private void aci$line(ServerLevel w,LivingEntity a,Vec3 from,Vec3 to,double width,boolean pierce,DamageSource d,float damage,Operation<Void> nativeBeam){
        GrimoireBursts.castLine(w,a,from,to,width,pierce,d,damage,()->nativeBeam.call(w,a,from,to,width,pierce,d,damage));
    }
}
