package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedFields;
import dev.tensura.aci.OriginsHeldFields;
import io.github.manasmods.tensura.entity.magic.field.AreaField;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import io.github.manasmods.tensura.entity.magic.field.GravityField;
import net.minecraft.world.entity.LivingEntity;

@Mixin(value=AreaField.class,remap=false)
public abstract class AreaFieldMixin extends TensuraProjectile {
    protected AreaFieldMixin(EntityType<? extends Projectile> type,Level level){super(type,level);}

    @Override public boolean shouldBeSaved(){return !dev.tensura.aci.ScopedMarionette.marked(this)&&!ScopedFields.marked(this)&&!OriginsHeldFields.marked(this)&&!dev.tensura.aci.ScopedCoreClouds.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag tag){return !dev.tensura.aci.ScopedMarionette.marked(this)&&!ScopedFields.marked(this)&&!OriginsHeldFields.marked(this)&&!dev.tensura.aci.ScopedCoreClouds.marked(this)&&super.saveAsPassenger(tag);}

    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$discardGravity(CallbackInfo ci){
        AreaField field=(AreaField)(Object)this;
        if(!OriginsHeldFields.tick(field)){ci.cancel();return;}
        if((field instanceof GravityField||field instanceof io.github.manasmods.tensura.entity.magic.field.ShadowBindHands)&&ScopedFields.discardOrphan(field))ci.cancel();
    }

    @WrapOperation(method="hitTarget",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/field/AreaField;applyEffect(Lnet/minecraft/world/entity/LivingEntity;Z)V"))
    private void aci$gravityPulse(AreaField field,LivingEntity target,boolean instant,Operation<Void> original){
        if(!dev.tensura.aci.ScopedCoreClouds.allow(field,target))return;
        if(field instanceof GravityField)ScopedFields.gravityPulse(field,target,()->original.call(field,target,instant));
        else original.call(field,target,instant);
    }

    @Inject(method="canHitEntity",at=@At("HEAD"),cancellable=true)
    private void aci$guard(Entity target,CallbackInfoReturnable<Boolean> result){
        if(!ScopedFields.allow((AreaField)(Object)this,target))result.setReturnValue(false);
    }
    @WrapOperation(method="hitTarget",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private <T extends Entity> List<T> aci$occupants(Level level,Class<T> type,AABB box,Operation<List<T>> original){
        List<T> targets=ScopedFields.occupants((AreaField)(Object)this,type,box);
        return targets==null?original.call(level,type,box):targets;
    }
}
