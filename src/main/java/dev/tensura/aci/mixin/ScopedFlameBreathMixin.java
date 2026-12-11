package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.FlameBreathChannel;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.magic.breath.BreathEntity;
import com.mojang.datafixers.util.Pair;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=BreathEntity.class,remap=false)
abstract class ScopedFlameBreathMixin extends TensuraProjectile implements FlameBreathChannel.Carrier {
    @Unique private static final String ORPHAN="tensura_aci:scoped_flame_breath";
    @Unique private FlameBreathChannel.Mark aci$mark;
    @Unique private boolean aci$orphan;
    ScopedFlameBreathMixin(EntityType<? extends net.minecraft.world.entity.projectile.Projectile> type,Level level){super(type,level);}
    @Override public FlameBreathChannel.Mark aci$breathMark(){return aci$mark;}
    @Override public void aci$breathMark(FlameBreathChannel.Mark mark){if(aci$mark==null)aci$mark=mark;}
    @Override public boolean aci$breathOrphan(){return aci$orphan;}
    @Unique private BreathEntity aci$self(){return (BreathEntity)(Object)this;}
    @Override public boolean shouldBeSaved(){return !FlameBreathChannel.scoped(aci$self())&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag tag){return !FlameBreathChannel.scoped(aci$self())&&super.saveAsPassenger(tag);}
    @Inject(method="addAdditionalSaveData",at=@At("TAIL"))
    private void aci$orphanTag(CompoundTag tag,CallbackInfo ci){if(FlameBreathChannel.scoped(aci$self()))tag.putBoolean(ORPHAN,true);}
    @Inject(method="readAdditionalSaveData",at=@At("HEAD"))
    private void aci$readOrphan(CompoundTag tag,CallbackInfo ci){aci$orphan=tag.getBoolean(ORPHAN);}
    @WrapMethod(method="tick")
    private void aci$scopedTick(Operation<Void> original){FlameBreathChannel.tick(aci$self(),()->original.call());}
    @Inject(method="canHitEntity",at=@At("HEAD"),cancellable=true)
    private void aci$filter(Entity target,CallbackInfoReturnable<Boolean> cir){
        if(!FlameBreathChannel.contact(aci$self(),target))cir.setReturnValue(false);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/magic/breath/BreathEntity;hitEntity(Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/EntityEvents$ProjectileHitResult;)Z"))
    private boolean aci$beforeImpact(BreathEntity breath,Entity e,EntityEvents.ProjectileHitResult result,Operation<Boolean> original){
        return FlameBreathChannel.contact(breath,e)&&original.call(breath,e,result);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/magic/breath/BreathEntity;shouldGrief()Z"))
    private boolean aci$noTerrain(BreathEntity breath,Operation<Boolean> original){
        return !FlameBreathChannel.scoped(breath)&&original.call(breath);
    }
    @WrapOperation(method="spawnBreathEntity(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IFLcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/breath/BreathEntity;",
      at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$bindBeforeInsert(Level world,Entity e,Operation<Boolean> original,
          EntityType<?> type,LivingEntity caster,ManasSkillInstance skill,int mode,float damage,Pair<?,?> costs){
        return FlameBreathChannel.insert(e,caster,skill,mode,()->original.call(world,e));
    }
}
