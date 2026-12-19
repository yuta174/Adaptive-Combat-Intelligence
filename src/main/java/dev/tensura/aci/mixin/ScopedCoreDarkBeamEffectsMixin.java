package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.ScopedCoreBeams;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.MagicCircle;
import io.github.manasmods.tensura.entity.variant.MagicCircleVariant;
import io.github.manasmods.tensura.entity.magic.beam.DarknessCannonProjectile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
public interface ScopedCoreDarkBeamEffectsMixin {
    @Mixin(value=DarknessCannonProjectile.class,remap=false)
    abstract class Effects {
        @WrapOperation(method="dealDamage",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private boolean aci$add(LivingEntity t,MobEffectInstance effect,Operation<Boolean> original){
            return ScopedCoreBeams.allow((Entity)(Object)this,t)&&original.call(t,effect);
        }
        @WrapOperation(method="dealDamage",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
        private boolean aci$insanity(LivingEntity t,MobEffectInstance effect,Entity source,ManasSkill i,int mode,Operation<Boolean> original){
            return ScopedCoreBeams.allow((Entity)(Object)this,t)&&original.call(t,effect,source,i,mode);
        }
        @WrapOperation(method="dealDamage",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
        private void aci$armor(ItemStack stack,int damage,LivingEntity t,EquipmentSlot slot,Operation<Void> original){
            if(ScopedCoreBeams.allow((Entity)(Object)this,t))original.call(stack,damage,t,slot);
        }
    }
    @Mixin(targets=ScopedCoreBeams.DARK_TYPE,remap=false)
    abstract class Circle {
        @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/MagicCircle;castMagicCircle(FILio/github/manasmods/tensura/entity/variant/MagicCircleVariant;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/nbt/CompoundTag;FLnet/minecraft/world/phys/Vec3;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;)Lio/github/manasmods/tensura/entity/magic/MagicCircle;"))
        private MagicCircle aci$presentation(float size,int life,MagicCircleVariant kind,LivingEntity a,CompoundTag nbt,float offset,
                                             Vec3 p,ManasSkillInstance i,int mode,Pair<Double,Double> advertised,Operation<MagicCircle> original){
            return ScopedCoreBeams.activeFor(a)?null:original.call(size,life,kind,a,nbt,offset,p,i,mode,advertised);
        }
    }
}
