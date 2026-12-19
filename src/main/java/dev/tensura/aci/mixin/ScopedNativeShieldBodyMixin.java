package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNativeShields;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.shield.ShieldEntity;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ShieldEntity.class,remap=false)
abstract class ScopedNativeShieldBodyMixin extends TensuraProjectile implements ScopedNativeShields.Body {
    @Unique private ScopedNativeShields.Cast aci$shield;
    ScopedNativeShieldBodyMixin(EntityType<? extends Projectile> type,Level w){super(type,w);}
    public ScopedNativeShields.Cast aci$shield(){return aci$shield;}
    public boolean aci$shield(ScopedNativeShields.Cast f){if(aci$shield!=null)return false;aci$shield=f;return true;}
    @Unique private ShieldEntity aci$self(){return (ShieldEntity)(Object)this;}
    @Override public boolean shouldBeSaved(){return !ScopedNativeShields.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag tag){return !ScopedNativeShields.marked(this)&&super.saveAsPassenger(tag);}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$live(CallbackInfo cb){if(!ScopedNativeShields.valid(aci$self())){discard();cb.cancel();}}
    @WrapMethod(method="canBeCollidedWith")
    private boolean aci$nonGlobalCollider(Operation<Boolean> nativeCollision){
        return !ScopedNativeShields.marked(this)&&nativeCollision.call();
    }
    @WrapMethod(method="canCollideWith")
    private boolean aci$nonGlobalCollision(Entity t,Operation<Boolean> nativeCollision){
        return !ScopedNativeShields.marked(this)&&nativeCollision.call(t);
    }
    @WrapMethod(method="hurt")
    private boolean aci$damage(DamageSource source,float amount,Operation<Boolean> nativeHurt){
        return ScopedNativeShields.damage(aci$self(),source)&&nativeHurt.call(source,amount);
    }
    @WrapOperation(method="createShield(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IIFFFLcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/shield/ShieldEntity;",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$ownedFactory(Level w,Entity b,Operation<Boolean> call){
        return ScopedNativeShields.insert(ScopedNativeShields.AURA,w,b,()->call.call(w,b));
    }
    @WrapOperation(method="tick",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<Entity> aci$originalOnly(Level w,Entity except,AABB bounds,Predicate<? super Entity> p,Operation<List<Entity>> call){
        return call.call(w,except,bounds,(Predicate<Entity>)(t->ScopedNativeShields.allows(aci$self(),t)&&p.test(t)));
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/shield/ShieldEntity;applyEffect(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$contact(ShieldEntity b,Entity target,Operation<Boolean> call){
        return ScopedNativeShields.allows(b,target)&&call.call(b,target);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void aci$push(Entity target,MoverType type,Vec3 delta,Operation<Void> call){
        if(ScopedNativeShields.allows(aci$self(),target))call.call(target,type,delta);
    }
}
