package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets=GrimoireBursts.LIGHTNING_DRAGON+"LightningDragonMagic",remap=false)
public abstract class ScopedElementalDragonLightningMixin {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/lightning/lightningdragon/LightningDragonMagic";
    private static final String KIT="Lcom/github/hvnbael/trnightmare/ability/magic/DragonSlayerKit";
    @WrapOperation(method="roar",at=@At(value="INVOKE",
        target=KIT+";along(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$lineOnly(ServerLevel w,LivingEntity a,Vec3 from,Vec3 end,double width,
                                    Operation<List<LivingEntity>> stock,ServerLevel level,DragonSlayerKit.Striker c){
        return GrimoireBursts.lightningLine(c,w,a,width,()->stock.call(w,a,from,end,width));
    }
    @WrapOperation(method="roar",at=@At(value="INVOKE",target=KIT+"$Striker;hit(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean aci$onlyHit(DragonSlayerKit.Striker c,LivingEntity t,float d,Operation<Boolean> stock){
        return GrimoireBursts.elementalDragonHit(c,t,d,null,()->stock.call(c,t,d));
    }
    @WrapOperation(method="roar",at=@At(value="INVOKE",
        target=M+";chain(Lnet/minecraft/server/level/ServerLevel;"+KIT+"$Striker;Lnet/minecraft/world/entity/LivingEntity;DIFLjava/util/Set;J)V"))
    private static void aci$skipForeignChains(ServerLevel w,DragonSlayerKit.Striker c,LivingEntity first,double range,int n,
                                             float damage,Set<?> visited,long seed,Operation<Void> stock){
        if(GrimoireBursts.elementalChain(c))stock.call(w,c,first,range,n,damage,visited,seed);
    }
}
