package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.AquaFrogRain;
import dev.tensura.aci.ShadowImpCube;
import dev.tensura.aci.ScopedCoreCube;
import dev.tensura.aci.ShizuArrowBarrier;
import dev.tensura.aci.ScopedAspectualJails;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import io.github.manasmods.tensura.entity.magic.barrier.RangedBarrierEntity;
import io.github.manasmods.tensura.entity.magic.barrier.DarkCubeEntity;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.barrier.BarrierEntity;
import io.github.manasmods.tensura.entity.magic.barrier.AcidRainEntity;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import io.github.manasmods.tensura.entity.template.TensuraPartEntity;
@Mixin(value=BarrierEntity.class,remap=false)
abstract class AquaFrogRainSpawnMixin extends TensuraProjectile {
    protected AquaFrogRainSpawnMixin(EntityType<? extends Projectile> t,Level l){super(t,l);}
    @Override public boolean shouldBeSaved(){return !AquaFrogRain.marked(this)&&!ShadowImpCube.marked(this)&&!ScopedCoreCube.marked(this)&&!ShizuArrowBarrier.marked(this)&&!ScopedAspectualJails.marked(this)&&!dev.tensura.aci.ScopedFlameJails.marked(this)&&!dev.tensura.aci.ScopedBlizzardFields.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag n){return !AquaFrogRain.marked(this)&&!ShadowImpCube.marked(this)&&!ScopedCoreCube.marked(this)&&!ShizuArrowBarrier.marked(this)&&!ScopedAspectualJails.marked(this)&&!dev.tensura.aci.ScopedFlameJails.marked(this)&&!dev.tensura.aci.ScopedBlizzardFields.marked(this)&&super.saveAsPassenger(n);}
    @Override public boolean isPickable(){return !AquaFrogRain.marked(this)&&!ShadowImpCube.marked(this)&&!ScopedCoreCube.marked(this)&&!ShizuArrowBarrier.marked(this)&&!ScopedAspectualJails.marked(this)&&!dev.tensura.aci.ScopedFlameJails.marked(this)&&!dev.tensura.aci.ScopedBlizzardFields.marked(this)&&super.isPickable();}
    @Override public boolean canBeCollidedWith(){return !AquaFrogRain.marked(this)&&!ShadowImpCube.marked(this)&&!ScopedCoreCube.marked(this)&&!ShizuArrowBarrier.marked(this)&&!ScopedAspectualJails.marked(this)&&!dev.tensura.aci.ScopedFlameJails.marked(this)&&!dev.tensura.aci.ScopedBlizzardFields.marked(this)&&super.canBeCollidedWith();}
    @Override public boolean canCollideWith(Entity e){return !AquaFrogRain.marked(this)&&!ShadowImpCube.marked(this)&&!ScopedCoreCube.marked(this)&&!ShizuArrowBarrier.marked(this)&&!ScopedAspectualJails.marked(this)&&!dev.tensura.aci.ScopedFlameJails.marked(this)&&!dev.tensura.aci.ScopedBlizzardFields.marked(this)&&super.canCollideWith(e);}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aci$leaseTick(CallbackInfo ci){
        if(dev.tensura.aci.ScopedFlameJails.marked(this)&&dev.tensura.aci.ScopedFlameJails.retireIfInvalid(this)){ci.cancel();return;}
        if((Object)this instanceof AcidRainEntity r&&!AquaFrogRain.valid(r)
            ||(Object)this instanceof DarkCubeEntity q&&(ShadowImpCube.marked(q)&&!ShadowImpCube.valid(q)||ScopedCoreCube.marked(q)&&!ScopedCoreCube.valid(q))||(Object)this instanceof RangedBarrierEntity b&&ShizuArrowBarrier.marked(b)&&!ShizuArrowBarrier.valid(b)){discard();ci.cancel();}
    }
    @WrapMethod(method="applyEffect")
    private void aci$actualAspectualJailTarget(LivingEntity t,Operation<Void> nativeEffect){
        if(dev.tensura.aci.ScopedFlameJails.marked(this)){
            if(dev.tensura.aci.ScopedFlameJailBodyRules.pulse(this,t))dev.tensura.aci.ScopedFlameJails.withBody(this,t,()->{nativeEffect.call(t);});
            return;
        }
        if(!ScopedAspectualJails.marked(this)){nativeEffect.call(t);return;}
        if(ScopedAspectualJails.allow(this,t)&&getBoundingBox().intersects(t.getBoundingBox()))
            ScopedAspectualJails.withBody(this,t,()->{nativeEffect.call(t);});
    }
    @Inject(method="getAffectedEntities",at=@At("RETURN"),cancellable=true)
    private void aci$leaseAoe(CallbackInfoReturnable<List<LivingEntity>> ci){
        if(dev.tensura.aci.ScopedBlizzardFields.marked(this)){
            ci.setReturnValue(ci.getReturnValue().stream().filter(t->dev.tensura.aci.ScopedBlizzardFields.allow(this,t)).toList());return;
        }
        if(dev.tensura.aci.ScopedFlameJails.marked(this)){
            ci.setReturnValue(ci.getReturnValue().stream().filter(t->dev.tensura.aci.ScopedFlameJailBodyRules.pulse(this,t)).toList());return;
        }
        if(ScopedAspectualJails.marked(this)){
            ci.setReturnValue(ci.getReturnValue().stream().filter(t->ScopedAspectualJails.allow(this,t)).toList());return;
        }
        if((Object)this instanceof AcidRainEntity r&&AquaFrogRain.marked(r))
            ci.setReturnValue(ci.getReturnValue().stream().filter(e->AquaFrogRain.hit(r,e)).toList());
        if((Object)this instanceof RangedBarrierEntity b&&ShizuArrowBarrier.marked(b))ci.setReturnValue(List.of());
        if((Object)this instanceof DarkCubeEntity q&&ScopedCoreCube.marked(q))
            ci.setReturnValue(ci.getReturnValue().stream().filter(e->ScopedCoreCube.target(q,e)).toList());
        if((Object)this instanceof DarkCubeEntity q&&ShadowImpCube.marked(q))
            ci.setReturnValue(ci.getReturnValue().stream().filter(e->ShadowImpCube.target(q,e)).toList());
    }
    @Inject(method="getParts",at=@At("HEAD"),cancellable=true)
    private void aci$noSurface(CallbackInfoReturnable<TensuraPartEntity[]> ci){
        if(AquaFrogRain.marked((Entity)(Object)this)||ShadowImpCube.marked((Entity)(Object)this)||ScopedCoreCube.marked((Entity)(Object)this)||ShizuArrowBarrier.marked((Entity)(Object)this)||ScopedAspectualJails.air((Entity)(Object)this)||dev.tensura.aci.ScopedFlameJailBodyRules.fire((Entity)(Object)this)||dev.tensura.aci.ScopedBlizzardFields.field((Entity)(Object)this))ci.setReturnValue(new TensuraPartEntity[0]);
    }
    @WrapOperation(method="spawnLastingBarrier",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$lease(Level l,Entity e,Operation<Boolean> old,EntityType<?> type,float damage,float size,float height,
            int life,float health,Vec3 pos,LivingEntity owner,ManasSkillInstance i,int mode,Pair<?,?> debit,Pair<?,?> upkeep,int tick){
        return AquaFrogRain.spawn(l,e,owner,i,()->old.call(l,e));
    }
}
