package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAspectualJails;
import dev.tensura.aci.ScopedGoldDevilCharge;
import dev.tensura.aci.ScopedAcidChant;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Unique;
@Mixin(value=MagicCircle.class,remap=false)
abstract class ScopedAspectualJailCircleMixin extends TensuraProjectile {
    protected ScopedAspectualJailCircleMixin(EntityType<? extends Projectile> type,Level w){super(type,w);}
    @Override public boolean shouldBeSaved(){return !ScopedAcidChant.marked(this)&&!ScopedGoldDevilCharge.circleMarked(this)&&!ScopedAspectualJails.marked(this)&&!dev.tensura.aci.ScopedFlameJails.marked(this)&&!dev.tensura.aci.ScopedBlizzardFields.marked(this)&&super.shouldBeSaved();}
    @Override public boolean saveAsPassenger(CompoundTag tag){return !ScopedAcidChant.marked(this)&&!ScopedGoldDevilCharge.circleMarked(this)&&!ScopedAspectualJails.marked(this)&&!dev.tensura.aci.ScopedFlameJails.marked(this)&&!dev.tensura.aci.ScopedBlizzardFields.marked(this)&&super.saveAsPassenger(tag);}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$boundVisual(CallbackInfo ci){
        if(ScopedAcidChant.retireCircle(this)||ScopedGoldDevilCharge.circleExpired(this)||ScopedAspectualJails.marked(this)&&ScopedAspectualJails.retireIfInvalid(this)
            ||dev.tensura.aci.ScopedFlameJails.marked(this)&&dev.tensura.aci.ScopedFlameJails.retireIfInvalid(this)
            ||dev.tensura.aci.ScopedBlizzardFields.marked(this)&&dev.tensura.aci.ScopedBlizzardFields.retireIfInvalid(this))ci.cancel();
    }
    @Unique private static final String ACI_CIRCLE="castMagicCircle(Ljava/lang/String;FILnet/minecraft/world/phys/Vec3;Lio/github/manasmods/tensura/entity/variant/MagicCircleVariant;ZLnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)V";
    @WrapOperation(method=ACI_CIRCLE,require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$leaseExactJailCue(Level w,Entity c,Operation<Boolean> original){
        return dev.tensura.aci.ScopedFlameJails.visualBody(w,c,()->ScopedAspectualJails.visualBody(w,c,()->original.call(w,c)));
    }
    @Unique private static final String ACI_GOLD_CIRCLE="castMagicCircle(Ljava/lang/String;FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;ZLnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;FFLnet/minecraft/world/phys/Vec3;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;";
    @WrapOperation(method=ACI_GOLD_CIRCLE,require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$leaseNativeGoldCue(Level w,Entity c,Operation<Boolean> original){
        return ScopedAcidChant.insertCircle(w,c,()->ScopedGoldDevilCharge.addCircle(w,c,()->original.call(w,c)));
    }
}
