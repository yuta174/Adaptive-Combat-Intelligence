package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.XzsIceHail;
import java.util.List;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
@Pseudo @Mixin(targets="com.maxime.infernoskills.server.IceHailServer",remap=false)
abstract class XzsIceHailFxMixin implements XzsIceHail.ScopedFx {
    @WrapMethod(method="tick")
    private boolean aci$tick(Operation<Boolean> o){return XzsIceHail.tick(this,()->o.call());}
    @WrapMethod(method="rain")
    private void aci$rain(Operation<Void> o){XzsIceHail.rain(this,()->o.call());}
    @WrapMethod(method="impact")
    private void aci$impact(Vec3 p,boolean wave,Operation<Void> o){XzsIceHail.impact(this,p,()->o.call(p,wave));}
    @WrapOperation(method="impact",at=@At(value="INVOKE",target="Lcom/maxime/infernoskills/server/IceHailServer;enemiesIn(Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<LivingEntity> aci$foe(@Coerce Object f,AABB area,Operation<List<LivingEntity>> o){
        return XzsIceHail.targets(f,o.call(f,area));
    }
    @WrapOperation(method="impact",at=@At(value="INVOKE",target="Lcom/maxime/infernoskills/architect/WardGuard;shield(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/Entity;F)Z"))
    private boolean aci$ward(Level l,Vec3 p,Entity t,float d,Operation<Boolean> o){
        return !XzsIceHail.hit(this,t)||o.call(l,p,t,d);
    }
    @WrapOperation(method="impact",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;invulnerableTime:I",opcode=Opcodes.PUTFIELD))
    private void aci$iFrames(LivingEntity t,int ticks,Operation<Void> o){if(XzsIceHail.hit(this,t))o.call(t,ticks);}
    @WrapOperation(method="lambda$impact$0",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$damage(LivingEntity t,DamageSource s,float amount,Operation<Boolean> o){
        return XzsIceHail.damage(this,t,s,amount)&&o.call(t,s,amount);
    }
    @WrapOperation(method="impact",at=@At(value="INVOKE",target="Lcom/maxime/infernoskills/server/IceShots;chill(Lnet/minecraft/world/entity/LivingEntity;D)V"))
    private void aci$chill(LivingEntity t,double amount,Operation<Void> o){if(XzsIceHail.hit(this,t))o.call(t,amount);}
    @WrapOperation(method="impact",at=@At(value="INVOKE",target="Lcom/maxime/infernoskills/server/Frostbite;apply(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FI)V"))
    private void aci$bite(LivingEntity t,DamageSource s,float d,int seconds,Operation<Void> o){
        XzsIceHail.bite(this,t,s,d,seconds,()->o.call(t,s,d,seconds));
    }
}
