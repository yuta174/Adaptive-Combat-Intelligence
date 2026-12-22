package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets=GrimoireBursts.VOID+"GravitonCrushMagic",remap=false)
public abstract class ScopedVoidMagicCrushHitMixin {
    @WrapOperation(method="crush",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/entity/voidserpent/VoidTargets;around(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;D)Ljava/util/List;"))
    private static List<LivingEntity> aci$onlyOriginal(ServerLevel w,LivingEntity caster,Entity exclude,Vec3 p,double radius,
                                    Operation<List<LivingEntity>> stock){
        return GrimoireBursts.voidVictims(w,caster,p,radius,()->stock.call(w,caster,exclude,p,radius));
    }
    @WrapOperation(method="crush",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean aci$realNativeHurt(LivingEntity t,DamageSource source,float d,Operation<Boolean> stock){
        return GrimoireBursts.voidDirectHit(t,source,d,()->stock.call(t,source,d));
    }
    @WrapOperation(method="crush",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I",opcode=Opcodes.PUTFIELD))
    private static void aci$realNativeMark(LivingEntity t,int time,Operation<Void> stock){if(GrimoireBursts.voidDirectMark(t))stock.call(t,time);}
}
