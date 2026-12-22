package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTennoPress;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets=ScopedTennoPress.ROD,remap=false)
public abstract class ScopedTennoRodMixin {
    @Unique private Entity aci$rod(){return (Entity)(Object)this;}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$authority(CallbackInfo ci){
        if(!ScopedTennoPress.flight(aci$rod())){aci$rod().discard();ci.cancel();}
    }
    @Inject(method="stickIntoEntity",at=@At("HEAD"),cancellable=true)
    private void aci$onlyOriginal(EntityHitResult hit,CallbackInfo ci){
        if(!ScopedTennoPress.stick(aci$rod(),hit.getEntity())){aci$rod().discard();ci.cancel();}
    }
    @Inject(method="stickIntoEntity",at=@At("RETURN"))
    private void aci$attached(EntityHitResult hit,CallbackInfo ci){ScopedTennoPress.attached(aci$rod());}
    @Inject(method="stickIntoBlock",at=@At("HEAD"),cancellable=true)
    private void aci$noGroundCharge(BlockHitResult hit,CallbackInfo ci){
        if(ScopedTennoPress.marked(aci$rod())){aci$rod().discard();ci.cancel();}
    }
    @Inject(method="explode",at=@At("HEAD"),cancellable=true)
    private void aci$onlyOriginalFuse(CallbackInfo ci){
        if(!ScopedTennoPress.detonate(aci$rod())){aci$rod().discard();ci.cancel();}
    }
    @WrapOperation(method="explode",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<LivingEntity> aci$blast(Level level,Class<LivingEntity> type,AABB box,Predicate<LivingEntity> predicate,Operation<List<LivingEntity>> stock){
        return ScopedTennoPress.blastTargets(aci$rod(),()->stock.call(level,type,box,predicate));
    }
    @WrapOperation(method="dealCombinedDamage",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;hurtDouble(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$beforeDamage(Entity victim,DamageSource second,float b,DamageSource first,float a,Operation<Boolean> stock){
        return victim instanceof LivingEntity t&&ScopedTennoPress.split(aci$rod(),t,first,second,()->stock.call(victim,second,b,first,a));
    }
    @Inject(method="createTerrainExplosion",at=@At("HEAD"),cancellable=true)
    private void aci$noTerrain(CallbackInfo ci){if(ScopedTennoPress.marked(aci$rod()))ci.cancel();}
}
